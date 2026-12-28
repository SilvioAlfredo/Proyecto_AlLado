package com.al_lado.al_lado_project.controller.trabajo;

import com.al_lado.al_lado_project.dto.trabajo.EtiquetaDTO;
import com.al_lado.al_lado_project.service.trabajo.EtiquetaService;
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

@Tag(name = "Etiquetas", description = "Catálogo de etiquetas (rubros u oficios) que se asignan a ofertas y "
        + "trabajadores. Lectura pública; alta y baja solo ADMIN. El nombre es único sin distinguir mayúsculas.")
@RestController
@RequestMapping("/etiquetas")
@RequiredArgsConstructor
public class EtiquetaController {

    private final EtiquetaService service;

    @Operation(summary = "Listar etiquetas", description = "Público. Devuelve todo el catálogo, sin paginación.")
    @ApiResponse(responseCode = "200", description = "Todas las etiquetas")
    @GetMapping
    public ResponseEntity<List<EtiquetaDTO>> obtenerTodas() {
        return ResponseEntity.ok(service.obtenerTodas());
    }

    @Operation(summary = "Obtener una etiqueta por ID", description = "Público.")
    @ApiResponse(responseCode = "200", description = "Etiqueta encontrada")
    @ApiResponse(responseCode = "404", description = "Etiqueta no encontrada")
    @GetMapping("/{id}")
    public ResponseEntity<EtiquetaDTO> obtenerPorId(
            @Parameter(description = "ID de la etiqueta") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Obtener o crear una etiqueta", description = "Exige rol ADMIN. Recorta espacios y busca el "
            + "nombre sin distinguir mayúsculas: si ya existe devuelve esa etiqueta (también con 201) y si no, la "
            + "crea. Un alta concurrente con el mismo nombre no duplica el registro.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`nombre` obligatorio, "
                    + "hasta 50 caracteres; el `id` se ignora."))
    @ApiResponse(responseCode = "201", description = "Etiqueta creada o la existente con ese nombre")
    @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 50 caracteres")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<EtiquetaDTO> obtenerOCrear(@Valid @RequestBody EtiquetaDTO etiquetaDTO) {
        return new ResponseEntity<>(service.obtenerOCrearPorNombre(etiquetaDTO.getNombre()), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar una etiqueta", description = "Exige rol ADMIN. Solo se borra si ninguna oferta ni "
            + "ningún trabajador la usa.")
    @ApiResponse(responseCode = "204", description = "Etiqueta eliminada")
    @ApiResponse(responseCode = "400", description = "La etiqueta está asociada a trabajadores u ofertas")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Etiqueta no encontrada")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la etiqueta") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
