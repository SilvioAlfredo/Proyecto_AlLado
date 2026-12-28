package com.al_lado.al_lado_project.event;

import com.al_lado.al_lado_project.service.trabajo.AvisoNuevaOportunidadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Avisa a los trabajadores compatibles cuando se confirma el alta de una oferta
 * (RF-12, HU-09 CA-01, #72/#52).
 *
 * <p>{@code AFTER_COMMIT}: si el alta se revierte, el evento se descarta y nadie
 * recibe aviso. Corre en el mismo hilo, antes de que la petición responda, así
 * que los avisos ya existen cuando el empleador recibe el 201 (muy por debajo de
 * los 30 s de HU-09). Un fallo al avisar se registra y no cambia la respuesta: la
 * oferta ya quedó publicada.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificacionNuevaOportunidadListener {

    private final AvisoNuevaOportunidadService avisoService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alPublicarOportunidad(OportunidadPublicadaEvent evento) {
        try {
            int avisos = avisoService.avisarTrabajadoresCompatibles(evento.oportunidadId());
            log.debug("Oferta {}: {} avisos de nueva oportunidad", evento.oportunidadId(), avisos);
        } catch (RuntimeException e) {
            log.error("No se pudieron crear los avisos de la oferta {}", evento.oportunidadId(), e);
        }
    }
}
