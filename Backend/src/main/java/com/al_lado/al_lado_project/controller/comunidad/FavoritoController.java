package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.FavoritoDTO;
import com.al_lado.al_lado_project.service.comunidad.FavoritoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Favoritos", description = "Trabajadores que un empleador guarda en su lista. Es un dato privado "
        + "(AL-SEC-006): todo el recurso exige sesión y ser el empleador titular de la lista o ADMIN.")
@RestController
@RequestMapping("/favoritos")
@RequiredArgsConstructor
public class FavoritoController {

    private static final String EMPLEADOR = "ID del empleador titular de la lista";
    private static final String TRABAJADOR = "ID del trabajador";

    private final FavoritoService service;

    @Operation(summary = "Listar los favoritos de un empleador", description = "Requiere sesión y ser el empleador "
            + "indicado o ADMIN. Sin paginación; una lista sin favoritos (o de un empleador inexistente) responde "
            + "vacía.")
    @ApiResponse(responseCode = "200", description = "Trabajadores guardados por el empleador")
    @ApiResponse(responseCode = "403", description = "No es el empleador indicado ni ADMIN")
    @GetMapping("/empleador/{empleadorId}")
    public ResponseEntity<List<FavoritoDTO>> obtenerPorEmpleador(
            @Parameter(description = EMPLEADOR) @PathVariable Long empleadorId) {
        return ResponseEntity.ok(service.obtenerPorEmpleador(empleadorId));
    }

    @Operation(summary = "Agregar un trabajador a favoritos", description = "Exige rol EMPLEADOR o ADMIN y ser el "
            + "empleador indicado o ADMIN. La fecha en que se guardó la asigna el servidor.")
    @ApiResponse(responseCode = "201", description = "Trabajador agregado a favoritos")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el empleador indicado ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Empleador o trabajador no encontrados")
    @ApiResponse(responseCode = "409", description = "El trabajador ya está en los favoritos del empleador")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PostMapping("/empleador/{empleadorId}/trabajador/{trabajadorId}")
    public ResponseEntity<FavoritoDTO> agregar(
            @Parameter(description = EMPLEADOR) @PathVariable Long empleadorId,
            @Parameter(description = TRABAJADOR + " a guardar") @PathVariable Long trabajadorId) {
        return new ResponseEntity<>(service.agregar(empleadorId, trabajadorId), HttpStatus.CREATED);
    }

    @Operation(summary = "Quitar un trabajador de favoritos", description = "Exige rol EMPLEADOR o ADMIN y ser el "
            + "empleador indicado o ADMIN.")
    @ApiResponse(responseCode = "204", description = "Trabajador quitado de favoritos")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el empleador indicado ni ADMIN")
    @ApiResponse(responseCode = "404", description = "El trabajador no está en los favoritos del empleador")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @DeleteMapping("/empleador/{empleadorId}/trabajador/{trabajadorId}")
    public ResponseEntity<Void> quitar(
            @Parameter(description = EMPLEADOR) @PathVariable Long empleadorId,
            @Parameter(description = TRABAJADOR + " a quitar") @PathVariable Long trabajadorId) {
        service.quitar(empleadorId, trabajadorId);
        return ResponseEntity.noContent().build();
    }
}
