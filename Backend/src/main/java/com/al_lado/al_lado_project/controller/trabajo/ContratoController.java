package com.al_lado.al_lado_project.controller.trabajo;

import com.al_lado.al_lado_project.dto.trabajo.ContratoDTO;
import com.al_lado.al_lado_project.service.trabajo.ContratoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Contratos", description = "Historial de contratos (HU-08), de solo lectura. No hay una entidad "
        + "contrato propia: cada registro es una postulación y su ID es el de la postulación.")
@RestController
@RequestMapping("/contratos")
@RequiredArgsConstructor
public class ContratoController {

    private final ContratoService service;

    /**
     * HU-08 CA-01: Historial de contratos del empleador autenticado.
     * Devuelve todas las postulaciones de sus ofertas, ordenadas por fecha descendente.
     */
    @Operation(summary = "Historial de contratos del empleador", description = "Exige sesión de un empleador: aunque "
            + "la anotación admite ADMIN, el servicio solo acepta empleadores y un ADMIN recibe 403. Devuelve todas "
            + "las postulaciones recibidas en sus ofertas, incluidas las PENDIENTE, de la más reciente a la más "
            + "antigua.")
    @ApiResponse(responseCode = "200", description = "Postulaciones de las ofertas del empleador")
    @ApiResponse(responseCode = "403", description = "La sesión no es de un empleador (incluido ADMIN)")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @GetMapping("/historial/empleador")
    public ResponseEntity<List<ContratoDTO>> historialEmpleador() {
        return ResponseEntity.ok(service.historialEmpleador());
    }

    /**
     * Historial de contratos de un trabajador: sus postulaciones con estados de
     * ejecución (SELECCIONADA, COMPLETADA, RETIRADA, RECHAZADA).
     */
    @Operation(summary = "Historial de contratos de un trabajador", description = "Exige ser el propio trabajador o "
            + "ADMIN: la anotación también admite EMPLEADOR, pero el servicio exige titularidad, así que un empleador "
            + "no accede. Devuelve sus postulaciones salvo las PENDIENTE (SELECCIONADA, COMPLETADA, RETIRADA, "
            + "RECHAZADA), de la más reciente a la más antigua.")
    @ApiResponse(responseCode = "200", description = "Contratos del trabajador")
    @ApiResponse(responseCode = "403", description = "No es el propio trabajador ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'EMPLEADOR', 'ADMIN')")
    @GetMapping("/historial/trabajador/{trabajadorId:[0-9]+}")
    public ResponseEntity<List<ContratoDTO>> historialTrabajador(
            @Parameter(description = "ID del trabajador") @PathVariable Long trabajadorId) {
        return ResponseEntity.ok(service.historialTrabajador(trabajadorId));
    }

    /**
     * Detalle de un contrato/postulación por su ID.
     */
    @Operation(summary = "Obtener un contrato por ID", description = "Requiere sesión. Solo pueden verlo el trabajador "
            + "autor de la postulación, el empleador dueño de la oferta o ADMIN. Devuelve la postulación en "
            + "cualquier estado, incluida PENDIENTE.")
    @ApiResponse(responseCode = "200", description = "Contrato encontrado")
    @ApiResponse(responseCode = "403", description = "No es el trabajador, el empleador de la oferta ni ADMIN")
    @ApiResponse(responseCode = "404", description = "No existe una postulación con ese ID")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ContratoDTO> obtenerPorId(
            @Parameter(description = "ID del contrato (es el de la postulación)") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }
}
