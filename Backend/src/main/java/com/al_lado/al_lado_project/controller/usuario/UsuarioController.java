package com.al_lado.al_lado_project.controller.usuario;

import com.al_lado.al_lado_project.dto.usuario.UsuarioDTO;
import com.al_lado.al_lado_project.service.usuario.UsuarioService;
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

@Tag(name = "Usuarios", description = "Vista común de trabajadores y empleadores: perfil por ID, edición con el "
        + "discriminador `type` y moderación de cuentas por ADMIN. Los administradores no se gestionan aquí.")
@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService service;

    @Operation(summary = "Listar usuarios", description = "Exige rol ADMIN. Devuelve todos los trabajadores y "
            + "empleadores (sin administradores), cada uno con su discriminador `type`.")
    @ApiResponse(responseCode = "200", description = "Trabajadores y empleadores")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<List<UsuarioDTO>> listarUsuarios() {
        return ResponseEntity.ok(service.obtenerTodos());
    }

    @Operation(summary = "Obtener el perfil de un usuario", description = "Requiere sesión. Busca el ID entre "
            + "trabajadores y luego entre empleadores. El titular y ADMIN reciben la ficha completa; el resto, la "
            + "proyección pública sin datos de contacto. La respuesta no incluye `type`.")
    @ApiResponse(responseCode = "200", description = "Perfil del trabajador o empleador")
    @ApiResponse(responseCode = "404", description = "No existe un trabajador ni un empleador con ese ID")
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioDTO> obtenerPerfil(
            @Parameter(description = "ID del usuario") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Actualizar el perfil de un usuario", description = "Requiere sesión y ser el titular o "
            + "ADMIN. El cuerpo exige `type` (`trabajador` o `empleador`), que debe coincidir con el tipo guardado: "
            + "este endpoint no cambia el rol. Delega en la edición de trabajador o empleador: la contraseña solo "
            + "cambia si se envía (se guarda cifrada) y el email no puede pertenecer a otro usuario.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Perfil completo con "
                    + "el discriminador `type`; el `id` lo fija la ruta."))
    @ApiResponse(responseCode = "200", description = "Perfil actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos, `type` ausente o distinto del tipo guardado")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(responseCode = "409", description = "El email ya está registrado por otro usuario")
    @PutMapping("/{id}")
    public ResponseEntity<UsuarioDTO> actualizarPerfil(
            @Parameter(description = "ID del usuario a editar") @PathVariable Long id,
            @Valid @RequestBody UsuarioDTO dto) {
        dto.setId(id);
        return ResponseEntity.ok(service.guardar(dto));
    }

    @Operation(summary = "Eliminar un usuario", description = "Exige rol ADMIN. Elimina el trabajador o empleador "
            + "con ese ID.")
    @ApiResponse(responseCode = "204", description = "Usuario eliminado")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "No existe un trabajador ni un empleador con ese ID")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del usuario") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Deshabilitar una cuenta", description = "Exige rol ADMIN. Suspende la cuenta sin borrarla: "
            + "deja de poder iniciar sesión. Solo trabajadores y empleadores.")
    @ApiResponse(responseCode = "200", description = "Cuenta deshabilitada")
    @ApiResponse(responseCode = "400", description = "El ID es de un tipo de cuenta no soportado (p. ej. administrador)")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/deshabilitar")
    public ResponseEntity<UsuarioDTO> deshabilitar(
            @Parameter(description = "ID del usuario") @PathVariable Long id) {
        return ResponseEntity.ok(service.deshabilitar(id));
    }

    @Operation(summary = "Habilitar una cuenta", description = "Exige rol ADMIN. Rehabilita una cuenta suspendida. "
            + "Solo trabajadores y empleadores.")
    @ApiResponse(responseCode = "200", description = "Cuenta habilitada")
    @ApiResponse(responseCode = "400", description = "El ID es de un tipo de cuenta no soportado (p. ej. administrador)")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/habilitar")
    public ResponseEntity<UsuarioDTO> habilitar(
            @Parameter(description = "ID del usuario") @PathVariable Long id) {
        return ResponseEntity.ok(service.habilitar(id));
    }
}
