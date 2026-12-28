package com.al_lado.al_lado_project.service.trabajo.impl;

import com.al_lado.al_lado_project.dto.trabajo.OportunidadLaboralDTO;
import com.al_lado.al_lado_project.dto.usuario.UsuarioResumenDTO;
import com.al_lado.al_lado_project.entity.trabajo.OportunidadLaboral;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.entity.usuario.Usuario;
import com.al_lado.al_lado_project.event.OportunidadPublicadaEvent;
import com.al_lado.al_lado_project.exception.BusinessRuleException;
import com.al_lado.al_lado_project.mappers.trabajo.OportunidadLaboralMapper;
import com.al_lado.al_lado_project.repository.trabajo.EtiquetaRepository;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.repository.usuario.TrabajadorRepository;
import com.al_lado.al_lado_project.service.usuario.SuscripcionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * #72/#52 (RF-12, HU-09): el alta de una oferta avisa a los trabajadores
 * compatibles mediante {@link OportunidadPublicadaEvent}. Editar o reactivar
 * una oferta existente no vuelve a publicar el evento, y un alta rechazada
 * tampoco.
 */
@ExtendWith(MockitoExtension.class)
class OportunidadPublicadaEventoTest {

    private static final long EMPLEADOR_ID = 5L;

    @Mock
    private OportunidadLaboralRepository repository;
    @Mock
    private EmpleadorRepository empleadorRepository;
    @Mock
    private EtiquetaRepository etiquetaRepository;
    @Mock
    private OportunidadLaboralMapper mapper;
    @Mock
    private TrabajadorRepository trabajadorRepository;
    @Mock
    private SuscripcionService suscripcionService;

    private final List<Object> eventos = new ArrayList<>();
    private Empleador empleador;
    private OportunidadLaboralServiceImpl service;

    @BeforeEach
    void setUp() {
        empleador = new Empleador();
        empleador.setId(EMPLEADOR_ID);
        empleador.setEmail("e5@mail.com");
        autenticarComo(empleador);
        when(empleadorRepository.findByIdForUpdate(EMPLEADOR_ID)).thenReturn(Optional.of(empleador));
        service = new OportunidadLaboralServiceImpl(repository, empleadorRepository,
                etiquetaRepository, mapper, trabajadorRepository, suscripcionService, eventos::add);
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private static void autenticarComo(Usuario u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities()));
    }

    private static OportunidadLaboralDTO dto(Long id, boolean activa) {
        OportunidadLaboralDTO dto = new OportunidadLaboralDTO();
        dto.setId(id);
        dto.setTitulo("Plomero");
        dto.setContenido("Arreglo de cañería");
        dto.setActiva(activa);
        UsuarioResumenDTO autor = new UsuarioResumenDTO();
        autor.setId(EMPLEADOR_ID);
        dto.setAutor(autor);
        return dto;
    }

    private static OportunidadLaboral guardadaConId(OportunidadLaboral o, Long id) {
        o.setId(id);
        return o;
    }

    @Test
    void altaNueva_publicaUnEventoConElIdDeLaOferta() {
        when(mapper.toEntity(any())).thenReturn(new OportunidadLaboral());
        when(suscripcionService.puedePublicarOferta(EMPLEADOR_ID)).thenReturn(true);
        when(repository.save(any())).thenAnswer(inv -> guardadaConId(inv.getArgument(0), 42L));

        service.guardar(dto(null, true));

        assertEquals(List.of(new OportunidadPublicadaEvent(42L)), eventos);
    }

    @Test
    void edicion_noVuelveAPublicarElEvento() {
        OportunidadLaboral existente = guardadaConId(new OportunidadLaboral(), 42L);
        existente.setAutor(empleador);
        existente.setActiva(true);
        when(repository.findById(42L)).thenReturn(Optional.of(existente));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.guardar(dto(42L, true));

        assertEquals(List.of(), eventos);
    }

    @Test
    void reactivacion_noVuelveAPublicarElEvento() {
        OportunidadLaboral cerrada = guardadaConId(new OportunidadLaboral(), 42L);
        cerrada.setAutor(empleador);
        cerrada.setActiva(false);
        when(repository.findById(42L)).thenReturn(Optional.of(cerrada));
        when(suscripcionService.puedePublicarOferta(EMPLEADOR_ID)).thenReturn(true);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.guardar(dto(42L, true));

        assertEquals(List.of(), eventos);
    }

    @Test
    void altaRechazadaPorLimite_noPublicaElEvento() {
        when(mapper.toEntity(any())).thenReturn(new OportunidadLaboral());
        when(suscripcionService.puedePublicarOferta(EMPLEADOR_ID)).thenReturn(false);

        assertThrows(BusinessRuleException.class, () -> service.guardar(dto(null, true)));

        assertEquals(List.of(), eventos);
    }
}
