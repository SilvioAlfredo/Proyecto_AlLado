package com.al_lado.al_lado_project.controller.perfil;

import com.al_lado.al_lado_project.dto.perfil.PreferenciaNotificacionDTO;
import com.al_lado.al_lado_project.service.perfil.PreferenciaNotificacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Preferencias de notificación", description = "Canales y alertas que elige un trabajador. Son datos "
        + "privados (AL-SEC-006): solo los ven y editan el titular o ADMIN.")
@RestController
@RequestMapping("/preferencias")
@RequiredArgsConstructor
public class PreferenciaNotificacionController {

    private final PreferenciaNotificacionService service;

    @Operation(summary = "Obtener las preferencias de un trabajador", description = "Requiere sesión y ser el "
            + "titular o ADMIN.")
    @ApiResponse(responseCode = "200", description = "Preferencias del trabajador")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "El trabajador todavía no tiene preferencias cargadas")
    @GetMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<PreferenciaNotificacionDTO> obtenerPorTrabajador(
            @Parameter(description = "ID del trabajador") @PathVariable Long trabajadorId) {
        return ResponseEntity.ok(service.obtenerPorTrabajador(trabajadorId));
    }

    @Operation(summary = "Guardar las preferencias de un trabajador", description = "Exige rol TRABAJADOR o ADMIN y "
            + "ser el titular o ADMIN. Crea las preferencias si no existían o reemplaza las cuatro opciones; un "
            + "campo omitido se guarda como `false`. Responde 200 en ambos casos.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`notificarEmail`, "
                    + "`notificarPush`, `alertasNuevasOfertas` y `alertasNuevasPostulaciones`; el `id` se ignora."))
    @ApiResponse(responseCode = "200", description = "Preferencias guardadas")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado (al crear las preferencias)")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'ADMIN')")
    @PutMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<PreferenciaNotificacionDTO> guardar(
            @Parameter(description = "ID del trabajador titular") @PathVariable Long trabajadorId,
            @Valid @RequestBody PreferenciaNotificacionDTO dto) {
        return ResponseEntity.ok(service.guardar(trabajadorId, dto));
    }
}
