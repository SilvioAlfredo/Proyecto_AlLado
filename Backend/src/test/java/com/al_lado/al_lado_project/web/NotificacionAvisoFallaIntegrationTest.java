package com.al_lado.al_lado_project.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.service.trabajo.AvisoNuevaOportunidadService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * #72/#52: si crear los avisos falla después del commit, el alta igual responde
 * 201 y la oferta queda publicada (el fallo sólo se registra).
 */
@SpringBootTest
@AutoConfigureMockMvc
// Base H2 propia: hace commits reales y no debe depender del esquema compartido.
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:al_lado_notif_falla_it;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class NotificacionAvisoFallaIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EmpleadorRepository empleadorRepository;
    @Autowired private OportunidadLaboralRepository oportunidadRepository;
    @MockBean private AvisoNuevaOportunidadService avisoService;

    @Test
    void falloAlAvisar_respondeCreadoYLaOfertaPersiste() throws Exception {
        when(avisoService.avisarTrabajadoresCompatibles(any()))
                .thenThrow(new IllegalStateException("fallo simulado al avisar"));
        Empleador empleador = empleadorRepository.save(
                new Empleador("Empleador", "falla-" + UUID.randomUUID() + "@test.com", "x"));
        String cuerpo = """
            {"titulo":"T","contenido":"C","modalidad":"PRESENCIAL","activa":true,"autor":{"id":%d}}
            """.formatted(empleador.getId());

        String respuesta = mockMvc.perform(post("/oportunidades")
                        .with(authentication(new UsernamePasswordAuthenticationToken(
                                empleador, null, empleador.getAuthorities())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(respuesta).get("id").asLong();
        assertThat(oportunidadRepository.findById(id)).isPresent();
        verify(avisoService).avisarTrabajadoresCompatibles(id);
    }
}
