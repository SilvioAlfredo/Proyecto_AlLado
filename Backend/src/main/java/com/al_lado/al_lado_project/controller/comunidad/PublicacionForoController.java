package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.PublicacionForoDTO;
import com.al_lado.al_lado_project.service.comunidad.PublicacionForoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Foro", description = "Publicaciones del foro de la comunidad, opcionalmente agrupadas por sector. "
        + "Lectura pública (regla de `SecurityConfig` sobre `GET /foro/**`); publicar y borrar requieren sesión. "
        + "Sin sesión, o para quien no es el autor ni ADMIN, el autor se devuelve sin email (AL-SEC-006). Los "
        + "listados devuelven solo el contenido de la página pedida, sin total.")
@RestController
@RequestMapping("/foro")
@RequiredArgsConstructor
public class PublicacionForoController {

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, desde 1 (sin tope)";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño menor a 1)";

    private final PublicacionForoService service;

    @Operation(summary = "Listar publicaciones del foro", description = "Público. Página de publicaciones, de la más "
            + "reciente a la más antigua.")
    @ApiResponse(responseCode = "200", description = "Publicaciones de la página pedida (vacía si no hay más)")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping
    public ResponseEntity<List<PublicacionForoDTO>> obtenerTodas(
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerTodas(PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Obtener una publicación por ID", description = "Público.")
    @ApiResponse(responseCode = "200", description = "Publicación encontrada")
    @ApiResponse(responseCode = "404", description = "Publicación no encontrada")
    @GetMapping("/{id}")
    public ResponseEntity<PublicacionForoDTO> obtenerPorId(
            @Parameter(description = "ID de la publicación") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Listar publicaciones de un autor", description = "Público. Página de publicaciones del "
            + "usuario indicado, sin orden garantizado; un autor sin publicaciones (o inexistente) devuelve una "
            + "lista vacía.")
    @ApiResponse(responseCode = "200", description = "Publicaciones del autor en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping("/autor/{autorId}")
    public ResponseEntity<List<PublicacionForoDTO>> obtenerPorAutor(
            @Parameter(description = "ID del usuario autor") @PathVariable Long autorId,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorAutor(autorId, PageRequest.of(page, size)).getContent());
    }

    /**
     * GH-56 (HU-13): navegación del foro por sector.
     */
    @Operation(summary = "Listar publicaciones de un sector", description = "Público (GH-56, HU-13). Página de "
            + "publicaciones cuyo `sector` coincide con el indicado, sin distinguir mayúsculas e ignorando espacios "
            + "al inicio y al final; un sector sin publicaciones devuelve una lista vacía.")
    @ApiResponse(responseCode = "200", description = "Publicaciones del sector en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping("/sector/{sector}")
    public ResponseEntity<List<PublicacionForoDTO>> obtenerPorSector(
            @Parameter(description = "Sector a filtrar (texto libre, sin distinguir mayúsculas)")
            @PathVariable String sector,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorSector(sector, PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Publicar en el foro", description = "Requiere sesión y que `autor.id` sea el propio "
            + "usuario o que actúe un ADMIN. La fecha de creación la asigna el servidor.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`autor.id`, "
                    + "`titulo` (hasta 150 caracteres) y `contenido` obligatorios; `sector` opcional (hasta 100). "
                    + "`id` y `fechaCreacion` se ignoran."))
    @ApiResponse(responseCode = "201", description = "Publicación creada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: sin autor, título o contenido, o textos "
            + "demasiado largos")
    @ApiResponse(responseCode = "403", description = "`autor.id` de otro usuario sin ser ADMIN")
    @ApiResponse(responseCode = "404", description = "Autor no encontrado")
    @PostMapping
    public ResponseEntity<PublicacionForoDTO> crear(@Valid @RequestBody PublicacionForoDTO publicacionDTO) {
        return new ResponseEntity<>(service.crear(publicacionDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar una publicación", description = "Exige rol TRABAJADOR, EMPLEADOR o ADMIN y ser "
            + "el autor de la publicación o ADMIN.")
    @ApiResponse(responseCode = "204", description = "Publicación eliminada")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el autor ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Publicación no encontrada")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'EMPLEADOR', 'ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la publicación") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
