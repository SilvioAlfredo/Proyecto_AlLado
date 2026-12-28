package com.al_lado.al_lado_project.service.trabajo.impl;

import com.al_lado.al_lado_project.entity.comunidad.Notificacion;
import com.al_lado.al_lado_project.entity.trabajo.Etiqueta;
import com.al_lado.al_lado_project.entity.trabajo.OportunidadLaboral;
import com.al_lado.al_lado_project.repository.comunidad.NotificacionRepository;
import com.al_lado.al_lado_project.repository.trabajo.EtiquetaRepository;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.TrabajadorRepository;
import com.al_lado.al_lado_project.service.trabajo.AvisoNuevaOportunidadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Las etiquetas se comparan como en el matching de candidatos (sin tildes ni
 * mayúsculas): se resuelven contra el catálogo de etiquetas y luego una sola
 * consulta devuelve los destinatarios, sin recorrer trabajadores uno por uno.
 *
 * <p>Corre en una transacción propia ({@code REQUIRES_NEW}): se invoca después
 * del commit del alta, cuando la transacción original ya terminó.</p>
 */
@Service
@RequiredArgsConstructor
public class AvisoNuevaOportunidadServiceImpl implements AvisoNuevaOportunidadService {

    static final String TITULO = "Nueva oportunidad compatible";

    private final OportunidadLaboralRepository oportunidadRepository;
    private final EtiquetaRepository etiquetaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final NotificacionRepository notificacionRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int avisarTrabajadoresCompatibles(Long oportunidadId) {
        OportunidadLaboral oportunidad = oportunidadId == null ? null
                : oportunidadRepository.findById(oportunidadId).orElse(null);
        if (oportunidad == null || !oportunidad.isActiva() || oportunidad.getEtiquetas() == null) {
            return 0;
        }

        Set<String> nombresOferta = oportunidad.getEtiquetas().stream()
                .map(Etiqueta::getNombre)
                .map(OportunidadLaboralServiceImpl::normalizarTexto)
                .filter(nombre -> !nombre.isEmpty())
                .collect(Collectors.toSet());
        if (nombresOferta.isEmpty()) {
            return 0;
        }
        List<Long> etiquetaIds = etiquetaRepository.findAll().stream()
                .filter(e -> nombresOferta.contains(OportunidadLaboralServiceImpl.normalizarTexto(e.getNombre())))
                .map(Etiqueta::getId)
                .filter(Objects::nonNull)
                .toList();
        if (etiquetaIds.isEmpty()) {
            return 0;
        }

        Long autorId = oportunidad.getAutor() != null ? oportunidad.getAutor().getId() : null;
        String mensaje = "Se publicó \"" + oportunidad.getTitulo() + "\", que coincide con tus especialidades.";
        List<Notificacion> avisos = trabajadorRepository.findIdsParaAvisoNuevaOferta(etiquetaIds, autorId).stream()
                .map(id -> new Notificacion(trabajadorRepository.getReferenceById(id), TITULO, mensaje,
                        Notificacion.TIPO_NUEVA_OPORTUNIDAD, oportunidadId))
                .toList();
        notificacionRepository.saveAll(avisos);
        return avisos.size();
    }
}
