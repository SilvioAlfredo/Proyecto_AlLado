package com.al_lado.al_lado_project.controller.trabajo;

import com.al_lado.al_lado_project.dto.admin.PaginaDTO;
import com.al_lado.al_lado_project.dto.trabajo.ContactoEmpleadorDTO;
import com.al_lado.al_lado_project.dto.trabajo.FiltrosOportunidadesDTO;
import com.al_lado.al_lado_project.dto.trabajo.CandidatoMatchingDTO;
import com.al_lado.al_lado_project.dto.trabajo.OportunidadLaboralDTO;
import com.al_lado.al_lado_project.service.trabajo.OportunidadLaboralService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Oportunidades laborales", description = "Ofertas de trabajo publicadas por empleadores: búsqueda "
        + "(pública y con filtros), detalle, contacto del empleador, alta, edición, cierre, baja, candidatos "
        + "por cercanía y propuestas PRO. Las modificaciones exigen ser el empleador titular o ADMIN.")
@RestController
@RequestMapping("/oportunidades")
@RequiredArgsConstructor
public class OportunidadLaboralController {

    private final OportunidadLaboralService service;

    @Operation(summary = "Listar oportunidades públicas", description = "Público. Devuelve una página de oportunidades "
            + "activas aplicando filtro de texto libre (título, contenido, ubicación o nombre de etiqueta), con "
            + "metadatos de paginación (totalPages, totalElements). El empleador titular y ADMIN reciben la ficha "
            + "completa de sus ofertas; el resto, la proyección pública (sin detalle de postulantes ni contacto).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Página de oportunidades"),
    })
    @GetMapping
    public ResponseEntity<PaginaDTO<OportunidadLaboralDTO>> listarOportunidades(
            @Parameter(description = "Texto libre: busca en título, contenido, ubicación o etiqueta")
            @RequestParam(required = false, defaultValue = "") String filtro,
            @Parameter(description = "Número de página (desde cero)")
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página")
            @RequestParam(required = false, defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<OportunidadLaboralDTO> resultado = service.listarOportunidades(filtro, pageable);
        return ResponseEntity.ok(PaginaDTO.from(resultado));
    }

    @Operation(summary = "Obtener una oportunidad por ID", description = "Público. Devuelve la oferta esté activa o "
            + "cerrada. El empleador titular y ADMIN reciben la ficha completa con el detalle de postulantes; el "
            + "resto, la proyección pública (solo el conteo de postulaciones y el autor sin datos de contacto).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Oportunidad encontrada"),
        @ApiResponse(responseCode = "404", description = "Oportunidad no encontrada")
    })
    @GetMapping("/{id}")
    public ResponseEntity<OportunidadLaboralDTO> obtenerOportunidad(
            @Parameter(description = "ID de la oportunidad") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    /**
     * AL-SEC-006: el contacto del empleador no está en el detalle público de la
     * oferta. Exige sesión y relación con la oferta (titular, ADMIN o postulante);
     * el servicio decide y responde 403 si no corresponde.
     */
    @Operation(summary = "Obtener contacto del empleador de una oportunidad", description = "Requiere sesión. "
            + "Devuelve nombre, email y teléfono del empleador de la oferta, datos que no figuran en el detalle "
            + "público. Solo pueden verlo el empleador titular, ADMIN o un trabajador que se postuló a la oferta.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Contacto del empleador"),
        @ApiResponse(responseCode = "403", description = "Sin relación con la oferta (no es titular, ADMIN ni postulante)"),
        @ApiResponse(responseCode = "404", description = "Oportunidad no encontrada")
    })
    @GetMapping("/{id}/contacto")
    public ResponseEntity<ContactoEmpleadorDTO> obtenerContacto(
            @Parameter(description = "ID de la oportunidad") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerContacto(id));
    }

    @Operation(summary = "Candidatos que matchan con la oportunidad (distancia)", description = "Exige rol EMPLEADOR "
            + "o ADMIN y ser el titular de la oferta o ADMIN. Devuelve trabajadores habilitados con al menos una "
            + "especialidad en común con las etiquetas de la oferta, dentro del radio indicado (salvo oferta REMOTO) "
            + "y con disponibilidad compatible si la oferta exige día y horario; ordenados por puntuación, "
            + "distancia y nombre. Una oferta cerrada devuelve una lista vacía.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista de candidatos (puede ser vacía)"),
        @ApiResponse(responseCode = "400", description = "Radio fuera de rango (debe ser mayor que 0 y hasta 200 km) "
                + "u oferta no remota sin coordenadas"),
        @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el titular de la oferta ni ADMIN"),
        @ApiResponse(responseCode = "404", description = "Oportunidad no encontrada")
    })
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @GetMapping("/{id}/matching")
    public ResponseEntity<List<CandidatoMatchingDTO>> candidatosMatching(
            @Parameter(description = "ID de la oportunidad") @PathVariable Long id,
            @Parameter(description = "Radio de búsqueda en kilómetros (mayor que 0, máximo 200)")
            @RequestParam(defaultValue = "10") double radioKm) {
        return ResponseEntity.ok(service.candidatosParaOportunidad(id, radioKm));
    }

    @Operation(summary = "Crear una oferta de oportunidad", description = "Exige rol EMPLEADOR o ADMIN; `autor.id` "
            + "debe ser el propio empleador salvo para ADMIN. La oferta queda activa. El plan básico tiene un cupo "
            + "mensual de ofertas y destacarla requiere suscripción PRO vigente. Las etiquetas se resuelven por ID o "
            + "se crean por nombre.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Oferta sin `id`, con "
                    + "`autor.id` del empleador, título, contenido, modalidad, ubicación y etiquetas."))
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Oferta creada"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos, sin autor, cupo mensual alcanzado, destacada "
                + "sin PRO vigente o etiqueta sin nombre"),
        @ApiResponse(responseCode = "403", description = "Rol insuficiente o `autor.id` de otro empleador"),
        @ApiResponse(responseCode = "404", description = "Empleador o etiqueta (por ID) inexistente")
    })
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PostMapping
    public ResponseEntity<OportunidadLaboralDTO> crearOferta(@Valid @RequestBody OportunidadLaboralDTO dto) {
        return new ResponseEntity<>(service.guardar(dto), HttpStatus.CREATED);
    }

    @Operation(summary = "Actualizar una oferta", description = "Exige rol EMPLEADOR o ADMIN y ser titular o ADMIN. "
            + "Reemplaza los campos editables con los del cuerpo; `activa` se toma del cuerpo (omitirlo la cierra) y "
            + "reactivarla vuelve a comprobar el cupo mensual. Solo ADMIN puede cambiar el empleador.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Oferta completa con "
                    + "`autor.id`; el `id` lo fija la ruta."))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Oferta actualizada"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos, transferencia a otro empleador, cupo "
                + "alcanzado al reactivar o destacada sin PRO vigente"),
        @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN"),
        @ApiResponse(responseCode = "404", description = "Oferta, empleador o etiqueta (por ID) no encontrados")
    })
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<OportunidadLaboralDTO> actualizarOferta(
            @Parameter(description = "ID de la oferta a editar") @PathVariable Long id,
            @Valid @RequestBody OportunidadLaboralDTO dto) {
        dto.setId(id);
        return ResponseEntity.ok(service.guardar(dto));
    }

    @Operation(summary = "Cerrar (desactivar) una oferta", description = "Exige rol EMPLEADOR o ADMIN y ser titular o "
            + "ADMIN. Marca la oferta como inactiva sin eliminarla ni modificar sus postulaciones. Reemplaza el flujo "
            + "GET + PUT del frontend.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Oferta cerrada"),
        @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN"),
        @ApiResponse(responseCode = "404", description = "Oferta no encontrada")
    })
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PatchMapping("/{id}/cerrar")
    public ResponseEntity<OportunidadLaboralDTO> cerrarOferta(
            @Parameter(description = "ID de la oferta") @PathVariable Long id) {
        return ResponseEntity.ok(service.cerrarOportunidad(id));
    }

    @Operation(summary = "Eliminar una oferta", description = "Exige rol EMPLEADOR o ADMIN y ser titular o ADMIN. "
            + "Las postulaciones asociadas pueden impedir la baja.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Oferta eliminada"),
        @ApiResponse(responseCode = "400", description = "La oferta tiene postulaciones asociadas"),
        @ApiResponse(responseCode = "403", description = "No es el titular ni ADMIN"),
        @ApiResponse(responseCode = "404", description = "Oferta no encontrada")
    })
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarOferta(
            @Parameter(description = "ID de la oferta") @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Listar oportunidades con filtros avanzados y paginación", description = "Exige rol "
            + "TRABAJADOR o ADMIN. Devuelve una página de oportunidades activas que cumplen todos los filtros "
            + "indicados: texto libre, modalidad, etiquetas (basta una coincidencia), ubicación y sector exactos y "
            + "solo destacadas. Cada oferta se proyecta según quién pregunta (ficha completa para ADMIN).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Filtros; todos los "
                    + "campos son opcionales."))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Página de oportunidades filtradas"),
        @ApiResponse(responseCode = "400", description = "Filtros inválidos"),
        @ApiResponse(responseCode = "403", description = "Rol distinto de TRABAJADOR o ADMIN")
    })
    @PostMapping("/filtrar")
    public ResponseEntity<PaginaDTO<OportunidadLaboralDTO>> listarConFiltros(
            @Valid @RequestBody FiltrosOportunidadesDTO filtros,
            @Parameter(description = "Número de página (desde cero)")
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página")
            @RequestParam(required = false, defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<OportunidadLaboralDTO> resultado = service.listarConFiltros(filtros, pageable);
        return ResponseEntity.ok(PaginaDTO.from(resultado));
    }

    @Operation(summary = "Buscar oportunidades públicas con filtros", description = "Público (lo usa la home sin "
            + "sesión). Mismos filtros que `POST /oportunidades/filtrar`, solo ofertas activas y siempre con la "
            + "proyección pública, sin detalle de postulantes ni datos de contacto.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Filtros; todos los "
                    + "campos son opcionales."))
    @ApiResponse(responseCode = "200", description = "Página de oportunidades públicas")
    @PostMapping("/publicas/filtrar")
    public ResponseEntity<PaginaDTO<OportunidadLaboralDTO>> listarPublicas(
            @Valid @RequestBody FiltrosOportunidadesDTO filtros,
            @Parameter(description = "Número de página (desde cero)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página")
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);

        Page<OportunidadLaboralDTO> resultado =
                service.listarPublicas(filtros, pageable);

        return ResponseEntity.ok(PaginaDTO.from(resultado));
    }

    @Operation(summary = "Propuestas PRO para un trabajador", description = "Exige rol TRABAJADOR y que `trabajadorId` "
            + "sea el propio (ADMIN no tiene acceso), con suscripción PRO vigente. Devuelve las ofertas activas con al menos "
            + "una etiqueta entre las especialidades del trabajador, destacadas primero; sin especialidades devuelve "
            + "una lista vacía.")
    @ApiResponse(responseCode = "200", description = "Ofertas compatibles (puede ser vacía)")
    @ApiResponse(responseCode = "400", description = "El trabajador no tiene suscripción PRO vigente")
    @ApiResponse(responseCode = "403", description = "Rol distinto de TRABAJADOR o `trabajadorId` de otro usuario")
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @PreAuthorize("hasRole('TRABAJADOR')")
    @GetMapping("/propuestas-pro")
    public ResponseEntity<List<OportunidadLaboralDTO>> propuestasPro(
            @Parameter(description = "ID del trabajador titular de la sesión")
            @RequestParam Long trabajadorId) {
        return ResponseEntity.ok(service.propuestasProParaTrabajador(trabajadorId));
    }
}
