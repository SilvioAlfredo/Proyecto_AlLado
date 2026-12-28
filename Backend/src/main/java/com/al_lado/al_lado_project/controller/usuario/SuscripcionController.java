package com.al_lado.al_lado_project.controller.usuario;

import com.al_lado.al_lado_project.dto.usuario.SuscripcionDTO;
import com.al_lado.al_lado_project.service.usuario.SuscripcionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Suscripciones", description = "Plan BASICO o PRO de cada usuario (un registro por usuario). Un usuario "
        + "solo puede darse de alta o reactivar el plan BASICO; PRO lo asigna un ADMIN tras verificar el aporte. "
        + "Un plan está vigente si está activo y hoy cae entre `fechaInicio` y `fechaFin` (inclusive; `fechaFin` "
        + "nula no vence).")
@RestController
@RequestMapping("/suscripciones")
@RequiredArgsConstructor
public class SuscripcionController {

    private final SuscripcionService service;

    @Operation(summary = "Listar suscripciones", description = "Exige rol ADMIN. Devuelve todas las suscripciones, "
            + "sin paginación ni filtros (para el listado filtrado ver `GET /api/admin/suscripciones`).")
    @ApiResponse(responseCode = "200", description = "Todas las suscripciones")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<List<SuscripcionDTO>> obtenerTodas() {
        return ResponseEntity.ok(service.obtenerTodas());
    }

    @Operation(summary = "Obtener una suscripción por ID", description = "Exige rol ADMIN.")
    @ApiResponse(responseCode = "200", description = "Suscripción encontrada")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Suscripción no encontrada")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<SuscripcionDTO> obtenerPorId(
            @Parameter(description = "ID de la suscripción") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Obtener el plan de un usuario", description = "Requiere sesión y ser el titular o ADMIN. "
            + "Devuelve la suscripción del usuario, esté activa o cancelada; `vigente` indica si hoy está dentro "
            + "del período.")
    @ApiResponse(responseCode = "200", description = "Suscripción del usuario")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "El usuario no tiene una suscripción cargada")
    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<SuscripcionDTO> obtenerPorUsuario(
            @Parameter(description = "ID del usuario titular del plan") @PathVariable Long usuarioId) {
        return ResponseEntity.ok(service.obtenerPorUsuario(usuarioId));
    }

    @Operation(summary = "Dar de alta o reactivar un plan", description = "Requiere sesión y que `usuario.id` sea el "
            + "propio usuario o que actúe un ADMIN. Si el usuario ya tiene suscripción, reactiva ese registro en lugar "
            + "de crear otro (también responde 201); el plan queda activo. Sin rol ADMIN solo se admite `nivel` "
            + "BASICO y se ignoran las fechas enviadas: empieza hoy y no vence. Un ADMIN puede asignar PRO y fijar "
            + "`fechaInicio` y `fechaFin`.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`usuario.id`, `nivel` "
                    + "(`BASICO` o `PRO`) y `fechaInicio` son obligatorios por validación; `fechaFin` es opcional. "
                    + "`activa` y `vigente` se ignoran."))
    @ApiResponse(responseCode = "201", description = "Suscripción creada o reactivada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: sin usuario, sin `fechaInicio` o `nivel` "
            + "distinto de BASICO y PRO")
    @ApiResponse(responseCode = "403", description = "`usuario.id` de otro usuario sin ser ADMIN, o nivel PRO pedido "
            + "por quien no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @PostMapping
    public ResponseEntity<SuscripcionDTO> crear(@Valid @RequestBody SuscripcionDTO suscripcionDTO) {
        return new ResponseEntity<>(service.crear(suscripcionDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Cancelar un plan", description = "Requiere sesión y ser el titular del plan o ADMIN. "
            + "Desactiva la suscripción conservando el registro, el nivel y las fechas; se reactiva con "
            + "`POST /suscripciones`.")
    @ApiResponse(responseCode = "200", description = "Suscripción desactivada")
    @ApiResponse(responseCode = "403", description = "No es el titular del plan ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Suscripción no encontrada o sin usuario asociado")
    @PutMapping("/cancelar/{id}")
    public ResponseEntity<SuscripcionDTO> cancelar(
            @Parameter(description = "ID de la suscripción") @PathVariable Long id) {
        return ResponseEntity.ok(service.cancelar(id));
    }

    @Operation(summary = "Eliminar una suscripción", description = "Exige rol ADMIN. Borra el registro; para que el "
            + "usuario conserve el historial conviene cancelarla.")
    @ApiResponse(responseCode = "204", description = "Suscripción eliminada")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Suscripción no encontrada")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la suscripción") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
