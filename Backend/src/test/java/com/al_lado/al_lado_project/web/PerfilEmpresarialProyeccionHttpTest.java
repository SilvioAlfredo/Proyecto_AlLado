package com.al_lado.al_lado_project.web;

import com.al_lado.al_lado_project.controller.comunidad.PerfilEmpresarialController;
import com.al_lado.al_lado_project.entity.comunidad.PerfilEmpresarial;
import com.al_lado.al_lado_project.entity.usuario.Administrador;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.mappers.comunidad.PerfilEmpresarialMapper;
import com.al_lado.al_lado_project.mappers.usuario.UsuarioResumenMapper;
import com.al_lado.al_lado_project.repository.comunidad.PerfilEmpresarialRepository;
import com.al_lado.al_lado_project.repository.seguridad.TokenRevocadoRepository;
import com.al_lado.al_lado_project.repository.usuario.AdministradorRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.security.config.SecurityConfig;
import com.al_lado.al_lado_project.security.jwt.JwtAuthenticationFilter;
import com.al_lado.al_lado_project.security.jwt.JwtUtils;
import com.al_lado.al_lado_project.security.service.UserDetailsServiceImpl;
import com.al_lado.al_lado_project.service.comunidad.impl.PerfilEmpresarialServiceImpl;
import com.al_lado.al_lado_project.service.usuario.SuscripcionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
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
 * AL-SEC-006: {@code GET /perfiles-empresariales/empleador/{id}} es público, pero el CUIT y
 * los emails del empleador y del supervisor sólo los ven el empleador titular y ADMIN.
 * Usa el servicio y los mappers reales; los principales son entidades, como en producción.
 */
@WebMvcTest(PerfilEmpresarialController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, PerfilEmpresarialServiceImpl.class,
        PerfilEmpresarialMapper.class, UsuarioResumenMapper.class})
class PerfilEmpresarialProyeccionHttpTest {

    private static final String CUIT = "20-12345678-9";
    private static final String EMAIL_EMPLEADOR = "dueno@empresa.com";
    private static final String EMAIL_SUPERVISOR = "root@example.com";
    private static final String URL = "/perfiles-empresariales/empleador/7";

    @Autowired private MockMvc mockMvc;
    @MockBean private PerfilEmpresarialRepository perfilRepository;
    @MockBean private EmpleadorRepository empleadorRepository;
    @MockBean private AdministradorRepository administradorRepository;
    @MockBean private SuscripcionService suscripcionService;
    @MockBean private JwtUtils jwtUtils;
    @MockBean private UserDetailsServiceImpl userDetailsService;
    @MockBean private TokenRevocadoRepository tokenRevocadoRepository;

    private Empleador dueno;
    private Administrador admin;

    @BeforeEach
    void perfilVerificado() {
        dueno = new Empleador("Dueño", EMAIL_EMPLEADOR, "x");
        dueno.setId(7L);
        admin = new Administrador("Root", EMAIL_SUPERVISOR, "x", "TOTAL");
        admin.setId(1L);
        PerfilEmpresarial perfil = new PerfilEmpresarial("Acme", CUIT, "Fabrica", "https://acme.com",
                "https://acme.com/logo.png", dueno);
        perfil.setId(40L);
        perfil.setVerificado(true);
        perfil.setSupervisadoPor(admin);
        when(perfilRepository.findByEmpleadorId(7L)).thenReturn(Optional.of(perfil));
    }

    private ResultActions esperarProyeccionPublica(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(40))
                .andExpect(jsonPath("$.nombreEmpresa").value("Acme"))
                .andExpect(jsonPath("$.descripcion").value("Fabrica"))
                .andExpect(jsonPath("$.sitioWeb").value("https://acme.com"))
                .andExpect(jsonPath("$.urlLogo").value("https://acme.com/logo.png"))
                .andExpect(jsonPath("$.verificado").value(true))
                .andExpect(jsonPath("$.empleador.id").value(7))
                .andExpect(jsonPath("$.empleador.nombre").value("Dueño"))
                .andExpect(jsonPath("$.cuit").doesNotExist())
                .andExpect(jsonPath("$.empleador.email").doesNotExist())
                .andExpect(jsonPath("$.supervisadoPor").doesNotExist())
                .andExpect(content().string(not(containsString(CUIT))))
                .andExpect(content().string(not(containsString(EMAIL_EMPLEADOR))))
                .andExpect(content().string(not(containsString(EMAIL_SUPERVISOR))));
    }

    private ResultActions esperarFichaCompleta(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(40))
                .andExpect(jsonPath("$.nombreEmpresa").value("Acme"))
                .andExpect(jsonPath("$.cuit").value(CUIT))
                .andExpect(jsonPath("$.empleador.id").value(7))
                .andExpect(jsonPath("$.empleador.email").value(EMAIL_EMPLEADOR))
                .andExpect(jsonPath("$.supervisadoPor.id").value(1))
                .andExpect(jsonPath("$.supervisadoPor.email").value(EMAIL_SUPERVISOR));
    }

    @Test
    void anonimoRecibeProyeccionPublica() throws Exception {
        esperarProyeccionPublica(get(URL));
    }

    @Test
    void otroEmpleadorRecibeProyeccionPublica() throws Exception {
        Empleador otro = new Empleador("Otro", "otro@empresa.com", "x");
        otro.setId(8L);
        esperarProyeccionPublica(get(URL).with(user(otro)));
    }

    @Test
    void empleadorTitularRecibeFichaCompleta() throws Exception {
        esperarFichaCompleta(get(URL).with(user(dueno)));
    }

    @Test
    void adminRecibeFichaCompleta() throws Exception {
        esperarFichaCompleta(get(URL).with(user(admin)));
    }

    @Test
    void empleadorSinPerfilSigueRecibiendo404() throws Exception {
        when(perfilRepository.findByEmpleadorId(9L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/perfiles-empresariales/empleador/9"))
                .andExpect(status().isNotFound());
    }
}
