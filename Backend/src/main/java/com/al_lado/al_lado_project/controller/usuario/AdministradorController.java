package com.al_lado.al_lado_project.controller.usuario;

import com.al_lado.al_lado_project.dto.usuario.AdministradorDTO;
import com.al_lado.al_lado_project.service.usuario.AdministradorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Administradores", description = "Cuentas de administrador. Todo el recurso exige rol ADMIN "
        + "(regla de `SecurityConfig` sobre `/administradores/**`). Los cuerpos no llevan discriminador `type`.")
@RestController
@RequestMapping("/administradores")
@RequiredArgsConstructor
public class AdministradorController {

    private final AdministradorService service;

    @Operation(summary = "Listar administradores", description = "Exige rol ADMIN. Sin paginación.")
    @ApiResponse(responseCode = "200", description = "Todos los administradores")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @GetMapping
    public ResponseEntity<List<AdministradorDTO>> obtenerTodos() {
        return ResponseEntity.ok(service.obtenerTodos());
    }

    @Operation(summary = "Obtener un administrador por ID", description = "Exige rol ADMIN.")
    @ApiResponse(responseCode = "200", description = "Administrador encontrado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Administrador no encontrado")
    @GetMapping("/{id}")
    public ResponseEntity<AdministradorDTO> obtenerPorId(
            @Parameter(description = "ID del administrador") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Crear un administrador", description = "Exige rol ADMIN. El email no puede estar "
            + "registrado por ningún usuario; la contraseña se guarda cifrada. Si el cuerpo trae `id`, el servicio "
            + "actualiza ese administrador en lugar de crear uno (y también responde 201).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Nombre, email, "
                    + "teléfono y nivel de acceso (obligatorios) y contraseña."))
    @ApiResponse(responseCode = "201", description = "Administrador creado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Se envió un `id` que no corresponde a un administrador")
    @ApiResponse(responseCode = "409", description = "El email ya está registrado")
    @PostMapping
    public ResponseEntity<AdministradorDTO> guardar(@Valid @RequestBody AdministradorDTO administradorDTO) {
        return new ResponseEntity<>(service.guardar(administradorDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Actualizar un administrador", description = "Exige rol ADMIN (cualquier administrador "
            + "puede editar a otro). Reemplaza nombre, email, teléfono y nivel de acceso; la contraseña solo cambia "
            + "si se envía (se guarda cifrada) y el email no puede pertenecer a otro usuario.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos completos del "
                    + "administrador; el `id` lo fija la ruta."))
    @ApiResponse(responseCode = "200", description = "Administrador actualizado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Administrador no encontrado")
    @ApiResponse(responseCode = "409", description = "El email ya está registrado por otro usuario")
    @PutMapping("/{id}")
    public ResponseEntity<AdministradorDTO> actualizar(
            @Parameter(description = "ID del administrador a editar") @PathVariable Long id,
            @Valid @RequestBody AdministradorDTO administradorDTO) {
        administradorDTO.setId(id);
        return ResponseEntity.ok(service.guardar(administradorDTO));
    }

    @Operation(summary = "Eliminar un administrador", description = "Exige rol ADMIN. No impide borrar la propia "
            + "cuenta ni el último administrador.")
    @ApiResponse(responseCode = "204", description = "Administrador eliminado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Administrador no encontrado")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del administrador") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
