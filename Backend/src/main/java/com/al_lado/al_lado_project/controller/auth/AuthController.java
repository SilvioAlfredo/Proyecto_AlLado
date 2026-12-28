package com.al_lado.al_lado_project.controller.auth;

import com.al_lado.al_lado_project.dto.auth.*;
import com.al_lado.al_lado_project.service.auth.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "Autenticación", description = "Inicio y cierre de sesión con JWT, registro, identidad de la sesión, "
        + "verificación de correo y cambio o recuperación de contraseña.")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Iniciar sesión",
            description = "Público. Valida email y contraseña y devuelve un JWT con la identidad mínima "
                    + "(id, email, nombre) y los roles del usuario. Una cuenta deshabilitada no puede ingresar; "
                    + "el email sin verificar no impide el acceso.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Credenciales: email y contraseña."))
    @ApiResponse(responseCode = "200", description = "Sesión iniciada: token e identidad")
    @ApiResponse(responseCode = "401", description = "Credenciales incorrectas o cuenta deshabilitada")
    @PostMapping("/login")   // edpoint login
    // le manda un json y lo decifra y con valid ejecuta
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody AuthRequestDTO request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Registrar una cuenta",
            description = "Público. Crea un trabajador o un empleador (sin rol se usa TRABAJADOR; no permite "
                    + "crear administradores), guarda la contraseña cifrada y devuelve el JWT de la nueva sesión. "
                    + "La cuenta queda con el email sin verificar y la respuesta incluye el token de verificación "
                    + "de correo (`verificacionEmailToken`), de un solo uso y con vencimiento.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Datos de registro: nombre, email, contraseña, teléfono y rol "
                            + "(TRABAJADOR o EMPLEADOR)."))
    @ApiResponse(responseCode = "200", description = "Cuenta creada: token, identidad y token de verificación de correo")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o rol distinto de TRABAJADOR / EMPLEADOR")
    @ApiResponse(responseCode = "409", description = "El email ya se encuentra registrado")
    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(@Valid @RequestBody RegisterRequestDTO request) {
        return ResponseEntity.ok(authService.register(request));
    }

    /**
     * Identidad de la sesión autenticada (AL-API-005).
     *
     * <p>Devuelve identificador, email, nombre y roles del usuario del token. Es la fuente de
     * verdad para que el cliente rehidrate su sesión sin listar usuarios.</p>
     */
    @Operation(summary = "Obtener la identidad de la sesión",
            description = "Requiere sesión. Devuelve id, email, nombre y roles del usuario del token; el "
                    + "cliente la usa para rehidratar su sesión.")
    @ApiResponse(responseCode = "200", description = "Identidad del usuario autenticado")
    @ApiResponse(responseCode = "404", description = "La cuenta del token ya no existe")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me")
    public ResponseEntity<IdentidadDTO> me(Authentication authentication) {
        return ResponseEntity.ok(authService.obtenerIdentidad(authentication.getName()));
    }

    @Operation(summary = "Verificar el email",
            description = "Público. Marca el email como verificado con el token de verificación de correo. "
                    + "El token debe ser de ese propósito, el último emitido para la cuenta, no estar vencido "
                    + "ni haberse usado; se consume al verificar. Un token de sesión o de recuperación no sirve.")
    @ApiResponse(responseCode = "200", description = "Email verificado (sin cuerpo)")
    @ApiResponse(responseCode = "400", description = "Token inválido o expirado (mensaje único, sin el motivo)")
    @GetMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(
            @Parameter(description = "Token de verificación de correo recibido al registrarse o al pedir uno nuevo")
            @RequestParam String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok().build();
    }

    /**
     * Reemite el token de verificación de correo de la cuenta autenticada (AL-SEC-004).
     *
     * <p>El token anterior queda invalidado. Mientras no exista proveedor de correo, el token
     * se devuelve en la respuesta.</p>
     */
    @Operation(summary = "Pedir un nuevo token de verificación de correo",
            description = "Requiere sesión. Emite un token de verificación de correo para la cuenta autenticada "
                    + "e invalida el anterior (solo sirve el último). La respuesta contiene únicamente un "
                    + "`mensaje` de confirmación, no el token.")
    @ApiResponse(responseCode = "200", description = "Token emitido: `{\"mensaje\": \"...\"}`")
    @ApiResponse(responseCode = "404", description = "La cuenta del token ya no existe")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/verificacion-email")
    public ResponseEntity<Map<String, String>> solicitarVerificacionEmail(Authentication authentication) {
        authService.solicitarVerificacionEmail(authentication.getName());
        Map<String, String> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", "Se generó un token de verificación de correo. Revisá tu bandeja de entrada.");
        return ResponseEntity.ok(respuesta);
    }

    @Operation(summary = "Cambiar la contraseña",
            description = "Requiere sesión. El `email` del cuerpo debe ser el de la sesión. Comprueba la "
                    + "contraseña actual, guarda la nueva cifrada e invalida cualquier recuperación pendiente.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Email de la sesión, contraseña actual y nueva contraseña."))
    @ApiResponse(responseCode = "200", description = "Contraseña cambiada (sin cuerpo)")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o contraseña actual incorrecta")
    @ApiResponse(responseCode = "403", description = "El email no es el del usuario autenticado")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordDTO request, Authentication authentication) {
        if (!authentication.getName().equalsIgnoreCase(request.getEmail())) {
            throw new AccessDeniedException("No puede cambiar la contraseña de otro usuario.");
        }
        authService.changePassword(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Verificar la contraseña actual",
            description = "Requiere sesión. El `email` del cuerpo debe ser el de la sesión. Comprueba la "
                    + "contraseña actual sin modificarla.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Email de la sesión y contraseña actual (se usa el mismo DTO que el cambio "
                            + "de contraseña)."))
    @ApiResponse(responseCode = "200", description = "La contraseña actual es correcta (sin cuerpo)")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o contraseña actual incorrecta")
    @ApiResponse(responseCode = "403", description = "El email no es el del usuario autenticado")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/password/verify")
    public ResponseEntity<Void> verifyCurrentPassword(@Valid @RequestBody ChangePasswordDTO request, Authentication authentication) {
        if (!authentication.getName().equalsIgnoreCase(request.getEmail())) {
            throw new AccessDeniedException("No puede verificar la contraseña de otro usuario.");
        }
        authService.verifyCurrentPassword(request);
        return ResponseEntity.ok().build();
    }

    /**
     * Solicita el envío de un enlace de recuperación (AL-SEC-005).
     *
     * <p>La respuesta es la misma exista o no la cuenta: no permite enumerar los emails
     * registrados.</p>
     */
    @Operation(summary = "Solicitar la recuperación de contraseña",
            description = "Público. Si la cuenta existe, genera un token de recuperación de un solo uso (invalida "
                    + "el anterior). La respuesta es la misma exista o no la cuenta, para no permitir enumerar "
                    + "emails registrados.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Email de la cuenta."))
    @ApiResponse(responseCode = "200", description = "Mensaje genérico: `{\"mensaje\": \"...\"}`")
    @PostMapping("/password/forgot")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequestDTO request) {
        authService.forgotPassword(request);
        Map<String, String> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", AuthService.MENSAJE_RECUPERACION_GENERICO);
        return ResponseEntity.ok(respuesta);
    }

    @Operation(summary = "Cerrar sesión",
            description = "Requiere sesión. Revoca el JWT recibido (guarda su `jti`) sin cerrar las otras "
                    + "sesiones de la cuenta; desde entonces ese token recibe 401. También purga las revocaciones "
                    + "vencidas. Un token sin `jti` no se puede revocar.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "400", description = "Header sin prefijo `Bearer`, token inválido o sin `jti`")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(description = "Header completo `Bearer <token>` de la sesión a cerrar")
            @RequestHeader("Authorization") String bearerToken) {
        authService.logout(bearerToken);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restablecer la contraseña",
            description = "Público. Fija una nueva contraseña con un token de recuperación vigente. El token debe "
                    + "ser de ese propósito, el último emitido, no estar vencido ni haberse usado; se elimina al "
                    + "consumirse.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Token de recuperación y nueva contraseña."))
    @ApiResponse(responseCode = "200", description = "Contraseña restablecida (sin cuerpo)")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o token inválido o expirado")
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequestDTO request) {
        authService.resetPassword(request);
        return ResponseEntity.ok().build();
    }
}
