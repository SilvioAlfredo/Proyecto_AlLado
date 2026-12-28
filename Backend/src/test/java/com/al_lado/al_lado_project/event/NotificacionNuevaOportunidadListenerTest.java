package com.al_lado.al_lado_project.event;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * #72/#52: el listener delega el aviso con el id de la oferta y, si avisar falla,
 * no propaga el error (la oferta ya está confirmada y el alta debe responder 201).
 */
class NotificacionNuevaOportunidadListenerTest {

    @Test
    void delegaElAvisoConElIdDeLaOferta() {
        List<Long> pedidos = new ArrayList<>();
        NotificacionNuevaOportunidadListener listener = new NotificacionNuevaOportunidadListener(id -> {
            pedidos.add(id);
            return 2;
        });

        listener.alPublicarOportunidad(new OportunidadPublicadaEvent(42L));

        assertEquals(List.of(42L), pedidos);
    }

    @Test
    void unFalloAlAvisarNoSePropaga() {
        NotificacionNuevaOportunidadListener listener = new NotificacionNuevaOportunidadListener(id -> {
            throw new IllegalStateException("base caída");
        });

        assertDoesNotThrow(() -> listener.alPublicarOportunidad(new OportunidadPublicadaEvent(42L)));
    }
}
