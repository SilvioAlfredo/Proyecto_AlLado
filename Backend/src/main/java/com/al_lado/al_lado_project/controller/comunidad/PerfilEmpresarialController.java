package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.PerfilEmpresarialDTO;
import com.al_lado.al_lado_project.service.comunidad.PerfilEmpresarialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Perfiles empresariales", description = "Datos de la empresa de un empleador (nombre, CUIT, "
        + "descripción, sitio web, logo) y su verificación por un ADMIN. Lectura pública; cargarlo requiere plan PRO "
        + "vigente. El perfil tiene su propio ID, distinto del ID del empleador.")
@RestController
@RequestMapping("/perfiles-empresariales")
@RequiredArgsConstructor
public class PerfilEmpresarialController {

    private final PerfilEmpresarialService service;

    @Operation(summary = "Obtener el perfil empresarial de un empleador", description = "Público. Hoy devuelve el "
            + "perfil completo a cualquiera, incluidos el CUIT y el empleador y el supervisor con su email.")
    @ApiResponse(responseCode = "200", description = "Perfil empresarial del empleador")
    @ApiResponse(responseCode = "404", description = "El empleador no tiene perfil empresarial cargado")
    @GetMapping("/empleador/{empleadorId}")
    public ResponseEntity<PerfilEmpresarialDTO> obtenerPorEmpleador(
            @Parameter(description = "ID del empleador (no del perfil)") @PathVariable Long empleadorId) {
        return ResponseEntity.ok(service.obtenerPorEmpleador(empleadorId));
    }

    @Operation(summary = "Crear o actualizar el perfil empresarial", description = "Requiere sesión, ser el "
            + "empleador indicado o ADMIN, y que el empleador tenga plan PRO vigente. Si el empleador ya tiene perfil "
            + "lo sobrescribe con los valores recibidos (un campo omitido queda vacío); si no, lo crea. En ambos "
            + "casos responde 200. La verificación no se modifica por esta vía.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`nombreEmpresa` "
                    + "obligatorio (hasta 100 caracteres); `cuit` (hasta 20, único entre empleadores), "
                    + "`descripcion`, `sitioWeb` (hasta 150) y `urlLogo` (hasta 255) opcionales. `id`, `verificado`, "
                    + "`empleador` y `supervisadoPor` se ignoran."))
    @ApiResponse(responseCode = "200", description = "Perfil creado o actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o el empleador no tiene plan PRO vigente")
    @ApiResponse(responseCode = "403", description = "No es el empleador indicado ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Empleador no encontrado")
    @ApiResponse(responseCode = "409", description = "El CUIT ya está registrado por otro empleador")
    @PutMapping("/empleador/{empleadorId}")
    public ResponseEntity<PerfilEmpresarialDTO> guardar(
            @Parameter(description = "ID del empleador dueño del perfil") @PathVariable Long empleadorId,
            @Valid @RequestBody PerfilEmpresarialDTO dto) {
        return ResponseEntity.ok(service.guardar(empleadorId, dto));
    }

    @Operation(summary = "Verificar un perfil empresarial", description = "Exige rol ADMIN. Marca el perfil como "
            + "verificado y registra como supervisor al administrador de la sesión. Si ya estaba verificado lo "
            + "devuelve sin cambios (conserva el supervisor original). No hay rechazo ni revocación.")
    @ApiResponse(responseCode = "200", description = "Perfil verificado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN o `supervisorId` distinto del "
            + "administrador de la sesión")
    @ApiResponse(responseCode = "404", description = "Perfil o administrador no encontrados")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/verificar")
    public ResponseEntity<PerfilEmpresarialDTO> verificar(
            @Parameter(description = "ID del perfil (no del empleador)") @PathVariable Long id,
            @Parameter(description = "Opcional; si llega, debe ser el ID del administrador de la sesión")
            @RequestParam(required = false) Long supervisorId) {
        return ResponseEntity.ok(service.verificar(id, supervisorId));
    }
}
