package com.al_lado.al_lado_project.controller.admin;

import com.al_lado.al_lado_project.dto.admin.PaginaDTO;
import com.al_lado.al_lado_project.dto.comunidad.ComunicadoDTO;
import com.al_lado.al_lado_project.dto.comunidad.DonacionDTO;
import com.al_lado.al_lado_project.dto.usuario.SuscripcionDTO;
import com.al_lado.al_lado_project.dto.comunidad.ReporteDTO;
import com.al_lado.al_lado_project.dto.comunidad.PublicacionForoDTO;
import com.al_lado.al_lado_project.dto.comunidad.ValoracionDTO;
import com.al_lado.al_lado_project.dto.trabajo.OportunidadLaboralDTO;
import com.al_lado.al_lado_project.dto.trabajo.PostulacionDTO;
import com.al_lado.al_lado_project.exception.BusinessRuleException;
import com.al_lado.al_lado_project.service.admin.AdminGestionService;
import com.al_lado.al_lado_project.service.trabajo.OportunidadLaboralService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name = "Panel de administración: listados", description = "Listados paginados con filtros del panel "
        + "administrativo. Todo el recurso exige rol ADMIN. Son de solo lectura: las altas, bajas y cambios se hacen "
        + "en el recurso de cada dominio. Responden un `PaginaDTO` con `content`, `page` (desde 0), `totalPages` y "
        + "`totalElements`. El texto de `filtro` se busca contenido en los campos indicados, sin distinguir "
        + "mayúsculas.")
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGestionController {
    private final AdminGestionService gestion;
    private final OportunidadLaboralService oportunidades;

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, entre 1 y 100";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño fuera de 1..100)";
    private static final String SOLO_ADMIN = "Rol distinto de ADMIN";

    private PageRequest page(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100) throw new BusinessRuleException("Paginación inválida: página desde 0 y tamaño entre 1 y 100.");
        return PageRequest.of(page, size, sort);
    }

    @Operation(summary = "Listar comunicados", description = "Exige rol ADMIN. Comunicados filtrados por texto y "
            + "alcance, en el orden pedido.")
    @ApiResponse(responseCode = "200", description = "Página de comunicados")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " u `orden` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/comunicados")
    public PaginaDTO<ComunicadoDTO> comunicados(
            @Parameter(description = "Texto a buscar en título o contenido; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "Alcance exacto (sin distinguir mayúsculas); vacío no filtra")
            @RequestParam(defaultValue = "") String alcance,
            @Parameter(description = "`recientes` (por fecha de emisión, descendente), `antiguos` o `titulo`")
            @RequestParam(defaultValue = "recientes") String orden,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        Sort sort = switch (orden) {
            case "recientes" -> Sort.by(Sort.Direction.DESC, "fechaEmision").and(Sort.by(Sort.Direction.DESC, "id"));
            case "antiguos" -> Sort.by("fechaEmision", "id");
            case "titulo" -> Sort.by("titulo", "id");
            default -> throw new BusinessRuleException("Orden inválido.");
        };
        return PaginaDTO.from(gestion.comunicados(filtro, alcance, page(page, size, sort)));
    }

    @Operation(summary = "Listar ofertas activas", description = "Exige rol ADMIN. Solo ofertas activas (las "
            + "cerradas no aparecen), de la más reciente a la más antigua. Los criterios se combinan con AND.")
    @ApiResponse(responseCode = "200", description = "Página de ofertas activas")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/oportunidades")
    public PaginaDTO<OportunidadLaboralDTO> oportunidades(
            @Parameter(description = "Texto a buscar en título, contenido, ubicación o nombre de etiqueta; vacío no "
                    + "filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "Modalidad exacta sin distinguir mayúsculas: `REMOTO`, `PRESENCIAL` o `HIBRIDO`")
            @RequestParam(required = false) String modalidad,
            @Parameter(description = "Nombres de etiqueta; basta con que la oferta tenga una")
            @RequestParam(required = false) List<String> etiquetas,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        return PaginaDTO.from(oportunidades.listarOportunidades(filtro, modalidad, etiquetas,
                page(page, size, Sort.by(Sort.Direction.DESC, "fechaCreacion", "id"))));
    }

    @Operation(summary = "Listar las postulaciones de una oferta", description = "Exige rol ADMIN. Postulaciones "
            + "de la oferta en cualquier estado, de la más antigua a la más reciente. La oferta puede estar cerrada.")
    @ApiResponse(responseCode = "200", description = "Página de postulaciones de la oferta")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @ApiResponse(responseCode = "404", description = "Oferta no encontrada")
    @GetMapping("/oportunidades/{id}/postulaciones")
    public PaginaDTO<PostulacionDTO> postulaciones(
            @Parameter(description = "ID de la oferta") @PathVariable Long id,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        return PaginaDTO.from(gestion.postulaciones(id, page(page, size, Sort.by("fechaCreacion", "id"))));
    }

    @Operation(summary = "Listar reportes", description = "Exige rol ADMIN. Reportes de usuarios filtrados por texto "
            + "y estado, del más reciente al más antiguo. Por defecto solo los PENDIENTE.")
    @ApiResponse(responseCode = "200", description = "Página de reportes")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " o `estado` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/reportes")
    public PaginaDTO<ReporteDTO> reportes(
            @Parameter(description = "Texto a buscar en motivo, descripción o nombre del reportante o del "
                    + "reportado; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "`TODOS`, `PENDIENTE`, `EN_REVISION`, `RESUELTO` o `DESCARTADO`")
            @RequestParam(defaultValue = "PENDIENTE") String estado,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (!java.util.Set.of("TODOS", "PENDIENTE", "EN_REVISION", "RESUELTO", "DESCARTADO").contains(estado))
            throw new BusinessRuleException("Estado de reporte inválido.");
        return PaginaDTO.from(gestion.reportes(filtro, estado, page(page, size, Sort.by(Sort.Direction.DESC, "fechaCreacion", "id"))));
    }

    @Operation(summary = "Listar publicaciones del foro", description = "Exige rol ADMIN. Publicaciones filtradas por "
            + "texto, de la más reciente a la más antigua.")
    @ApiResponse(responseCode = "200", description = "Página de publicaciones del foro")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/foro")
    public PaginaDTO<PublicacionForoDTO> foro(
            @Parameter(description = "Texto a buscar en título, contenido o nombre del autor; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        return PaginaDTO.from(gestion.foro(filtro, page(page, size, Sort.by(Sort.Direction.DESC, "fechaCreacion", "id"))));
    }

    @Operation(summary = "Listar las valoraciones de un trabajador", description = "Exige rol ADMIN. Valoraciones "
            + "recibidas por el trabajador, de la más reciente a la más antigua.")
    @ApiResponse(responseCode = "200", description = "Página de valoraciones del trabajador")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + ", sin `trabajadorId` o con un valor no "
            + "positivo")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @ApiResponse(responseCode = "404", description = "Trabajador no encontrado")
    @GetMapping("/valoraciones")
    public PaginaDTO<ValoracionDTO> valoraciones(
            @Parameter(description = "ID del trabajador valorado (obligatorio, mayor a cero)")
            @RequestParam Long trabajadorId,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (trabajadorId <= 0) throw new BusinessRuleException("Trabajador inválido.");
        return PaginaDTO.from(gestion.valoraciones(trabajadorId, page(page, size, Sort.by(Sort.Direction.DESC, "fechaCreacion", "id"))));
    }

    @Operation(summary = "Listar donaciones", description = "Exige rol ADMIN. Aportes filtrados por texto y estado de "
            + "la transferencia, del más reciente al más antiguo.")
    @ApiResponse(responseCode = "200", description = "Página de donaciones")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " o `estado` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/donaciones")
    public PaginaDTO<DonacionDTO> donaciones(
            @Parameter(description = "Texto a buscar en nombre o email del donante, mecanismo de pago o asunto de la "
                    + "transferencia; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "`TODAS`, `PENDIENTE`, `VERIFICADO` o `RECHAZADO`")
            @RequestParam(defaultValue = "TODAS") String estado,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (!java.util.Set.of("TODAS", "PENDIENTE", "VERIFICADO", "RECHAZADO").contains(estado))
            throw new BusinessRuleException("Estado de transferencia inválido.");
        return PaginaDTO.from(gestion.donaciones(filtro, estado, page(page, size, Sort.by(Sort.Direction.DESC, "fechaDonacion", "id"))));
    }

    @Operation(summary = "Listar suscripciones", description = "Exige rol ADMIN. Planes filtrados por texto y "
            + "vigencia, del inicio más reciente al más antiguo. `ACTIVAS` son las vigentes hoy (activas, con inicio "
            + "ya alcanzado y `fechaFin` nula o no vencida, inclusive) de cualquier nivel; `INACTIVAS`, el resto.")
    @ApiResponse(responseCode = "200", description = "Página de suscripciones")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " o `estado` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/suscripciones")
    public PaginaDTO<SuscripcionDTO> suscripciones(
            @Parameter(description = "Texto a buscar en nombre o email del usuario; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "`TODAS`, `ACTIVAS` (vigentes hoy) o `INACTIVAS`")
            @RequestParam(defaultValue = "TODAS") String estado,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (!java.util.Set.of("TODAS", "ACTIVAS", "INACTIVAS").contains(estado))
            throw new BusinessRuleException("Estado de suscripción inválido.");
        return PaginaDTO.from(gestion.suscripciones(filtro, estado, page(page, size, Sort.by(Sort.Direction.DESC, "fechaInicio", "id"))));
    }
    @Operation(summary = "Listar publicidades", description = "Exige rol ADMIN. Publicidades filtradas por texto y "
            + "estado, del inicio más reciente al más antiguo. `VIGENTES`: activas con hoy dentro del período "
            + "(inclusive); `INACTIVAS`: desactivadas; `VENCIDAS`: con `fechaFin` anterior a hoy, estén activas o no; "
            + "`PROGRAMADAS`: activas que todavía no empezaron.")
    @ApiResponse(responseCode = "200", description = "Página de publicidades")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " o `estado` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/publicidades")
    public PaginaDTO<com.al_lado.al_lado_project.dto.comunidad.PublicidadDTO> publicidades(
            @Parameter(description = "Texto a buscar en título o nombre o email del anunciante; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "`TODAS`, `VIGENTES`, `INACTIVAS`, `VENCIDAS` o `PROGRAMADAS`")
            @RequestParam(defaultValue = "TODAS") String estado,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (!java.util.Set.of("TODAS", "VIGENTES", "INACTIVAS", "VENCIDAS", "PROGRAMADAS").contains(estado)) throw new BusinessRuleException("Estado de publicidad inválido.");
        return PaginaDTO.from(gestion.publicidades(filtro, estado, page(page, size, Sort.by(Sort.Direction.DESC, "fechaInicio", "id"))));
    }

    @Operation(summary = "Listar empresas", description = "Exige rol ADMIN. Empleadores con su perfil empresarial "
            + "(o `perfil` nulo si no lo crearon), ordenados por nombre del empleador. `id` es el del empleador, no el "
            + "del perfil.")
    @ApiResponse(responseCode = "200", description = "Página de empleadores con su perfil")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION + " o `estado` no admitido")
    @ApiResponse(responseCode = "403", description = SOLO_ADMIN)
    @GetMapping("/empresas")
    public PaginaDTO<com.al_lado.al_lado_project.dto.admin.EmpresaAdminDTO> empresas(
            @Parameter(description = "Texto a buscar en nombre de empresa o CUIT del perfil, o nombre o email del "
                    + "empleador; vacío no filtra")
            @RequestParam(defaultValue = "") String filtro,
            @Parameter(description = "`TODAS`, `VERIFICADAS` (perfil verificado), `PENDIENTES` (perfil sin verificar) "
                    + "o `SIN_PERFIL`")
            @RequestParam(defaultValue = "TODAS") String estado,
            @Parameter(description = PAGINA) @RequestParam(defaultValue = "0") int page, @Parameter(description = TAMANIO) @RequestParam(defaultValue = "10") int size) {
        if (!java.util.Set.of("TODAS", "VERIFICADAS", "PENDIENTES", "SIN_PERFIL").contains(estado)) throw new BusinessRuleException("Estado de empresa inválido.");
        return PaginaDTO.from(gestion.empresas(filtro, estado, page(page, size, Sort.by("nombre", "id"))));
    }
}
