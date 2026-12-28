package com.al_lado.al_lado_project.service.trabajo.impl;

import com.al_lado.al_lado_project.entity.comunidad.Notificacion;
import com.al_lado.al_lado_project.entity.trabajo.Etiqueta;
import com.al_lado.al_lado_project.entity.trabajo.OportunidadLaboral;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.entity.usuario.Trabajador;
import com.al_lado.al_lado_project.repository.comunidad.NotificacionRepository;
import com.al_lado.al_lado_project.repository.trabajo.EtiquetaRepository;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.TrabajadorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** #72/#52: casos en que no se avisa a nadie y forma de los avisos creados. */
@ExtendWith(MockitoExtension.class)
class AvisoNuevaOportunidadServiceImplTest {

    private static final long OFERTA_ID = 42L;
    private static final long AUTOR_ID = 5L;

    @Mock private OportunidadLaboralRepository oportunidadRepository;
    @Mock private EtiquetaRepository etiquetaRepository;
    @Mock private TrabajadorRepository trabajadorRepository;
    @Mock private NotificacionRepository notificacionRepository;

    private AvisoNuevaOportunidadServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AvisoNuevaOportunidadServiceImpl(oportunidadRepository, etiquetaRepository,
                trabajadorRepository, notificacionRepository);
    }

    private static Etiqueta etiqueta(Long id, String nombre) {
        Etiqueta e = new Etiqueta(nombre);
        e.setId(id);
        return e;
    }

    private static OportunidadLaboral oferta(boolean activa, Set<Etiqueta> etiquetas) {
        OportunidadLaboral o = new OportunidadLaboral();
        o.setId(OFERTA_ID);
        o.setTitulo("Arreglo de cañería");
        o.setActiva(activa);
        o.setEtiquetas(etiquetas);
        Empleador autor = new Empleador();
        autor.setId(AUTOR_ID);
        o.setAutor(autor);
        return o;
    }

    private void ofertaGuardada(OportunidadLaboral o) {
        when(oportunidadRepository.findById(OFERTA_ID)).thenReturn(Optional.of(o));
    }

    private void verificarQueNoAvisa(int resultado) {
        assertThat(resultado).isZero();
        verify(trabajadorRepository, never()).findIdsParaAvisoNuevaOferta(any(), any());
        verifyNoInteractions(notificacionRepository);
    }

    @Test
    void idNulo_noAvisa() {
        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(null));
        verifyNoInteractions(oportunidadRepository, etiquetaRepository);
    }

    @Test
    void ofertaInexistente_noAvisa() {
        when(oportunidadRepository.findById(OFERTA_ID)).thenReturn(Optional.empty());

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
        verifyNoInteractions(etiquetaRepository);
    }

    @Test
    void ofertaCerrada_noAvisa() {
        ofertaGuardada(oferta(false, Set.of(etiqueta(1L, "Plomería"))));

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
        verifyNoInteractions(etiquetaRepository);
    }

    @Test
    void etiquetasNulas_noAvisa() {
        ofertaGuardada(oferta(true, null));

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
        verifyNoInteractions(etiquetaRepository);
    }

    @Test
    void sinEtiquetas_noAvisa() {
        ofertaGuardada(oferta(true, new HashSet<>()));

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
        verifyNoInteractions(etiquetaRepository);
    }

    @Test
    void etiquetasQueNormalizanAVacio_noAvisa() {
        ofertaGuardada(oferta(true, Set.of(etiqueta(1L, "   "), etiqueta(2L, null))));

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
        verifyNoInteractions(etiquetaRepository);
    }

    @Test
    void etiquetasSinCoincidenciaEnElCatalogo_noAvisa() {
        ofertaGuardada(oferta(true, Set.of(etiqueta(1L, "Plomería"))));
        when(etiquetaRepository.findAll()).thenReturn(List.of(etiqueta(7L, "Jardinería")));

        verificarQueNoAvisa(service.avisarTrabajadoresCompatibles(OFERTA_ID));
    }

    @Test
    @SuppressWarnings("unchecked")
    void coincidenciaSinTildes_creaUnAvisoPorTrabajador() {
        ofertaGuardada(oferta(true, Set.of(etiqueta(1L, "Plomería"))));
        when(etiquetaRepository.findAll()).thenReturn(List.of(
                etiqueta(1L, "Plomería"), etiqueta(2L, " PLOMERIA "), etiqueta(3L, "Jardinería")));
        when(trabajadorRepository.findIdsParaAvisoNuevaOferta(any(), any())).thenReturn(List.of(10L, 11L));
        when(trabajadorRepository.getReferenceById(anyLong())).thenAnswer(inv -> {
            Trabajador t = new Trabajador();
            t.setId(inv.getArgument(0));
            return t;
        });

        int avisos = service.avisarTrabajadoresCompatibles(OFERTA_ID);

        assertThat(avisos).isEqualTo(2);
        ArgumentCaptor<java.util.Collection<Long>> ids = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(trabajadorRepository).findIdsParaAvisoNuevaOferta(ids.capture(), org.mockito.ArgumentMatchers.eq(AUTOR_ID));
        assertThat(ids.getValue()).containsExactlyInAnyOrder(1L, 2L);
        ArgumentCaptor<List<Notificacion>> guardadas = ArgumentCaptor.forClass(List.class);
        verify(notificacionRepository).saveAll(guardadas.capture());
        assertThat(guardadas.getValue()).extracting(n -> n.getDestinatario().getId())
                .containsExactly(10L, 11L);
        assertThat(guardadas.getValue()).allSatisfy(n -> {
            assertThat(n.getTipo()).isEqualTo(Notificacion.TIPO_NUEVA_OPORTUNIDAD);
            assertThat(n.getReferenciaId()).isEqualTo(OFERTA_ID);
            assertThat(n.getTitulo()).isEqualTo("Nueva oportunidad compatible");
            assertThat(n.getMensaje())
                    .isEqualTo("Se publicó \"Arreglo de cañería\", que coincide con tus especialidades.");
        });
    }
}
