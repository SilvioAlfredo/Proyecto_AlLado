package com.al_lado.al_lado_project.controller.perfil;

import com.al_lado.al_lado_project.dto.perfil.HorarioDisponibilidadDTO;
import com.al_lado.al_lado_project.service.perfil.HorarioDisponibilidadService;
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

@Tag(name = "Horarios de disponibilidad", description = "Franjas semanales en las que un trabajador está "
        + "disponible. Lectura pública; alta y baja del trabajador titular o ADMIN.")
@RestController
@RequestMapping("/horarios")
@RequiredArgsConstructor
public class HorarioDisponibilidadController {

    private final HorarioDisponibilidadService service;

    @Operation(summary = "Listar los horarios de un trabajador", description = "Público. Devuelve una lista vacía si "
            + "no registró horarios o si el trabajador no existe.")
    @ApiResponse(responseCode = "200", description = "Horarios del trabajador")
    @GetMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<List<HorarioDisponibilidadDTO>> obtenerPorTrabajador(
            @Parameter(description = "ID del trabajador") @PathVariable Long trabajadorId) {
        return ResponseEntity.ok(service.obtenerPorTrabajador(trabajadorId));
    }

    @Operation(summary = "Agregar un horario", description = "Exige rol TRABAJADOR o ADMIN y ser el trabajador "
            + "titular o ADMIN. La hora de inicio debe ser anterior a la de fin (no hay franjas que crucen "
            + "medianoche) y no puede solaparse con otra franja del mismo día; una puede empezar cuando termina "
            + "otra. El control de solape no bloquea altas simultáneas.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`diaSemana` "
                    + "(`LUNES` a `DOMINGO`, en mayúsculas), `horaInicio` y `horaFin` (`HH:mm:ss`); el `id` se "
                    + "ignora."))
    @ApiResponse(responseCode = "201", description = "Horario agregado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos, inicio no anterior al fin o solape con otro "
            + "horario de ese día")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el trabajador titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'ADMIN')")
    @PostMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<HorarioDisponibilidadDTO> agregar(
            @Parameter(description = "ID del trabajador titular") @PathVariable Long trabajadorId,
            @Valid @RequestBody HorarioDisponibilidadDTO dto) {
        return new ResponseEntity<>(service.agregar(trabajadorId, dto), HttpStatus.CREATED);
    }

    @Operation(summary = "Eliminar un horario", description = "Exige rol TRABAJADOR o ADMIN y ser el trabajador "
            + "titular del horario o ADMIN.")
    @ApiResponse(responseCode = "204", description = "Horario eliminado")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el trabajador titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Horario no encontrado")
    @PreAuthorize("hasAnyRole('TRABAJADOR', 'ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del horario") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
