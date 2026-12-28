package com.al_lado.al_lado_project.docs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Cierre de #66: todo {@code @RestController} de la aplicación pertenece a alguno de
 * los conjuntos que exigen documentación (las subclases concretas de
 * {@link OpenApiControladoresDocumentados}, descubiertas en este paquete). Un
 * controlador nuevo sin agregar a un conjunto hace fallar este test; agregarlo a
 * un conjunto lo somete al criterio de documentación.
 *
 * <p>Los controladores se toman de los handlers registrados
 * ({@link RequestMappingHandlerMapping}); se excluyen los de springdoc
 * ({@code org.springdoc}), que publican el spec y Swagger UI.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiTodosLosControladoresTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    /** Subclases concretas de {@link OpenApiControladoresDocumentados} en este paquete. */
    private static List<OpenApiControladoresDocumentados> conjuntosDocumentados() throws Exception {
        var escaner = new ClassPathScanningCandidateComponentProvider(false);
        escaner.addIncludeFilter(new AssignableTypeFilter(OpenApiControladoresDocumentados.class));
        List<OpenApiControladoresDocumentados> conjuntos = new ArrayList<>();
        for (BeanDefinition definicion : escaner.findCandidateComponents(
                OpenApiControladoresDocumentados.class.getPackageName())) {
            var constructor = Class.forName(definicion.getBeanClassName()).getDeclaredConstructor();
            constructor.setAccessible(true);
            conjuntos.add((OpenApiControladoresDocumentados) constructor.newInstance());
        }
        return conjuntos;
    }

    @Test
    void todoRestControllerDeLaAplicacionEstaEnUnConjuntoDocumentado() throws Exception {
        Set<String> restControllers = new TreeSet<>();
        handlerMapping.getHandlerMethods().values().forEach(h -> {
            Class<?> tipo = h.getBeanType();
            if (AnnotatedElementUtils.hasAnnotation(tipo, RestController.class)
                    && !tipo.getName().startsWith("org.springdoc.")) {
                restControllers.add(tipo.getName());
            }
        });
        assertFalse(restControllers.isEmpty(), "se encontraron @RestController de la aplicación");

        Set<String> documentados = new TreeSet<>();
        List<String> repetidos = new ArrayList<>();
        List<OpenApiControladoresDocumentados> conjuntos = conjuntosDocumentados();
        assertTrue(conjuntos.size() >= 2, "se descubrieron los conjuntos documentados: " + conjuntos);
        for (OpenApiControladoresDocumentados conjunto : conjuntos) {
            for (Class<?> controlador : conjunto.controladores()) {
                if (!documentados.add(controlador.getName())) {
                    repetidos.add(controlador.getSimpleName() + " (otra vez en "
                            + conjunto.getClass().getSimpleName() + ")");
                }
            }
        }

        Set<String> sinDocumentar = new TreeSet<>(restControllers);
        sinDocumentar.removeAll(documentados);
        assertEquals(Set.of(), sinDocumentar,
                "@RestController fuera de los conjuntos documentados: agregalo a una subclase de "
                        + "OpenApiControladoresDocumentados (y documentalo)");
        assertEquals(List.of(), repetidos, "controladores en más de un conjunto");
    }
}
