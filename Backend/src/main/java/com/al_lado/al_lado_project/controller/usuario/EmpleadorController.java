package com.al_lado.al_lado_project.controller.usuario;

import com.al_lado.al_lado_project.dto.usuario.EmpleadorDTO;
import com.al_lado.al_lado_project.service.usuario.EmpleadorService;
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

@Tag(name = "Empleadores", description = "Directorio, alta y perfil de empleadores. Las fichas se proyectan según "
        + "quién pregunta: el titular y ADMIN ven la ficha completa; el resto, la pública sin email ni teléfono.")
@RestController
@RequestMapping("/empleadores")
@RequiredArgsConstructor
public class EmpleadorController {

    private final EmpleadorService service;

    @Operation(summary = "Listar empleadores", description = "Público. Directorio de todos los empleadores, "
            + "proyectados según quién pregunta. Sin paginación.")
    @ApiResponse(responseCode = "200", description = "Empleadores")
    @GetMapping
    public ResponseEntity<List<EmpleadorDTO>> obtenerTodos() {
        return ResponseEntity.ok(service.obtenerTodos());
    }

    @Operation(summary = "Obtener un empleador por ID", description = "Público. Ficha completa para el titular y "
            + "ADMIN; pública para el resto.")
    @ApiResponse(responseCode = "200", description = "Empleador encontrado")
    @ApiResponse(responseCode = "404", description = "Empleador no encontrado")
    @GetMapping("/{id}")
    public ResponseEntity<EmpleadorDTO> obtenerPorId(
            @Parameter(description = "ID del empleador") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Crear un empleador", description = "Público (alta de cuenta). Guarda la contraseña "
            + "cifrada. Si el cuerpo trae `id`, se trata como edición de ese empleador y exige ser su titular o "
            + "ADMIN.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del empleador "
                    + "sin `id`: nombre, email, contraseña y teléfono."))
    @ApiResponse(responseCode = "201", description = "Empleador creado")
    @ApiResponse(responseCode = "403", description = "Se envió `id` sin ser el titular ni ADMIN")
    @ApiResponse(responseCode = "409", description = "El email ya se encuentra registrado")
    @PostMapping
    public ResponseEntity<EmpleadorDTO> guardar(@Valid @RequestBody EmpleadorDTO empleadorDTO) {
        return new ResponseEntity<>(service.guardar(empleadorDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Actualizar un empleador", description = "Requiere sesión y ser el titular o ADMIN. "
            + "Reemplaza nombre, email y teléfono; la contraseña solo cambia si se envía.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del "
                    + "empleador; el `id` lo fija la ruta."))
    @ApiResponse(responseCode = "200", description = "Empleador actualizado")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Empleador no encontrado")
    @ApiResponse(responseCode = "409", description = "El email ya está registrado por otro usuario")
    @PutMapping("/{id}")
    public ResponseEntity<EmpleadorDTO> actualizar(
            @Parameter(description = "ID del empleador") @PathVariable Long id,
            @Valid @RequestBody EmpleadorDTO empleadorDTO) {
        empleadorDTO.setId(id);
        return ResponseEntity.ok(service.guardar(empleadorDTO));
    }

    @Operation(summary = "Eliminar un empleador", description = "Exige rol ADMIN. Los elementos asociados al "
            + "empleador pueden impedir la baja.")
    @ApiResponse(responseCode = "204", description = "Empleador eliminado")
    @ApiResponse(responseCode = "400", description = "El empleador tiene elementos asociados")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Empleador no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del empleador") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
