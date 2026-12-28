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
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Criterio común de "controlador documentado" (#66), aplicado a los controladores
 * que declara cada subclase.
 *
 * <p>Las operaciones se toman de los handlers reales de esos controladores
 * ({@link RequestMappingHandlerMapping}: clase → rutas y métodos HTTP), no del
 * prefijo del operationId. Para cada una exige en el spec:</p>
 * <ul>
 *   <li>{@code summary} y {@code description} no vacíos;</li>
 *   <li>un tag propio (no el {@code <x>-controller} de springdoc), declarado con descripción;</li>
 *   <li>descripción en cada parámetro y en el cuerpo de la petición, si lo hay;</li>
 *   <li>cada respuesta 2xx y cada error propio (4xx/5xx que no es una referencia a
 *       {@code components.responses}) con descripción distinta de la frase HTTP por
 *       defecto de springdoc ({@code OK}, {@code Created}, {@code Not Found}...).</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class OpenApiControladoresDocumentados {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    /** Controladores cuya documentación se exige. */
    protected abstract List<Class<?>> controladores();

    /** Operaciones ("GET /ruta") de los controladores, con la ruta como la escribe springdoc. */
    private Set<String> operacionesDeLosControladores() {
        List<Class<?>> controladores = controladores();
        Set<String> ops = new TreeSet<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : handlerMapping.getHandlerMethods().entrySet()) {
            if (!controladores.contains(e.getValue().getBeanType())) continue;
            Set<RequestMethod> metodos = e.getKey().getMethodsCondition().getMethods();
            assertFalse(metodos.isEmpty(), e.getValue() + " declara su método HTTP");
            for (String patron : e.getKey().getPatternValues()) {
                // springdoc quita la regex de las variables: {id:[0-9]+} -> {id}
                String ruta = patron.replaceAll("\\{(\\w+):[^}]*}", "{$1}");
                metodos.forEach(m -> ops.add(m.name() + " " + ruta));
            }
        }
        return ops;
    }

    private static boolean vacio(JsonNode nodo, String campo) {
        return nodo.path(campo).asText().isBlank();
    }

    private static boolean esFrasePorDefecto(String codigo, String descripcion) {
        HttpStatus status = HttpStatus.resolve(Integer.parseInt(codigo));
        return status != null && status.getReasonPhrase().equalsIgnoreCase(descripcion.trim());
    }

    @Test
    void operacionesDeLosControladoresEstanDocumentadas() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode spec = new ObjectMapper().readTree(json);

        Set<String> tagsDeclarados = new HashSet<>();
        spec.path("tags").forEach(t -> {
            if (!vacio(t, "description")) tagsDeclarados.add(t.path("name").asText());
        });

        Set<String> operaciones = operacionesDeLosControladores();
        Set<Class<?>> conHandlers = new HashSet<>();
        handlerMapping.getHandlerMethods().values().forEach(h -> conHandlers.add(h.getBeanType()));
        controladores().forEach(c -> assertTrue(conHandlers.contains(c), c.getSimpleName() + " tiene handlers"));
        assertFalse(operaciones.isEmpty(), "se encontraron handlers de los controladores");

        List<String> problemas = new ArrayList<>();
        for (String clave : operaciones) {
            String[] partes = clave.split(" ", 2);
            JsonNode op = spec.path("paths").path(partes[1]).path(partes[0].toLowerCase());
            if (op.isMissingNode()) {
                problemas.add(clave + " no está en el spec");
                continue;
            }
            if (vacio(op, "summary")) problemas.add(clave + " sin summary");
            if (vacio(op, "description")) problemas.add(clave + " sin description");

            JsonNode tags = op.path("tags");
            if (tags.isEmpty()) problemas.add(clave + " sin tag");
            tags.forEach(t -> {
                if (t.asText().endsWith("-controller")) problemas.add(clave + " con tag por defecto " + t.asText());
                else if (!tagsDeclarados.contains(t.asText())) problemas.add(clave + " tag sin descripción " + t.asText());
            });

            op.path("parameters").forEach(p -> {
                if (vacio(p, "description")) problemas.add(clave + " parámetro sin descripción: " + p.path("name").asText());
            });
            if (op.has("requestBody") && vacio(op.path("requestBody"), "description")) {
                problemas.add(clave + " cuerpo sin descripción");
            }

            op.path("responses").fields().forEachRemaining(r -> {
                String codigo = r.getKey();
                JsonNode respuesta = r.getValue();
                boolean exito = codigo.startsWith("2");
                boolean errorPropio = codigo.matches("[45]\\d\\d") && !respuesta.has("$ref");
                if (!exito && !errorPropio) return;
                String descripcion = respuesta.path("description").asText();
                if (descripcion.isBlank() || esFrasePorDefecto(codigo, descripcion)) {
                    problemas.add(clave + " " + codigo + " con descripción por defecto: '" + descripcion + "'");
                }
            });
        }
        assertEquals(List.of(), problemas);
    }
}
