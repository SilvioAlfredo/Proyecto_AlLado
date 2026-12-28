package com.al_lado.al_lado_project.docs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Forma del spec que no depende de un controlador puntual (#66): operationIds
 * estables, cuerpos de error y polimorfismo de {@code UsuarioDTO}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiFormaDelSpecTest {

    private static final String ERROR_REF = "#/components/schemas/ErrorResponse";

    @Autowired
    private MockMvc mockMvc;

    private JsonNode spec;

    @BeforeEach
    void cargarSpec() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        spec = new ObjectMapper().readTree(json);
    }

    private List<Map.Entry<String, JsonNode>> operaciones() {
        List<Map.Entry<String, JsonNode>> ops = new ArrayList<>();
        spec.get("paths").fields().forEachRemaining(ruta -> ruta.getValue().fields().forEachRemaining(op ->
                ops.add(Map.entry(op.getKey().toUpperCase() + " " + ruta.getKey(), op.getValue()))));
        return ops;
    }

    /** R3-001: el id no puede depender del orden en que springdoc descubre los métodos. */
    @Test
    void operationIdsSonUnicosYSinSufijoNumerico() {
        Set<String> vistos = new HashSet<>();
        List<String> problemas = new ArrayList<>();
        for (var op : operaciones()) {
            String id = op.getValue().path("operationId").asText();
            if (!id.matches("[a-z][A-Za-z]*")) problemas.add(op.getKey() + " -> " + id);
            if (!vistos.add(id)) problemas.add(op.getKey() + " -> duplicado " + id);
        }
        assertEquals(List.of(), problemas);
        assertEquals("administradorObtenerTodos",
                spec.at("/paths/~1administradores/get/operationId").asText());
        assertEquals("oportunidadLaboralObtenerOportunidad",
                spec.at("/paths/~1oportunidades~1{id}/get/operationId").asText());
    }

    /** R2-001/R3-002: todo 4xx/5xx describe un ErrorResponse (o no tiene cuerpo). */
    @Test
    void respuestasDeErrorUsanErrorResponse() {
        JsonNode compartidas = spec.at("/components/responses");
        List<String> problemas = new ArrayList<>();
        for (var op : operaciones()) {
            op.getValue().path("responses").fields().forEachRemaining(r -> {
                if (r.getKey().charAt(0) < '4') return;
                JsonNode respuesta = r.getValue();
                if (respuesta.has("$ref")) {
                    String nombre = respuesta.get("$ref").asText().replace("#/components/responses/", "");
                    respuesta = compartidas.path(nombre);
                }
                respuesta.path("content").forEach(media -> {
                    if (!ERROR_REF.equals(media.at("/schema/$ref").asText())) {
                        problemas.add(op.getKey() + " " + r.getKey() + " -> " + media.get("schema"));
                    }
                });
            });
        }
        assertEquals(List.of(), problemas);
        assertEquals("Oportunidad no encontrada",
                spec.at("/paths/~1oportunidades~1{id}/get/responses/404/description").asText());
    }

    /** El orden de los tags de springdoc no es estable entre máquinas: se exportan por nombre. */
    @Test
    void tagsOrdenadosPorNombre() {
        List<String> nombres = new ArrayList<>();
        spec.path("tags").forEach(t -> nombres.add(t.path("name").asText()));
        assertFalse(nombres.isEmpty(), "el spec declara tags");
        assertEquals(nombres.stream().sorted().toList(), nombres);
    }

    /** Verificador A: el discriminador de PUT /usuarios/{id} declara su mapping. */
    @Test
    void putUsuarioExigeTypeConMapping() {
        JsonNode cuerpo = spec.at("/paths/~1usuarios~1{id}/put/requestBody/content/application~1json/schema");
        assertEquals("type", cuerpo.at("/discriminator/propertyName").asText());
        assertEquals("#/components/schemas/TrabajadorDTO", cuerpo.at("/discriminator/mapping/trabajador").asText());
        assertEquals("#/components/schemas/EmpleadorDTO", cuerpo.at("/discriminator/mapping/empleador").asText());
        assertTrue(contiene(cuerpo.path("required"), "type"), "PUT /usuarios/{id} exige type");
        assertEquals("[\"empleador\",\"trabajador\"]", cuerpo.at("/properties/type/enum").toString());

        JsonNode lista = spec.at("/paths/~1usuarios/get/responses/200/content");
        lista.forEach(media -> assertEquals("type", media.at("/schema/items/discriminator/propertyName").asText()));
    }

    /** Verificador B: /trabajadores y /empleadores ni exigen ni emiten type. */
    @Test
    void subtiposNoHeredanType() {
        JsonNode schemas = spec.at("/components/schemas");
        for (String nombre : List.of("UsuarioDTO", "TrabajadorDTO", "EmpleadorDTO")) {
            JsonNode schema = schemas.get(nombre);
            assertFalse(contiene(schema.path("required"), "type"), nombre + " no exige type");
            assertFalse(schema.path("properties").has("type"), nombre + " no declara type");
            assertFalse(schema.has("discriminator"), nombre + " no tiene discriminador");
        }
    }

    private static boolean contiene(JsonNode array, String valor) {
        for (JsonNode n : array) {
            if (valor.equals(n.asText())) return true;
        }
        return false;
    }
}
