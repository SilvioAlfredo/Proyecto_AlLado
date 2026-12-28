package com.al_lado.al_lado_project.event;

/**
 * Se publica cuando un empleador da de alta una oferta nueva (RF-12, HU-09, #72/#52).
 *
 * <p>Sólo lleva el identificador: quien escucha relee la oferta ya confirmada en la
 * base, después del commit, para no depender de entidades de la transacción que la
 * creó.</p>
 *
 * @param oportunidadId identificador de la oferta recién creada
 */
public record OportunidadPublicadaEvent(Long oportunidadId) {
}
