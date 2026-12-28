package com.al_lado.al_lado_project.service.trabajo.impl;

import com.al_lado.al_lado_project.dto.trabajo.ContactoEmpleadorDTO;
import com.al_lado.al_lado_project.dto.trabajo.FiltrosOportunidadesDTO;
import com.al_lado.al_lado_project.dto.trabajo.CandidatoMatchingDTO;
import com.al_lado.al_lado_project.dto.trabajo.OportunidadLaboralDTO;
import com.al_lado.al_lado_project.entity.trabajo.OportunidadLaboral;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.entity.usuario.Trabajador;
import com.al_lado.al_lado_project.entity.usuario.Usuario;
import com.al_lado.al_lado_project.event.OportunidadPublicadaEvent;
import com.al_lado.al_lado_project.exception.BusinessRuleException;
import com.al_lado.al_lado_project.exception.ResourceNotFoundException;
import com.al_lado.al_lado_project.entity.trabajo.Etiqueta;
import com.al_lado.al_lado_project.repository.usuario.TrabajadorRepository;
import com.al_lado.al_lado_project.repository.trabajo.EtiquetaRepository;
import com.al_lado.al_lado_project.security.SecurityUtils;
import com.al_lado.al_lado_project.service.trabajo.OportunidadLaboralService;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.mappers.trabajo.OportunidadLaboralMapper;
import com.al_lado.al_lado_project.service.usuario.SuscripcionService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OportunidadLaboralServiceImpl implements OportunidadLaboralService {

    private final OportunidadLaboralRepository repository;
    private final EmpleadorRepository empleadorRepository;
    private final EtiquetaRepository etiquetaRepository;
    private final OportunidadLaboralMapper mapper;
    private final TrabajadorRepository trabajadorRepository;
    private final SuscripcionService suscripcionService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<OportunidadLaboralDTO> obtenerTodas() {
        return repository.findAll().stream()
                .map(this::proyectar)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OportunidadLaboralDTO> listarOportunidades(String filtro, Pageable pageable) {
        return repository.findAll(specBusqueda(filtro, null, null), pageable).map(this::proyectar);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OportunidadLaboralDTO> listarOportunidades(String filtro, String modalidad, List<String> etiquetas, Pageable pageable) {
        return repository.findAll(specBusqueda(filtro, modalidad, etiquetas), pageable).map(this::proyectar);
    }

    /**
     * RF-02: búsqueda combinada de oportunidades. Todos los criterios son opcionales
     * y se acumulan con AND; dentro del texto libre van unidos con OR.
     *
     * @param filtro    texto libre: se compara contra título, contenido, ubicación y
     *                  nombre de etiqueta
     * @param modalidad modalidad exacta sin distinguir mayúsculas
     *                  (REMOTO / PRESENCIAL / HIBRIDO)
     * @param etiquetas la oportunidad debe tener al menos una de estas etiquetas
     * @return sólo oportunidades <b>activas</b>
     */
    @Override
    @Transactional(readOnly = true)
    public List<OportunidadLaboralDTO> buscarPorFiltros(String filtro, String modalidad, List<String> etiquetas) {
        return repository.findAll(specBusqueda(filtro, modalidad, etiquetas)).stream()
                .map(this::proyectar)
                .collect(Collectors.toList());
    }

    /**
     * Specification compartida por listarOportunidades() y buscarPorFiltros(), para que
     * ambos caminos definan "activa" y el texto libre exactamente igual.
     *
     * Se hace un único LEFT JOIN con "etiquetas" cuando hace falta, porque tanto el
     * texto libre como la selección de etiquetas usan la misma asociación. El join
     * puede repetir la misma oportunidad varias veces, por eso se fuerza distinct().
     */
    private Specification<OportunidadLaboral> specBusqueda(String filtro, String modalidad, List<String> etiquetas) {
        return specBusqueda(filtro, modalidad, etiquetas, false);
    }

    private Specification<OportunidadLaboral> specBusqueda(String filtro, String modalidad, List<String> etiquetas, boolean soloDestacadas) {
        return specBusqueda(filtro, modalidad, etiquetas, soloDestacadas, null, null);
    }

    /**
     * Specification compartida con filtros opcionales de ubicación y sector.
     * Todos los criterios son opcionales y se acumulan con AND; dentro del texto
     * libre van unidos con OR. Devuelve sólo oportunidades activas.
     */
    private Specification<OportunidadLaboral> specBusqueda(String filtro, String modalidad, List<String> etiquetas,
                                                           boolean soloDestacadas, String ubicacion, String sector) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Sólo oportunidades activas
            predicates.add(criteriaBuilder.isTrue(root.get("activa")));

            // HU empleador "Oportunidad laboral pro": filtrar solo destacadas
            if (soloDestacadas) {
                predicates.add(criteriaBuilder.isTrue(root.get("destacada")));
            }

            // Ubicación exacta (sin distinguir mayúsculas)
            if (ubicacion != null && !ubicacion.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("ubicacion")),
                        ubicacion.trim().toLowerCase()));
            }

            // Sector exacto (sin distinguir mayúsculas)
            if (sector != null && !sector.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("sector")),
                        sector.trim().toLowerCase()));
            }

            boolean hayFiltro = filtro != null && !filtro.trim().isEmpty();
            List<String> nombresEtiqueta = normalizarEtiquetas(etiquetas);
            boolean hayEtiquetas = !nombresEtiqueta.isEmpty();

            // El mismo join cubre las dos condiciones que necesitan "etiquetas"
            Join<Object, Object> etiquetasJoin = (hayFiltro || hayEtiquetas)
                    ? root.join("etiquetas", JoinType.LEFT)
                    : null;

            // Texto libre: título, contenido, ubicación o nombre de etiqueta
            if (hayFiltro) {
                String patron = "%" + filtro.trim().toLowerCase() + "%";
                Predicate coincideTitulo = criteriaBuilder.like(criteriaBuilder.lower(root.get("titulo")), patron);
                Predicate coincideContenido = criteriaBuilder.like(criteriaBuilder.lower(root.get("contenido")), patron);
                Predicate coincideUbicacion = criteriaBuilder.like(criteriaBuilder.lower(root.get("ubicacion")), patron);
                Predicate coincideEtiqueta = criteriaBuilder.like(criteriaBuilder.lower(etiquetasJoin.get("nombre")), patron);

                predicates.add(criteriaBuilder.or(coincideTitulo, coincideContenido, coincideUbicacion, coincideEtiqueta));
            }

            // Modalidad exacta
            if (modalidad != null && !modalidad.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("modalidad")),
                        modalidad.trim().toLowerCase()));
            }

            // Al menos una de las etiquetas pedidas (en minúsculas: lower() del lado izquierdo)
            if (hayEtiquetas) {
                Expression<String> nombreEtiqueta = criteriaBuilder.lower(etiquetasJoin.get("nombre"));
                predicates.add(nombreEtiqueta.in(nombresEtiqueta));
            }

            // El join sobre "etiquetas" puede duplicar filas de la misma oportunidad
            if (hayFiltro || hayEtiquetas) {
                query.distinct(true);
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Limpia la lista de etiquetas pedidas: quita nulos, espacios y vacíos, pasa a
     * minúsculas y elimina repetidos. Devuelve lista inmutable si la entrada es null.
     */
    private List<String> normalizarEtiquetas(List<String> etiquetas) {
        if (etiquetas == null) {
            return List.of();
        }
        return etiquetas.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toLowerCase)
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OportunidadLaboralDTO obtenerPorId(Long id) {
        OportunidadLaboral oportunidad = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Oportunidad no encontrada con ID: " + id));
        return proyectar(oportunidad);
    }

    /**
     * Elige la proyección de la oferta según quién pregunta (AL-SEC-006).
     *
     * <p>El empleador titular de la oferta y ADMIN ven la ficha completa, con el
     * detalle de postulantes; el resto recibe la proyección pública, sin el listado
     * de postulaciones (sólo el conteo) y con el autor sin datos de contacto.</p>
     *
     * @param oportunidad oferta a convertir, o {@code null}
     */
    private OportunidadLaboralDTO proyectar(OportunidadLaboral oportunidad) {
        if (oportunidad == null) return null;
        Long autorId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
        return SecurityUtils.canViewPrivateDataOf(autorId)
                ? mapper.toDTO(oportunidad)
                : mapper.toDTOPublic(oportunidad);
    }

    /**
     * Contacto del empleador de la oferta (AL-SEC-006).
     *
     * <p>El correo electrónico y el teléfono no forman parte del detalle público de la
     * oferta: los entrega sólo este endpoint, y sólo a quien tiene relación con ella:
     * el empleador titular, un administrador o el trabajador que se postuló.</p>
     *
     * @param id identificador de la oferta
     * @return nombre, email y teléfono del empleador
     * @throws com.al_lado.al_lado_project.exception.ResourceNotFoundException si no existe la oferta
     * @throws org.springframework.security.access.AccessDeniedException si no tiene relación con la oferta
     */
    @Override
    @Transactional(readOnly = true)
    public ContactoEmpleadorDTO obtenerContacto(Long id) {
        OportunidadLaboral oportunidad = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Oportunidad no encontrada con ID: " + id));

        Usuario autor = oportunidad.getAutor();
        Long actualId = SecurityUtils.currentUserId();

        boolean esTitular = autor != null && autor.getId() != null && autor.getId().equals(actualId);
        boolean sePostulo = actualId != null && oportunidad.getPostulaciones() != null
                && oportunidad.getPostulaciones().stream()
                        .anyMatch(p -> p.getAutor() != null && actualId.equals(p.getAutor().getId()));

        if (!SecurityUtils.isAdmin() && !esTitular && !sePostulo) {
            throw new AccessDeniedException("Sólo el titular de la oferta, un administrador o un postulante pueden ver el contacto.");
        }

        ContactoEmpleadorDTO contacto = new ContactoEmpleadorDTO();
        contacto.setNombre(autor != null ? autor.getNombre() : null);
        contacto.setEmail(autor != null ? autor.getEmail() : null);
        contacto.setTelefono(autor != null ? autor.getTelefono() : null);
        return contacto;
    }

    /**
     * Mecanismo: la transacción arranca bloqueando el <b>empleador</b>
     * ({@code findByIdForUpdate}), no la oferta. Ese lock serializa las altas
     * concurrentes del mismo propietario, de modo que la comprobación de cupo
     * ({@code puedePublicarOferta}) y el {@code save} posterior no se intercalen
     * entre transacciones. Las ofertas de empleadores distintos no comparten lock.
     *
     * <p>Al editar se recarga la entidad existente y se actualizan sus campos: se trabaja
     * sobre una entidad gestionada, por lo que no se crea un registro nuevo ni se
     * pierden los campos no enviados en el DTO (salvo los que sí se sobrescriben).</p>
     */
    @Override
    @Transactional
    public OportunidadLaboralDTO guardar(OportunidadLaboralDTO dto) {
        if (dto.getAutor() == null || dto.getAutor().getId() == null) {
            throw new BusinessRuleException("El autor (Empleador) es obligatorio para crear la oportunidad.");
        }

        Long autorId = dto.getAutor().getId();
        // Carga con bloqueo pesimista: serializa peticiones concurrentes del
        // mismo empleador para que el control de limite (puedePublicarOferta)
        // y el save posterior no sufran check-then-act entre transacciones.
        Empleador empleador = empleadorRepository.findByIdForUpdate(autorId)
                .orElseThrow(() -> new ResourceNotFoundException("Empleador no encontrado con ID: " + autorId));

        OportunidadLaboral oportunidad = dto.getId() != null ?
                repository.findById(dto.getId()).orElseThrow(() -> new ResourceNotFoundException("Oportunidad no encontrada con ID: " + dto.getId()))
                : mapper.toEntity(dto);

        boolean esNueva = (dto.getId() == null);

        // Titularidad ANTES de mutar: crear exige ser el propio empleador;
        // actualizar exige ser el dueño original (o admin) e impide transferir
        // la oferta cambiando el autor desde el DTO.
        if (esNueva) {
            SecurityUtils.requireSelfOrAdmin(autorId);
        } else {
            Long propietarioId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
            SecurityUtils.requireSelfOrAdmin(propietarioId);
            if (!autorId.equals(propietarioId) && !SecurityUtils.isAdmin()) {
                throw new BusinessRuleException("No puede transferir una oferta a otro empleador.");
            }
        }

        oportunidad.setTitulo(dto.getTitulo());
        oportunidad.setContenido(dto.getContenido());
        oportunidad.setUbicacion(dto.getUbicacion());
        oportunidad.setModalidad(dto.getModalidad());
        oportunidad.setRangoSalarial(dto.getRangoSalarial());
        oportunidad.setLatitud(dto.getLatitud());
        oportunidad.setLongitud(dto.getLongitud());
        oportunidad.setDiaSemanaRequerido(dto.getDiaSemanaRequerido());
        oportunidad.setHoraInicioRequerida(dto.getHoraInicioRequerida());
        oportunidad.setHoraFinRequerida(dto.getHoraFinRequerida());
        oportunidad.setAutor(empleador);

        // Las etiquetas se resuelven contra el repositorio para trabajar
        // siempre con entidades gestionadas (evita duplicados por unique
        // y re-inserciones en lote al reasignar la coleccion completa).
        if (dto.getEtiquetas() != null) {
            Set<Etiqueta> etiquetas = dto.getEtiquetas().stream()
                    .map(e -> resolverEtiqueta(e.getId(), e.getNombre()))
                    .collect(Collectors.toSet());
            oportunidad.setEtiquetas(etiquetas);
        }

        if (esNueva) {
            oportunidad.setActiva(true);

            // RF-04, HU-01: Verificar límite de ofertas del plan Básico (3 ofertas/mes)
            if (!suscripcionService.puedePublicarOferta(autorId)) {
                throw new BusinessRuleException("Límite mensual de ofertas alcanzado. " +
                    "Actualiza a Nivel Pro para publicar ofertas ilimitadas.");
            }
        } else {
            boolean reactivando = !oportunidad.isActiva() && dto.isActiva();
            if (reactivando && !suscripcionService.puedePublicarOferta(autorId)) {
                throw new BusinessRuleException("Límite mensual de ofertas alcanzado. " +
                    "Actualiza a Nivel Pro para publicar ofertas ilimitadas.");
            }
            oportunidad.setActiva(dto.isActiva());
        }

        // HU empleador "Oportunidad laboral pro": destacar exige plan PRO vigente.
        if (dto.isDestacada() && !suscripcionService.esProVigente(autorId)) {
            throw new BusinessRuleException("Destacar una oferta requiere una suscripción PRO vigente.");
        }
        oportunidad.setDestacada(dto.isDestacada());

        // Se persiste la entidad con su ID asignado.
        OportunidadLaboral guardada = repository.save(oportunidad);

        // RF-12/HU-09 (#72/#52): sólo el alta avisa a los trabajadores compatibles.
        // El aviso corre después del commit (ver NotificacionNuevaOportunidadListener),
        // así que si esta transacción se revierte nadie recibe nada. Editar, cerrar o
        // reactivar la misma oferta no vuelve a avisar.
        if (esNueva && guardada != null && guardada.getId() != null) {
            eventPublisher.publishEvent(new OportunidadPublicadaEvent(guardada.getId()));
        }

        return mapper.toDTO(guardada);
    }

    private Etiqueta resolverEtiqueta(Long id, String nombre) {
        if (id != null) {
            return etiquetaRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Etiqueta no encontrada con ID: " + id));
        }
        String nombreNormalizado = nombre != null ? nombre.trim() : null;
        if (nombreNormalizado == null || nombreNormalizado.isEmpty()) {
            throw new BusinessRuleException("El nombre de la etiqueta es obligatorio.");
        }
        return etiquetaRepository.findByNombreIgnoreCase(nombreNormalizado)
                .orElseGet(() -> etiquetaRepository.save(new Etiqueta(nombreNormalizado)));
    }

    private List<Trabajador> encontrarTrabajadoresPorEtiqueta(String nombreEtiqueta) {
        // Consulta delegada a la BD (JOIN indexado + FETCH de preferencia):
        // evita cargar toda la tabla de trabajadores a memoria.
        return trabajadorRepository.findByEspecialidadNombreIgnoreCase(nombreEtiqueta);
    }

    @Override
    @Transactional
    public OportunidadLaboralDTO cerrarOportunidad(Long id) {
        OportunidadLaboral oportunidad = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Oportunidad no encontrada con ID: " + id));

        Long propietarioId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
        SecurityUtils.requireSelfOrAdmin(propietarioId);

        oportunidad.setActiva(false);
        return mapper.toDTO(repository.save(oportunidad));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        OportunidadLaboral oportunidad = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Oportunidad no encontrada con ID: " + id));
        Long propietarioId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
        SecurityUtils.requireSelfOrAdmin(propietarioId);
        try {
            repository.delete(oportunidad);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new BusinessRuleException("No se puede eliminar la oferta porque tiene postulaciones asociadas.");
        }
    }

    @Override
    public List<Trabajador> obtenerTrabajadoresPorEtiqueta(String nombreEtiqueta) {
        return encontrarTrabajadoresPorEtiqueta(nombreEtiqueta);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OportunidadLaboralDTO> listarConFiltros(FiltrosOportunidadesDTO filtros, Pageable pageable) {
        String filtro = filtros != null ? filtros.getFiltro() : null;
        String modalidad = filtros != null ? filtros.getModalidad() : null;
        List<String> etiquetas = filtros != null && filtros.getEtiquetas() != null
                ? filtros.getEtiquetas() : null;
        boolean soloDestacadas = filtros != null && Boolean.TRUE.equals(filtros.getSoloDestacadas());
        String ubicacion = filtros != null ? filtros.getUbicacion() : null;
        String sector = filtros != null ? filtros.getSector() : null;

        return repository.findAll(
                specBusqueda(filtro, modalidad, etiquetas, soloDestacadas, ubicacion, sector),
                pageable
        ).map(this::proyectar);
    }
    @Override
    @Transactional(readOnly = true)
    public Page<OportunidadLaboralDTO> listarPublicas(
            FiltrosOportunidadesDTO filtros,
            Pageable pageable) {

        String filtro = filtros != null ? filtros.getFiltro() : null;
        String modalidad = filtros != null ? filtros.getModalidad() : null;
        List<String> etiquetas = filtros != null && filtros.getEtiquetas() != null
                ? filtros.getEtiquetas() : null;
        boolean soloDestacadas = filtros != null
                && Boolean.TRUE.equals(filtros.getSoloDestacadas());
        String ubicacion = filtros != null ? filtros.getUbicacion() : null;
        String sector = filtros != null ? filtros.getSector() : null;

        return repository.findAll(
                specBusqueda(
                        filtro,
                        modalidad,
                        etiquetas,
                        soloDestacadas,
                        ubicacion,
                        sector
                ).and((root, query, cb) ->
                        cb.isTrue(root.get("activa"))),
                pageable
        ).map(mapper::toDTOPublic);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OportunidadLaboralDTO> propuestasProParaTrabajador(Long trabajadorId) {
        SecurityUtils.requireSelfOrAdmin(trabajadorId);
        if (!suscripcionService.esProVigente(trabajadorId)) {
            throw new BusinessRuleException("Acceder a propuestas PRO requiere una suscripción PRO vigente.");
        }
        Trabajador trabajador = trabajadorRepository.findById(trabajadorId)
                .orElseThrow(() -> new ResourceNotFoundException("Trabajador no encontrado con ID: " + trabajadorId));

        List<String> especialidades = trabajador.getEspecialidades() == null ? List.of()
                : trabajador.getEspecialidades().stream()
                        .map(e -> e.getNombre())
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());
        if (especialidades.isEmpty()) {
            return List.of();
        }

        return buscarPorFiltros(null, null, especialidades).stream()
                .sorted(Comparator.comparing(OportunidadLaboralDTO::isDestacada).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Ordena candidatos por especialidades coincidentes, distancia real y horario.
     */
    @Override
    @Transactional(readOnly = true)
    public List<CandidatoMatchingDTO> candidatosParaOportunidad(Long oportunidadId, double radioKm) {
        if (!Double.isFinite(radioKm) || radioKm <= 0 || radioKm > 200) {
            throw new BusinessRuleException("El radio debe ser mayor que 0 y no superar 200 km.");
        }
        OportunidadLaboral oportunidad = repository.findById(oportunidadId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Oportunidad no encontrada con ID: " + oportunidadId));
        Long propietarioId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
        SecurityUtils.requireSelfOrAdmin(propietarioId);
        if (!oportunidad.isActiva()) {
            return List.of();
        }

        boolean esRemota = "REMOTO".equalsIgnoreCase(oportunidad.getModalidad());
        if (!esRemota && (oportunidad.getLatitud() == null || oportunidad.getLongitud() == null)) {
            throw new BusinessRuleException("La oportunidad debe tener coordenadas para buscar candidatos por radio.");
        }

        Set<String> etiquetasOferta = oportunidad.getEtiquetas() == null ? Set.of()
                : oportunidad.getEtiquetas().stream()
                        .map(Etiqueta::getNombre)
                        .map(OportunidadLaboralServiceImpl::normalizarTexto)
                        .filter(nombre -> !nombre.isEmpty())
                        .collect(Collectors.toSet());
        return trabajadorRepository.findAllHabilitadosParaMatching().stream()
                .map(trabajador -> puntuarCandidato(trabajador, oportunidad, etiquetasOferta,
                        radioKm, esRemota))
                .filter(Objects::nonNull)
                .filter(candidato -> !etiquetasOferta.isEmpty()
                        && !candidato.getEspecialidadesCoincidentes().isEmpty())
                .filter(candidato -> !candidato.isHorarioRequerido()
                        || candidato.isDisponibilidadCoincidente())
                .sorted(Comparator.comparingInt(CandidatoMatchingDTO::getPuntuacion).reversed()
                        .thenComparingDouble(CandidatoMatchingDTO::getDistanciaKm)
                        .thenComparing(CandidatoMatchingDTO::getNombre,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(CandidatoMatchingDTO::getTrabajadorId))
                .collect(Collectors.toList());
    }

    private CandidatoMatchingDTO puntuarCandidato(Trabajador trabajador,
                                                   OportunidadLaboral oportunidad,
                                                   Set<String> etiquetasOferta,
                                                   double radioKm,
                                                   boolean esRemota) {
        List<String> coincidentes = trabajador.getEspecialidades() == null ? List.of()
                : trabajador.getEspecialidades().stream()
                        .filter(etiqueta -> etiquetasOferta.contains(normalizarTexto(etiqueta.getNombre())))
                        .map(Etiqueta::getNombre)
                        .filter(Objects::nonNull)
                        .distinct()
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .collect(Collectors.toList());

        double distanciaKm;
        if (esRemota) {
            distanciaKm = 0;
        } else if (trabajador.getLatitud() == null || trabajador.getLongitud() == null) {
            return null;
        } else {
            distanciaKm = distanciaKm(oportunidad.getLatitud(), oportunidad.getLongitud(),
                    trabajador.getLatitud(), trabajador.getLongitud());
            if (distanciaKm > radioKm) {
                return null;
            }
        }
        boolean disponibilidadDeclarada = trabajador.getHorarios() != null
                && !trabajador.getHorarios().isEmpty();
        boolean horarioRequerido = oportunidad.getDiaSemanaRequerido() != null
                && oportunidad.getHoraInicioRequerida() != null
                && oportunidad.getHoraFinRequerida() != null;
        boolean disponibilidadCoincidente = !horarioRequerido || (trabajador.getHorarios() != null
                && trabajador.getHorarios().stream().anyMatch(h ->
                    oportunidad.getDiaSemanaRequerido().equalsIgnoreCase(h.getDiaSemana())
                    && h.getHoraInicio().isBefore(oportunidad.getHoraFinRequerida())
                    && oportunidad.getHoraInicioRequerida().isBefore(h.getHoraFin())));

        int puntuacionHabilidades = etiquetasOferta.isEmpty() ? 0
                : (int) Math.round(60.0 * coincidentes.size() / etiquetasOferta.size());
        int puntuacionDistancia = esRemota ? 25
                : (int) Math.round(25.0 * Math.max(0, 1.0 - distanciaKm / radioKm));
        int puntuacionDisponibilidad = horarioRequerido && disponibilidadCoincidente ? 15 : 0;

        CandidatoMatchingDTO candidato = new CandidatoMatchingDTO();
        candidato.setTrabajadorId(trabajador.getId());
        candidato.setNombre(trabajador.getNombre());
        candidato.setSector(trabajador.getSector());
        candidato.setEspecialidadesCoincidentes(coincidentes);
        candidato.setDistanciaKm(Math.round(distanciaKm * 100.0) / 100.0);
        candidato.setDentroDelRadio(true);
        candidato.setDisponibilidadDeclarada(disponibilidadDeclarada);
        candidato.setDisponibilidadCoincidente(disponibilidadCoincidente);
        candidato.setHorarioRequerido(horarioRequerido);
        candidato.setPuntuacion(Math.min(100,
                puntuacionHabilidades + puntuacionDistancia + puntuacionDisponibilidad));
        return candidato;
    }

    private double distanciaKm(double lat1, double lon1, double lat2, double lon2) {
        final double radioTierraKm = 6371.0088;
        double diferenciaLatitud = Math.toRadians(lat2 - lat1);
        double diferenciaLongitud = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(diferenciaLatitud / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(diferenciaLongitud / 2), 2);
        a = Math.max(0, Math.min(1, a));
        return 2 * radioTierraKm * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /**
     * Forma comparable de un nombre de etiqueta: sin espacios extremos, sin tildes,
     * en minúsculas y con espacios simples. La comparten el matching de candidatos y
     * el aviso de ofertas nuevas para que ambos consideren iguales las mismas etiquetas.
     */
    static String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return java.text.Normalizer.normalize(texto.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase()
                .replaceAll("\\s+", " ");
    }
}