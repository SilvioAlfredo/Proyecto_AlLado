package com.al_lado.al_lado_project.controller.perfil;

import com.al_lado.al_lado_project.dto.perfil.PortafolioItemDTO;
import com.al_lado.al_lado_project.service.perfil.PortafolioItemService;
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

@Tag(name = "Portafolio", description = "Trabajos realizados que un trabajador muestra en su perfil. Lectura "
        + "pública; agregar ítems requiere plan PRO vigente del trabajador. Solo guarda un enlace al archivo, no "
        + "lo sube.")
@RestController
@RequestMapping("/portafolio-items")
@RequiredArgsConstructor
public class PortafolioItemController {

    private final PortafolioItemService service;

    @Operation(summary = "Listar el portafolio de un trabajador", description = "Público. Devuelve una lista vacía "
            + "si no cargó ítems o si el trabajador no existe.")
    @ApiResponse(responseCode = "200", description = "Ítems del portafolio")
    @GetMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<List<PortafolioItemDTO>> obtenerPorTrabajador(
            @Parameter(description = "ID del trabajador") @PathVariable Long trabajadorId) {
        return ResponseEntity.ok(service.obtenerPorTrabajador(trabajadorId));
    }

    @Operation(summary = "Agregar un ítem al portafolio", description = "Exige rol TRABAJADOR o ADMIN y ser el "
            + "trabajador titular o ADMIN. El trabajador debe tener un plan PRO vigente, también cuando actúa un "
            + "ADMIN; esa comprobación va antes de buscar al trabajador, así que un ID sin plan PRO responde 400 "
            + "aunque no exista.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`titulo` "
                    + "obligatorio (hasta 120 caracteres); `descripcion` y `urlArchivo` opcionales. El `id` se "
                    + "ignora."))
    @ApiResponse(responseCode = "201", description = "Ítem agregado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o el trabajador no tiene plan PRO vigente")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el trabajador titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'ADMIN')")
    @PostMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<PortafolioItemDTO> agregar(
            @Parameter(description = "ID del trabajador titular") @PathVariable Long trabajadorId,
            @Valid @RequestBody PortafolioItemDTO dto) {
        return new ResponseEntity<>(service.agregar(trabajadorId, dto), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar un ítem del portafolio", description = "Exige rol TRABAJADOR o ADMIN y ser el "
            + "trabajador titular del ítem o ADMIN. No exige plan PRO.")
    @ApiResponse(responseCode = "204", description = "Ítem eliminado")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el trabajador titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Ítem de portafolio no encontrado")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del ítem de portafolio") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
