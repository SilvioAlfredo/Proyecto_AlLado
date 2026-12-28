package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.ComunicadoDTO;
import com.al_lado.al_lado_project.service.comunidad.ComunicadoService;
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

@Tag(name = "Comunicados", description = "Avisos que la administración publica para la comunidad. Lectura pública "
        + "(regla de `SecurityConfig` sobre `GET /comunicados/**`); alta y baja solo ADMIN. Sin sesión, o para quien "
        + "no es el emisor ni ADMIN, el emisor se devuelve sin email (AL-SEC-006). Los listados devuelven solo el "
        + "contenido de la página pedida, sin total.")
@RestController
@RequestMapping("/comunicados")
@RequiredArgsConstructor
public class ComunicadoController {

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, desde 1 (sin tope)";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño menor a 1)";

    private final ComunicadoService service;

    @Operation(summary = "Listar comunicados", description = "Público. Página de comunicados ordenados por fecha de "
            + "emisión, del más reciente al más antiguo.")
    @ApiResponse(responseCode = "200", description = "Comunicados de la página pedida (vacía si no hay más)")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping
    public ResponseEntity<List<ComunicadoDTO>> obtenerTodos(
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerTodos(PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Obtener un comunicado por ID", description = "Público.")
    @ApiResponse(responseCode = "200", description = "Comunicado encontrado")
    @ApiResponse(responseCode = "404", description = "Comunicado no encontrado")
    @GetMapping("/{id}")
    public ResponseEntity<ComunicadoDTO> obtenerPorId(
            @Parameter(description = "ID del comunicado") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Listar comunicados por alcance", description = "Público. Página de comunicados cuyo "
            + "`alcance` coincide exactamente con el indicado, sin distinguir mayúsculas; sin orden garantizado. "
            + "El alcance es texto libre: un valor desconocido devuelve una lista vacía.")
    @ApiResponse(responseCode = "200", description = "Comunicados de ese alcance en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping("/alcance/{alcance}")
    public ResponseEntity<List<ComunicadoDTO>> obtenerPorAlcance(
            @Parameter(description = "Alcance a filtrar (texto libre, sin distinguir mayúsculas)")
            @PathVariable String alcance,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorAlcance(alcance, PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Publicar un comunicado", description = "Exige rol ADMIN. El emisor es el administrador de "
            + "la sesión: el `emisor` del cuerpo se ignora (AL-SEC-010). La fecha de emisión la asigna el servidor.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`titulo` (hasta 150 "
                    + "caracteres) y `contenido` obligatorios; `alcance` opcional (texto libre). `emisor` es "
                    + "obligatorio por validación aunque su valor se ignora; `id` y `fechaEmision` se ignoran."))
    @ApiResponse(responseCode = "201", description = "Comunicado publicado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: sin título, sin contenido o sin `emisor`")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ComunicadoDTO> crear(@Valid @RequestBody ComunicadoDTO comunicadoDTO) {
        return new ResponseEntity<>(service.crear(comunicadoDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar un comunicado", description = "Exige rol ADMIN. Cualquier administrador puede "
            + "borrar cualquier comunicado, no solo los propios.")
    @ApiResponse(responseCode = "204", description = "Comunicado eliminado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Comunicado no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del comunicado") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
