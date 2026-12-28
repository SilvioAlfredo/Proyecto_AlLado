package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.ReporteDTO;
import com.al_lado.al_lado_project.service.comunidad.ReporteService;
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

@Tag(name = "Reportes", description = "Denuncias de la comunidad y su moderación. Cualquier usuario con sesión "
        + "puede reportar; consultar y moderar exige rol ADMIN. Ciclo: PENDIENTE → EN_REVISION → RESUELTO o "
        + "DESCARTADO (también directo desde PENDIENTE); RESUELTO y DESCARTADO son finales. Los listados devuelven "
        + "solo el contenido de la página pedida, sin total ni orden garantizado.")
@RestController
@RequestMapping("/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, desde 1 (sin tope)";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño menor a 1)";
    private static final String SOLO_ADMIN = "Rol distinto de ADMIN";

    private final ReporteService service;

    @Operation(summary = "Listar reportes", description = "Exige rol ADMIN. Página de reportes en cualquier estado.")
    @ApiResponse(responseCode = "200", description = "Reportes de la página pedida (vacía si no hay más)")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<List<ReporteDTO>> obtenerTodos(
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerTodos(PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Obtener un reporte por ID", description = "Exige rol ADMIN.")
    @ApiResponse(responseCode = "200", description = "Reporte encontrado")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @ApiResponse(responseCode = "404", description = "Reporte no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<ReporteDTO> obtenerPorId(
            @Parameter(description = "ID del reporte") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Listar reportes por estado", description = "Exige rol ADMIN. Página de reportes en el "
            + "estado indicado, sin distinguir mayúsculas; un estado desconocido devuelve una lista vacía.")
    @ApiResponse(responseCode = "200", description = "Reportes en ese estado en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/estado/{estado}")
    public ResponseEntity<List<ReporteDTO>> obtenerPorEstado(
            @Parameter(description = "`PENDIENTE`, `EN_REVISION`, `RESUELTO` o `DESCARTADO` (sin distinguir "
                    + "mayúsculas)") @PathVariable String estado,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorEstado(estado, PageRequest.of(page, size)).getContent());
    }

    /**
     * GH-56 (HU-13): bandeja de moderación filtrada por sector.
     */
    @Operation(summary = "Listar reportes de un sector", description = "Exige rol ADMIN (GH-56, HU-13: bandeja de "
            + "moderación por sector). Página de reportes cuyo `sector` coincide con el indicado, sin distinguir "
            + "mayúsculas e ignorando espacios al inicio y al final.")
    @ApiResponse(responseCode = "200", description = "Reportes del sector en la página pedida")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/sector/{sector}")
    public ResponseEntity<List<ReporteDTO>> obtenerPorSector(
            @Parameter(description = "Sector a filtrar (texto libre, sin distinguir mayúsculas)")
            @PathVariable String sector,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(service.obtenerPorSector(sector, PageRequest.of(page, size)).getContent());
    }

    @Operation(summary = "Reportar", description = "Requiere sesión y que `reportante.id` sea el propio usuario o que "
            + "actúe un ADMIN. El reporte queda PENDIENTE (ignora el `estado` recibido) y la fecha la asigna el "
            + "servidor.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`reportante.id`, "
                    + "`motivo` y `descripcion` obligatorios; `reportado.id` (usuario denunciado) y `sector` (hasta "
                    + "100 caracteres) opcionales. `estado`, si llega, debe ser un estado válido, pero se ignora; "
                    + "`id`, `moderador` y `fechaCreacion` también."))
    @ApiResponse(responseCode = "201", description = "Reporte registrado en estado PENDIENTE")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: sin reportante, motivo o descripción, o "
            + "`estado` fuera de los valores permitidos")
    @ApiResponse(responseCode = "403", description = "`reportante.id` de otro usuario sin ser ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario reportante o reportado no encontrado")
    @PostMapping
    public ResponseEntity<ReporteDTO> crear(@Valid @RequestBody ReporteDTO reporteDTO) {
        return new ResponseEntity<>(service.crear(reporteDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Moderar un reporte", description = "Exige rol ADMIN. Pasa un reporte que no esté en un "
            + "estado final a EN_REVISION, RESUELTO o DESCARTADO, y registra como moderador al administrador de la "
            + "sesión (AL-SEC-010).")
    @ApiResponse(responseCode = "200", description = "Reporte con el nuevo estado (en mayúsculas) y su moderador")
    @ApiResponse(responseCode = "400", description = "El reporte ya está RESUELTO o DESCARTADO, `estado` inválido o "
            + "`moderadorId` distinto del administrador de la sesión")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @ApiResponse(responseCode = "404", description = "Reporte o administrador de la sesión no encontrados")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/resolver")
    public ResponseEntity<ReporteDTO> resolver(
            @Parameter(description = "ID del reporte") @PathVariable Long id,
            // Opcional: si se omite se usa el admin autenticado (el frontend no conoce su id numérico)
            @Parameter(description = "Opcional; si llega, debe ser el ID del administrador de la sesión")
            @RequestParam(required = false) Long moderadorId,
            @Parameter(description = "`EN_REVISION`, `RESUELTO` o `DESCARTADO` (sin distinguir mayúsculas); si se "
                    + "omite, `RESUELTO`") @RequestParam(required = false) String estado) {
        return ResponseEntity.ok(service.resolver(id, moderadorId, estado));
    }
}
