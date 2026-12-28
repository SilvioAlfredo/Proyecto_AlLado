package com.al_lado.al_lado_project.controller.trabajo;

import com.al_lado.al_lado_project.dto.trabajo.PostulacionDTO;
import com.al_lado.al_lado_project.service.trabajo.PostulacionService;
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

@Tag(name = "Postulaciones", description = "Postulaciones de trabajadores a ofertas y su ciclo de estados: "
        + "PENDIENTE → SELECCIONADA → COMPLETADA; PENDIENTE o SELECCIONADA → RECHAZADA (empleador) o RETIRADA "
        + "(trabajador). Cada cambio genera una notificación interna para la otra parte.")
@RestController
@RequestMapping("/postulaciones")
@RequiredArgsConstructor
public class PostulacionController {

    private final PostulacionService service;

    @Operation(summary = "Listar postulaciones visibles para la sesión", description = "Requiere sesión. ADMIN ve "
            + "todas las del sistema; un empleador, las recibidas en sus ofertas; un trabajador, las propias. "
            + "Sin paginación.")
    @ApiResponse(responseCode = "200", description = "Postulaciones dentro del alcance del usuario")
    @GetMapping
    public ResponseEntity<List<PostulacionDTO>> listarPostulaciones() {
        return ResponseEntity.ok(service.obtenerTodas());
    }

    @Operation(summary = "Obtener una postulación por ID", description = "Requiere sesión. Solo pueden verla el "
            + "trabajador autor, el empleador dueño de la oferta o ADMIN.")
    @ApiResponse(responseCode = "200", description = "Postulación encontrada")
    @ApiResponse(responseCode = "403", description = "No es el autor, el empleador de la oferta ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Postulación no encontrada")
    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<PostulacionDTO> obtenerPostulacion(
            @Parameter(description = "ID de la postulación") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Postularse a una oferta", description = "Exige rol TRABAJADOR y que `autor.id` sea el "
            + "propio trabajador. Crea la postulación en estado PENDIENTE (ignora el `estado` recibido) y notifica "
            + "al empleador. La oferta debe estar activa y el trabajador no debe haberse postulado antes.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`autor.id` del "
                    + "trabajador, `oportunidadLaboral.id` y, opcionalmente, título, contenido y remuneración pretendida "
                    + "(mayor a cero)."))
    @ApiResponse(responseCode = "201", description = "Postulación creada en estado PENDIENTE")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (p. ej. remuneración no positiva), sin autor "
            + "u oferta, u oferta cerrada")
    @ApiResponse(responseCode = "403", description = "Rol distinto de TRABAJADOR o `autor.id` de otro usuario")
    @ApiResponse(responseCode = "404", description = "Trabajador u oportunidad no encontrados")
    @ApiResponse(responseCode = "409", description = "El trabajador ya se postuló a esa oferta")
    @PreAuthorize("hasRole('TRABAJADOR')")
    @PostMapping
    public ResponseEntity<PostulacionDTO> crearPostulacion(@Valid @RequestBody PostulacionDTO postulacionDTO) {
        return new ResponseEntity<>(service.crearPostulacion(postulacionDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Seleccionar una postulación", description = "Exige rol EMPLEADOR o ADMIN y ser el "
            + "empleador dueño de la oferta o ADMIN. Pasa una postulación PENDIENTE a SELECCIONADA y notifica al "
            + "trabajador.")
    @ApiResponse(responseCode = "200", description = "Postulación seleccionada")
    @ApiResponse(responseCode = "400", description = "La postulación no está PENDIENTE o no tiene una oferta válida")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el dueño de la oferta ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Postulación no encontrada")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PatchMapping("/{id:[0-9]+}/seleccionar")
    public ResponseEntity<PostulacionDTO> seleccionarPostulacion(
            @Parameter(description = "ID de la postulación") @PathVariable Long id) {
        return ResponseEntity.ok(service.seleccionarPostulacion(id));
    }

    @Operation(summary = "Rechazar una postulación", description = "Exige rol EMPLEADOR o ADMIN y ser el empleador "
            + "dueño de la oferta o ADMIN. Pasa una postulación PENDIENTE o SELECCIONADA a RECHAZADA y notifica al "
            + "trabajador.")
    @ApiResponse(responseCode = "200", description = "Postulación rechazada")
    @ApiResponse(responseCode = "400", description = "La postulación ya está en un estado final o no tiene una "
            + "oferta válida")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el dueño de la oferta ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Postulación no encontrada")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PatchMapping("/{id:[0-9]+}/rechazar")
    public ResponseEntity<PostulacionDTO> rechazarPostulacion(
            @Parameter(description = "ID de la postulación") @PathVariable Long id) {
        return ResponseEntity.ok(service.rechazarPostulacion(id));
    }

    @Operation(summary = "Completar una postulación", description = "Exige rol EMPLEADOR o ADMIN y ser el empleador "
            + "dueño de la oferta o ADMIN. Pasa una postulación SELECCIONADA a COMPLETADA y notifica al trabajador.")
    @ApiResponse(responseCode = "200", description = "Postulación completada")
    @ApiResponse(responseCode = "400", description = "La postulación no está SELECCIONADA o no tiene una oferta válida")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el dueño de la oferta ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Postulación no encontrada")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PatchMapping("/{id:[0-9]+}/completar")
    public ResponseEntity<PostulacionDTO> completarPostulacion(
            @Parameter(description = "ID de la postulación") @PathVariable Long id) {
        return ResponseEntity.ok(service.completarPostulacion(id));
    }

    @Operation(summary = "Retirar una postulación", description = "Exige rol TRABAJADOR y ser el autor de la "
            + "postulación. Pasa una postulación PENDIENTE o SELECCIONADA a RETIRADA y notifica al empleador.")
    @ApiResponse(responseCode = "200", description = "Postulación retirada")
    @ApiResponse(responseCode = "400", description = "La postulación ya está en un estado final")
    @ApiResponse(responseCode = "403", description = "Rol distinto de TRABAJADOR o no es el autor")
    @ApiResponse(responseCode = "404", description = "Postulación no encontrada")
    @PreAuthorize("hasRole('TRABAJADOR')")
    @PatchMapping("/{id:[0-9]+}/retirar")
    public ResponseEntity<PostulacionDTO> retirarPostulacion(
            @Parameter(description = "ID de la postulación") @PathVariable Long id) {
        return ResponseEntity.ok(service.retirarPostulacion(id));
    }
}
