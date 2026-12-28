package com.al_lado.al_lado_project.controller.usuario;

import com.al_lado.al_lado_project.dto.usuario.EstadisticasTrabajadorDTO;
import com.al_lado.al_lado_project.dto.usuario.TrabajadorDTO;
import com.al_lado.al_lado_project.service.trabajo.PostulacionService;
import com.al_lado.al_lado_project.service.usuario.TrabajadorService;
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

@Tag(name = "Trabajadores", description = "Directorio, alta, perfil y estadísticas de trabajadores. Las fichas se "
        + "proyectan según quién pregunta: el titular y ADMIN ven la ficha completa; el resto, la pública sin datos "
        + "de contacto.")
@RestController
@RequestMapping("/trabajadores")
@RequiredArgsConstructor
public class TrabajadorController {

    private final PostulacionService postulacionService;
    private final TrabajadorService trabajadorService;

    @Operation(summary = "Listar trabajadores", description = "Público. Directorio de todos los trabajadores, "
            + "proyectados según quién pregunta. Sin paginación.")
    @ApiResponse(responseCode = "200", description = "Trabajadores")
    @GetMapping
    public ResponseEntity<List<TrabajadorDTO>> obtenerTodos() {
        return ResponseEntity.ok(trabajadorService.obtenerTodos());
    }

    @Operation(summary = "Obtener un trabajador por ID", description = "Público. Ficha completa para el titular y "
            + "ADMIN; pública para el resto.")
    @ApiResponse(responseCode = "200", description = "Trabajador encontrado")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @GetMapping("/{id}")
    public ResponseEntity<TrabajadorDTO> obtenerPorId(
            @Parameter(description = "ID del trabajador") @PathVariable Long id) {
        return ResponseEntity.ok(trabajadorService.obtenerPorId(id));
    }

    @Operation(summary = "Filtrar trabajadores por especialidad y sector", description = "Público. Devuelve los "
            + "trabajadores que tienen la especialidad (etiqueta) y/o el sector indicados y al menos un horario de "
            + "disponibilidad cargado. Sin filtros, devuelve todos los que tienen horarios.")
    @ApiResponse(responseCode = "200", description = "Trabajadores que cumplen los filtros (puede ser vacía)")
    @GetMapping("/filtrar")
    public ResponseEntity<List<TrabajadorDTO>> filtrar(
            @Parameter(description = "Nombre de la especialidad (etiqueta)")
            @RequestParam(required = false) String etiqueta,
            @Parameter(description = "Sector barrial")
            @RequestParam(required = false) String sector) {
        return ResponseEntity.ok(trabajadorService.filtrar(etiqueta, sector));
    }

    @Operation(summary = "Crear un trabajador", description = "Público (alta de cuenta). Guarda la contraseña "
            + "cifrada y resuelve las especialidades por ID o las crea por nombre. Si el cuerpo trae `id`, se trata "
            + "como edición de ese trabajador y exige ser su titular o ADMIN.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del trabajador "
                    + "sin `id`: nombre, email, contraseña y perfil."))
    @ApiResponse(responseCode = "201", description = "Trabajador creado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o especialidad sin nombre")
    @ApiResponse(responseCode = "403", description = "Se envió `id` sin ser el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Especialidad (por ID) inexistente")
    @ApiResponse(responseCode = "409", description = "El email ya se encuentra registrado")
    @PostMapping
    public ResponseEntity<TrabajadorDTO> guardar(@Valid @RequestBody TrabajadorDTO trabajadorDTO) {
        return new ResponseEntity<>(trabajadorService.guardar(trabajadorDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Actualizar un trabajador", description = "Requiere sesión y ser el titular o ADMIN. "
            + "Reemplaza nombre, email, teléfono y perfil (foto, biografía, certificados, sector, coordenadas); "
            + "las especialidades se reemplazan por las enviadas (omitirlas las deja vacías). La contraseña solo "
            + "cambia si se envía.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del "
                    + "trabajador; el `id` lo fija la ruta."))
    @ApiResponse(responseCode = "200", description = "Trabajador actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o especialidad sin nombre")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador o especialidad (por ID) no encontrados")
    @ApiResponse(responseCode = "409", description = "El email ya está registrado por otro usuario")
    @PutMapping("/{id}")
    public ResponseEntity<TrabajadorDTO> actualizar(
            @Parameter(description = "ID del trabajador") @PathVariable Long id,
            @Valid @RequestBody TrabajadorDTO trabajadorDTO) {
        trabajadorDTO.setId(id);
        return ResponseEntity.ok(trabajadorService.guardar(trabajadorDTO));
    }

    @Operation(summary = "Eliminar un trabajador", description = "Exige rol ADMIN. Los elementos asociados al "
            + "trabajador pueden impedir la baja.")
    @ApiResponse(responseCode = "204", description = "Trabajador eliminado")
    @ApiResponse(responseCode = "400", description = "El trabajador tiene elementos asociados")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID del trabajador") @PathVariable Long id) {
        trabajadorService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Estadísticas de un trabajador por email", description = "Requiere sesión y ser el titular "
            + "o ADMIN. Mismas estadísticas que `GET /trabajadores/{id}/estadisticas`. Un email inexistente responde "
            + "igual que uno ajeno (403), para no permitir enumerar cuentas.")
    @ApiResponse(responseCode = "200", description = "Estadísticas del trabajador")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN, o el email no existe")
    @GetMapping("/por-email/estadisticas")
    public ResponseEntity<EstadisticasTrabajadorDTO> obtenerEstadisticasPorEmail(
            @Parameter(description = "Email del trabajador") @RequestParam String email) {
        return ResponseEntity.ok(postulacionService.obtenerEstadisticasTrabajadorPorEmail(email));
    }

    @Operation(summary = "Estadísticas de un trabajador", description = "Requiere sesión y ser el titular o ADMIN. "
            + "Devuelve conteos de postulaciones (enviadas, seleccionadas, completadas), valoraciones y su promedio, "
            + "nivel de recomendación y estado de la suscripción. Los ingresos estimados (importes declarados en "
            + "postulaciones completadas) solo se informan con suscripción PRO vigente.")
    @ApiResponse(responseCode = "200", description = "Estadísticas del trabajador")
    @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @GetMapping("/{id}/estadisticas")
    public ResponseEntity<EstadisticasTrabajadorDTO> obtenerEstadisticas(
            @Parameter(description = "ID del trabajador") @PathVariable Long id) {
        return ResponseEntity.ok(postulacionService.obtenerEstadisticasTrabajador(id));
    }
}
