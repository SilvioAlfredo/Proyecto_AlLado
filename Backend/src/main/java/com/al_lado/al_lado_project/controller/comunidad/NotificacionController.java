package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.NotificacionDTO;
import com.al_lado.al_lado_project.service.comunidad.NotificacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Notificaciones", description = "Avisos internos de la plataforma (p. ej. postulación recibida o cambio "
        + "de estado de una postulación). Solo se guardan para consultarlos aquí: no se envían por email, WhatsApp "
        + "ni push, y las preferencias del trabajador no los filtran. No hay alta por la API: los genera el "
        + "servidor. Todo el recurso exige sesión y ser el destinatario o ADMIN.")
@RestController
@RequestMapping("/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private static final String USUARIO = "ID del usuario destinatario";

    private final NotificacionService service;

    @Operation(summary = "Listar las notificaciones de un usuario", description = "Requiere sesión y ser el usuario "
            + "indicado o ADMIN. Todas sus notificaciones, leídas o no, de la más reciente a la más antigua, sin "
            + "paginación.")
    @ApiResponse(responseCode = "200", description = "Notificaciones del usuario (vacía si no tiene)")
    @ApiResponse(responseCode = "403", description = "No es el usuario indicado ni ADMIN")
    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<NotificacionDTO>> listarPorUsuario(
            @Parameter(description = USUARIO) @PathVariable Long usuarioId) {
        return ResponseEntity.ok(service.listarPorUsuario(usuarioId));
    }

    @Operation(summary = "Contar notificaciones no leídas", description = "Requiere sesión y ser el usuario indicado "
            + "o ADMIN. Responde `{\"noLeidas\": n}`.")
    @ApiResponse(responseCode = "200", description = "Objeto con la cantidad de notificaciones no leídas en `noLeidas`")
    @ApiResponse(responseCode = "403", description = "No es el usuario indicado ni ADMIN")
    @GetMapping("/usuario/{usuarioId}/no-leidas")
    public ResponseEntity<Map<String, Long>> contarNoLeidas(
            @Parameter(description = USUARIO) @PathVariable Long usuarioId) {
        return ResponseEntity.ok(Map.of("noLeidas", service.contarNoLeidas(usuarioId)));
    }

    @Operation(summary = "Marcar una notificación como leída", description = "Requiere sesión y ser el destinatario "
            + "de la notificación o ADMIN. Marcar una ya leída no la cambia.")
    @ApiResponse(responseCode = "200", description = "Notificación marcada como leída")
    @ApiResponse(responseCode = "403", description = "No es el destinatario ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Notificación no encontrada")
    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/{id}/leer")
    public ResponseEntity<NotificacionDTO> marcarLeida(
            @Parameter(description = "ID de la notificación") @PathVariable Long id) {
        return ResponseEntity.ok(service.marcarLeida(id));
    }

    @Operation(summary = "Marcar todas las notificaciones como leídas", description = "Requiere sesión y ser el "
            + "usuario indicado o ADMIN. Marca como leídas todas las pendientes del usuario; si no hay ninguna "
            + "también responde 204.")
    @ApiResponse(responseCode = "204", description = "Notificaciones pendientes marcadas como leídas")
    @ApiResponse(responseCode = "403", description = "No es el usuario indicado ni ADMIN")
    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/usuario/{usuarioId}/leer-todas")
    public ResponseEntity<Void> marcarTodasLeidas(
            @Parameter(description = USUARIO) @PathVariable Long usuarioId) {
        service.marcarTodasLeidas(usuarioId);
        return ResponseEntity.noContent().build();
    }
}
