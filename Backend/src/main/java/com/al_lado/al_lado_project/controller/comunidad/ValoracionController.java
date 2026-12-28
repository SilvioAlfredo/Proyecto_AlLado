package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.ValoracionDTO;
import com.al_lado.al_lado_project.service.comunidad.ValoracionService;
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

@Tag(name = "Valoraciones", description = "Puntuación (1 a 5) y comentario que un empleador deja a un trabajador "
        + "después de un trabajo con postulación COMPLETADA; una por par empleador-trabajador. Lectura pública "
        + "(regla de `SecurityConfig` sobre `GET /valoraciones/**`): sin sesión, o para quien no es el autor, el "
        + "trabajador valorado ni ADMIN, ambos se devuelven sin email (AL-SEC-006). Los listados devuelven solo el "
        + "contenido de la página pedida, sin total ni orden garantizado.")
@RestController
@RequestMapping("/valoraciones")
@RequiredArgsConstructor
public class ValoracionController {

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, desde 1 (sin tope)";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño menor a 1)";
    private static final String TRABAJADOR = "ID del trabajador valorado";

    private final ValoracionService service;

    @Operation(summary = "Listar las valoraciones de un trabajador", description = "Público. Página de valoraciones "
            + "recibidas por el trabajador; vacía si no tiene (o no existe).")
    @ApiResponse(responseCode = "200", description = "Valoraciones del trabajador en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<List<ValoracionDTO>> obtenerPorTrabajador(
            @Parameter(description = TRABAJADOR) @PathVariable Long trabajadorId,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorTrabajador(trabajadorId, PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Obtener el promedio de un trabajador", description = "Público. Promedio de las "
            + "puntuaciones recibidas, como número; `0.0` si no tiene valoraciones (o el trabajador no existe).")
    @ApiResponse(responseCode = "200", description = "Promedio de puntuación (0.0 sin valoraciones)")
    @GetMapping("/trabajador/{trabajadorId}/promedio")
    public ResponseEntity<Double> obtenerPromedioPorTrabajador(
            @Parameter(description = TRABAJADOR) @PathVariable Long trabajadorId) {
        return ResponseEntity.ok(service.obtenerPromedioPorTrabajador(trabajadorId));
    }

    @Operation(summary = "Listar las valoraciones de un empleador", description = "Público. Página de valoraciones "
            + "escritas por el empleador indicado; vacía si no escribió ninguna (o no existe).")
    @ApiResponse(responseCode = "200", description = "Valoraciones escritas por el empleador en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @GetMapping("/autor/{autorId}")
    public ResponseEntity<List<ValoracionDTO>> obtenerPorAutor(
            @Parameter(description = "ID del empleador autor de las valoraciones") @PathVariable Long autorId,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorAutor(autorId, PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Valorar a un trabajador", description = "Exige rol EMPLEADOR o ADMIN y que `autor.id` sea "
            + "el propio empleador o que actúe un ADMIN. El trabajador debe tener una postulación COMPLETADA en una "
            + "oferta de ese empleador, y el empleador no debe haberlo valorado antes. La fecha la asigna el "
            + "servidor.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`autor.id` (el "
                    + "empleador), `trabajador.id` y `puntuacion` (entero de 1 a 5) obligatorios; `comentario` "
                    + "opcional. `id` y `fechaCreacion` se ignoran."))
    @ApiResponse(responseCode = "201", description = "Valoración registrada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (sin autor o trabajador, puntuación fuera de "
            + "1..5) o no hay una postulación COMPLETADA del trabajador en una oferta del empleador")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o `autor.id` de otro usuario sin ser ADMIN")
    @ApiResponse(responseCode = "404", description = "Empleador o trabajador no encontrados")
    @ApiResponse(responseCode = "409", description = "El empleador ya valoró a ese trabajador")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PostMapping
    public ResponseEntity<ValoracionDTO> crear(@Valid @RequestBody ValoracionDTO valoracionDTO) {
        return new ResponseEntity<>(service.crear(valoracionDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar una valoración", description = "Exige rol ADMIN (moderación). El empleador autor "
            + "no puede borrar la suya.")
    @ApiResponse(responseCode = "204", description = "Valoración eliminada")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Valoración no encontrada")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la valoración") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
