package com.al_lado.al_lado_project.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.al_lado.al_lado_project.dto.trabajo.EtiquetaDTO;
import com.al_lado.al_lado_project.dto.trabajo.OportunidadLaboralDTO;
import com.al_lado.al_lado_project.dto.usuario.UsuarioResumenDTO;
import com.al_lado.al_lado_project.entity.comunidad.Notificacion;
import com.al_lado.al_lado_project.entity.perfil.PreferenciaNotificacion;
import com.al_lado.al_lado_project.entity.trabajo.Etiqueta;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.entity.usuario.Trabajador;
import com.al_lado.al_lado_project.repository.comunidad.NotificacionRepository;
import com.al_lado.al_lado_project.repository.trabajo.EtiquetaRepository;
import com.al_lado.al_lado_project.repository.trabajo.OportunidadLaboralRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.repository.usuario.TrabajadorRepository;
import com.al_lado.al_lado_project.service.trabajo.AvisoNuevaOportunidadService;
import com.al_lado.al_lado_project.service.trabajo.OportunidadLaboralService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * #72/#52 (RF-12, HU-09 CA-01): al publicar una oferta nueva, cada trabajador
 * cuyas especialidades coinciden recibe un aviso dentro de la app.
 *
 * <p>Corre sobre la aplicación completa (H2, sin transacción de test) para que
 * el commit sea real: el aviso se genera después del commit y nunca si la
 * transacción del alta se revierte. Los datos usan nombres únicos y se borran
 * al terminar, porque la base en memoria se comparte con otras clases.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
// Base H2 propia: las clases @DataJpaTest con @DirtiesContext borran el esquema
// compartido (al_lado_test, create-drop) y esta clase hace commits reales.
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:al_lado_notif_it;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class OportunidadPublicadaNotificacionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private OportunidadLaboralService oportunidadService;
    @Autowired private EmpleadorRepository empleadorRepository;
    @Autowired private TrabajadorRepository trabajadorRepository;
    @Autowired private EtiquetaRepository etiquetaRepository;
    @Autowired private OportunidadLaboralRepository oportunidadRepository;
    @Autowired private NotificacionRepository notificacionRepository;
    /** Espía del servicio real: permite comprobar que tras un rollback ni se intenta avisar. */
    @SpyBean private AvisoNuevaOportunidadService avisoService;

    private TransactionTemplate tx;
    private String sufijo;
    private Empleador empleador;
    private Etiqueta plomeria;
    private Etiqueta jardineria;
    /** Plomería, sin preferencias guardadas (por defecto recibe alertas). */
    private Trabajador ana;
    /** Plomería, con alertas de nuevas ofertas activas. */
    private Trabajador eva;
    /** "PLOMERIA" sin tilde (otra etiqueta del catálogo): coincide como en el matching. */
    private Trabajador fran;
    private Etiqueta plomeriaSinTilde;
    /** Sólo Jardinería: no coincide. */
    private Trabajador beto;
    /** Plomería, pero desactivó las alertas de nuevas ofertas. */
    private Trabajador ceci;
    /** Plomería, cuenta deshabilitada. */
    private Trabajador dani;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        sufijo = UUID.randomUUID().toString().substring(0, 8);
        tx.executeWithoutResult(s -> {
            empleador = empleadorRepository.save(new Empleador("Empleador", correo("empleador"), "x"));
            plomeria = etiquetaRepository.save(new Etiqueta("Plomería " + sufijo));
            jardineria = etiquetaRepository.save(new Etiqueta("Jardinería " + sufijo));
            plomeriaSinTilde = etiquetaRepository.save(new Etiqueta("PLOMERIA " + sufijo));
            fran = trabajador("fran", plomeriaSinTilde, null, true);
            ana = trabajador("ana", plomeria, null, true);
            eva = trabajador("eva", plomeria, true, true);
            beto = trabajador("beto", jardineria, null, true);
            ceci = trabajador("ceci", plomeria, false, true);
            dani = trabajador("dani", plomeria, null, false);
        });
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
        tx.executeWithoutResult(s -> {
            List<Long> usuarios = List.of(empleador.getId(), ana.getId(), eva.getId(), beto.getId(),
                    ceci.getId(), dani.getId(), fran.getId());
            usuarios.forEach(id -> notificacionRepository.deleteAll(
                    notificacionRepository.findByDestinatarioIdOrderByFechaCreacionDesc(id)));
            oportunidadRepository.deleteAll(oportunidadRepository.findAll().stream()
                    .filter(o -> o.getAutor() != null && empleador.getId().equals(o.getAutor().getId()))
                    .toList());
            trabajadorRepository.deleteAllById(List.of(ana.getId(), eva.getId(), beto.getId(),
                    ceci.getId(), dani.getId(), fran.getId()));
            etiquetaRepository.deleteAllById(List.of(plomeria.getId(), jardineria.getId(),
                    plomeriaSinTilde.getId()));
            empleadorRepository.deleteById(empleador.getId());
        });
    }

    private String correo(String nombre) {
        return nombre + "-" + sufijo + "@test.com";
    }

    private Trabajador trabajador(String nombre, Etiqueta especialidad, Boolean alertasNuevasOfertas,
                                  boolean habilitado) {
        Trabajador t = new Trabajador(nombre, correo(nombre), "x");
        t.setHabilitado(habilitado);
        t.addEspecialidad(especialidad);
        if (alertasNuevasOfertas != null) {
            t.setPreferenciaNotificacion(new PreferenciaNotificacion(t, true, false,
                    alertasNuevasOfertas, true));
        }
        return trabajadorRepository.save(t);
    }

    private RequestPostProcessor comoEmpleador() {
        return authentication(new UsernamePasswordAuthenticationToken(
                empleador, null, empleador.getAuthorities()));
    }

    private String cuerpo(Long etiquetaId, Long otraEtiquetaId) {
        String etiquetas = "{\"id\":" + etiquetaId + "}"
                + (otraEtiquetaId != null ? ",{\"id\":" + otraEtiquetaId + "}" : "");
        return """
            {"titulo":"Arreglo de cañería","contenido":"Pérdida en la cocina",
             "modalidad":"PRESENCIAL","activa":true,
             "autor":{"id":%d},"etiquetas":[%s]}
            """.formatted(empleador.getId(), etiquetas);
    }

    private Long publicar(Long etiquetaId) throws Exception {
        String respuesta = mockMvc.perform(post("/oportunidades")
                        .with(comoEmpleador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(etiquetaId, null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(respuesta);
        return json.get("id").asLong();
    }

    private List<Notificacion> avisos(Trabajador t) {
        return avisos(t.getId());
    }

    private List<Notificacion> avisos(Long usuarioId) {
        return notificacionRepository.findByDestinatarioIdOrderByFechaCreacionDesc(usuarioId).stream()
                .filter(n -> Notificacion.TIPO_NUEVA_OPORTUNIDAD.equals(n.getTipo()))
                .toList();
    }

    @Test
    void publicar_avisaSoloATrabajadoresCompatiblesAlVolverLaPeticion() throws Exception {
        long inicio = System.nanoTime();
        Long ofertaId = publicar(plomeria.getId());
        Duration demora = Duration.ofNanos(System.nanoTime() - inicio);

        // Los avisos ya existen cuando la petición devuelve la respuesta (< 30 s, HU-09).
        assertThat(demora).isLessThan(Duration.ofSeconds(30));
        for (Trabajador compatible : List.of(ana, eva, fran)) {
            List<Notificacion> recibidos = avisos(compatible);
            assertThat(recibidos).hasSize(1);
            Notificacion aviso = recibidos.get(0);
            assertThat(aviso.getReferenciaId()).isEqualTo(ofertaId);
            assertThat(aviso.isLeida()).isFalse();
            assertThat(aviso.getTitulo()).isEqualTo("Nueva oportunidad compatible");
            assertThat(aviso.getMensaje())
                    .isEqualTo("Se publicó \"Arreglo de cañería\", que coincide con tus especialidades.");
        }
        assertThat(avisos(beto)).as("especialidad que no coincide").isEmpty();
        assertThat(avisos(ceci)).as("alertas de nuevas ofertas desactivadas").isEmpty();
        assertThat(avisos(dani)).as("cuenta deshabilitada").isEmpty();
        assertThat(notificacionRepository.findByDestinatarioIdOrderByFechaCreacionDesc(empleador.getId()))
                .as("el autor no recibe aviso").isEmpty();
    }

    @Test
    void editarCerrarYReactivar_noDuplicaElAviso() throws Exception {
        Long ofertaId = publicar(plomeria.getId());

        for (boolean activa : List.of(true, false, true)) {
            String cuerpo = cuerpo(plomeria.getId(), null).replace("\"activa\":true", "\"activa\":" + activa);
            mockMvc.perform(put("/oportunidades/" + ofertaId)
                            .with(comoEmpleador())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isOk());
        }

        assertThat(avisos(ana)).hasSize(1);
        assertThat(avisos(eva)).hasSize(1);
    }

    @Test
    void altaFallida_noAvisaANadieNiPersiste() throws Exception {
        mockMvc.perform(post("/oportunidades")
                        .with(comoEmpleador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(plomeria.getId(), 987654321L)))
                .andExpect(status().isNotFound());

        assertThat(avisos(ana)).isEmpty();
        assertThat(avisos(eva)).isEmpty();
        assertThat(oportunidadRepository.findAll().stream()
                .filter(o -> o.getAutor() != null && empleador.getId().equals(o.getAutor().getId())))
                .isEmpty();
    }

    private OportunidadLaboralDTO dtoActivo(String titulo) {
        OportunidadLaboralDTO dto = new OportunidadLaboralDTO();
        dto.setTitulo(titulo);
        dto.setContenido("Pérdida en la cocina");
        dto.setActiva(true);
        UsuarioResumenDTO autor = new UsuarioResumenDTO();
        autor.setId(empleador.getId());
        dto.setAutor(autor);
        EtiquetaDTO etiqueta = new EtiquetaDTO();
        etiqueta.setId(plomeria.getId());
        dto.setEtiquetas(new java.util.HashSet<>(List.of(etiqueta)));
        return dto;
    }

    @Test
    void altaRevertidaTrasGuardar_noAvisaANadie_yLaMismaAltaConfirmadaSi() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                empleador, null, empleador.getAuthorities()));

        List<Long> revertidas = new ArrayList<>();
        tx.executeWithoutResult(s -> {
            revertidas.add(oportunidadService.guardar(dtoActivo("Arreglo de cañería")).getId());
            s.setRollbackOnly();
        });

        assertThat(revertidas).hasSize(1).doesNotContainNull();
        assertThat(oportunidadRepository.findById(revertidas.get(0))).isEmpty();
        // AFTER_COMMIT: con rollback el listener no llega a pedir los avisos.
        verify(avisoService, never()).avisarTrabajadoresCompatibles(any());
        assertThat(avisos(ana)).isEmpty();
        assertThat(avisos(eva)).isEmpty();

        // Contraparte confirmada: el mismo alta dentro de una transacción que sí
        // hace commit avisa, así que lo que evita el aviso es sólo el rollback.
        Long confirmada = tx.execute(s -> oportunidadService.guardar(dtoActivo("Arreglo de cañería")).getId());

        verify(avisoService).avisarTrabajadoresCompatibles(confirmada);
        assertThat(avisos(ana)).extracting(Notificacion::getReferenciaId).containsExactly(confirmada);
        assertThat(avisos(eva)).extracting(Notificacion::getReferenciaId).containsExactly(confirmada);
    }

    @Test
    void tituloDeLongitudMaxima_creaTodosLosAvisosConElTituloCompleto() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                empleador, null, empleador.getAuthorities()));
        String titulo = "Ñ".repeat(150);

        Long id = tx.execute(s -> oportunidadService.guardar(dtoActivo(titulo)).getId());

        for (Trabajador compatible : List.of(ana, eva, fran)) {
            assertThat(avisos(compatible)).singleElement().satisfies(aviso -> {
                assertThat(aviso.getReferenciaId()).isEqualTo(id);
                assertThat(aviso.getMensaje())
                        .isEqualTo("Se publicó \"" + titulo + "\", que coincide con tus especialidades.");
            });
        }
    }

    @Test
    void trabajadorConVariasEspecialidadesCoincidentes_recibeUnSoloAviso() throws Exception {
        Trabajador[] gina = new Trabajador[1];
        tx.executeWithoutResult(s -> {
            Trabajador t = new Trabajador("gina", correo("gina"), "x");
            t.addEspecialidad(plomeria);
            t.addEspecialidad(jardineria);
            gina[0] = trabajadorRepository.save(t);
        });
        try {
            String r = mockMvc.perform(post("/oportunidades").with(comoEmpleador())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo(plomeria.getId(), jardineria.getId())))
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            Long id = objectMapper.readTree(r).get("id").asLong();

            assertThat(avisos(gina[0])).hasSize(1);
            assertThat(avisos(gina[0]).get(0).getReferenciaId()).isEqualTo(id);
            assertThat(avisos(beto)).hasSize(1);
            assertThat(avisos(ana)).hasSize(1);
        } finally {
            tx.executeWithoutResult(s -> {
                notificacionRepository.deleteAll(
                        notificacionRepository.findByDestinatarioIdOrderByFechaCreacionDesc(gina[0].getId()));
                trabajadorRepository.deleteById(gina[0].getId());
            });
        }
    }

    @Test
    void cerrarYAltasRechazadasPorCupo_noAvisan() throws Exception {
        Long id = publicar(plomeria.getId());
        publicar(plomeria.getId());
        publicar(plomeria.getId());
        assertThat(avisos(ana)).hasSize(3);

        int cuartaAlta = mockMvc.perform(post("/oportunidades").with(comoEmpleador())
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(plomeria.getId(), null)))
                .andReturn().getResponse().getStatus();
        assertThat(cuartaAlta).as("alta sobre el cupo del plan básico").isBetween(400, 499);
        assertThat(avisos(ana)).hasSize(3);

        mockMvc.perform(patch("/oportunidades/" + id + "/cerrar").with(comoEmpleador()))
                .andExpect(status().isOk());
        assertThat(avisos(ana)).as("cerrar no avisa").hasSize(3);
        publicar(plomeria.getId());
        assertThat(avisos(ana)).hasSize(4);

        int reactivarSobreCupo = mockMvc.perform(put("/oportunidades/" + id).with(comoEmpleador())
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(plomeria.getId(), null)))
                .andReturn().getResponse().getStatus();
        assertThat(reactivarSobreCupo).as("reactivar sobre el cupo").isBetween(400, 499);
        assertThat(avisos(ana)).hasSize(4);
    }
}
