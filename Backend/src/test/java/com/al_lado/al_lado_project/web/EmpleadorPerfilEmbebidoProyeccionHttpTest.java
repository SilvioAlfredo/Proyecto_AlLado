package com.al_lado.al_lado_project.web;

import com.al_lado.al_lado_project.controller.usuario.EmpleadorController;
import com.al_lado.al_lado_project.entity.comunidad.PerfilEmpresarial;
import com.al_lado.al_lado_project.entity.usuario.Administrador;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.mappers.comunidad.PerfilEmpresarialMapper;
import com.al_lado.al_lado_project.mappers.trabajo.OportunidadLaboralResumenMapper;
import com.al_lado.al_lado_project.mappers.usuario.EmpleadorMapper;
import com.al_lado.al_lado_project.mappers.usuario.UsuarioResumenMapper;
import com.al_lado.al_lado_project.repository.seguridad.TokenRevocadoRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.repository.usuario.UsuarioRepository;
import com.al_lado.al_lado_project.security.config.SecurityConfig;
import com.al_lado.al_lado_project.security.jwt.JwtAuthenticationFilter;
import com.al_lado.al_lado_project.security.jwt.JwtUtils;
import com.al_lado.al_lado_project.security.service.UserDetailsServiceImpl;
import com.al_lado.al_lado_project.service.usuario.impl.EmpleadorServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AL-SEC-006: {@code GET /empleadores/{id}} embebe el perfil empresarial; el CUIT y los
 * emails sólo los ven el titular y ADMIN. Servicio y mappers reales.
 */
@WebMvcTest(EmpleadorController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, EmpleadorServiceImpl.class,
        EmpleadorMapper.class, PerfilEmpresarialMapper.class, UsuarioResumenMapper.class,
        OportunidadLaboralResumenMapper.class})
class EmpleadorPerfilEmbebidoProyeccionHttpTest {

    private static final String CUIT = "20-12345678-9";
    private static final String EMAIL_EMPLEADOR = "dueno@empresa.com";
    private static final String EMAIL_SUPERVISOR = "root@example.com";

    @Autowired private MockMvc mockMvc;
    @MockBean private EmpleadorRepository empleadorRepository;
    @MockBean private UsuarioRepository usuarioRepository;
    @MockBean private JwtUtils jwtUtils;
    @MockBean private UserDetailsServiceImpl userDetailsService;
    @MockBean private TokenRevocadoRepository tokenRevocadoRepository;

    private Empleador dueno;
    private Administrador admin;

    @BeforeEach
    void empleadorConPerfil() {
        dueno = new Empleador("Dueño", EMAIL_EMPLEADOR, "x");
        dueno.setId(7L);
        admin = new Administrador("Root", EMAIL_SUPERVISOR, "x", "TOTAL");
        admin.setId(1L);
        PerfilEmpresarial perfil = new PerfilEmpresarial("Acme", CUIT, "Fabrica", null, null, dueno);
        perfil.setId(40L);
        perfil.setVerificado(true);
        perfil.setSupervisadoPor(admin);
        dueno.setPerfilEmpresarial(perfil);
        when(empleadorRepository.findById(7L)).thenReturn(Optional.of(dueno));
    }

    private void esperarPerfilPublico(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfilEmpresarial.nombreEmpresa").value("Acme"))
                .andExpect(jsonPath("$.perfilEmpresarial.cuit").doesNotExist())
                .andExpect(jsonPath("$.perfilEmpresarial.supervisadoPor").doesNotExist())
                .andExpect(content().string(not(containsString(CUIT))))
                .andExpect(content().string(not(containsString(EMAIL_EMPLEADOR))))
                .andExpect(content().string(not(containsString(EMAIL_SUPERVISOR))));
    }

    private void esperarPerfilCompleto(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfilEmpresarial.cuit").value(CUIT))
                .andExpect(jsonPath("$.perfilEmpresarial.empleador.email").value(EMAIL_EMPLEADOR))
                .andExpect(jsonPath("$.perfilEmpresarial.supervisadoPor.email").value(EMAIL_SUPERVISOR));
    }

    @Test
    void anonimoRecibePerfilPublico() throws Exception {
        esperarPerfilPublico(get("/empleadores/7"));
    }

    @Test
    void otroEmpleadorRecibePerfilPublico() throws Exception {
        Empleador otro = new Empleador("Otro", "otro@empresa.com", "x");
        otro.setId(8L);
        esperarPerfilPublico(get("/empleadores/7").with(user(otro)));
    }

    @Test
    void titularRecibePerfilCompleto() throws Exception {
        esperarPerfilCompleto(get("/empleadores/7").with(user(dueno)));
    }

    @Test
    void adminRecibePerfilCompleto() throws Exception {
        esperarPerfilCompleto(get("/empleadores/7").with(user(admin)));
    }
}
