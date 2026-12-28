package com.al_lado.al_lado_project.service.trabajo;

/**
 * RF-12, HU-09 CA-01 (#72/#52): aviso dentro de la app a los trabajadores cuyas
 * especialidades coinciden con una oferta recién publicada.
 *
 * <p>Limitaciones conocidas (pendientes, no implementadas):</p>
 * <ul>
 *   <li>Sólo el alta avisa: una oferta creada inactiva y activada después
 *       (o reactivada) nunca genera avisos.</li>
 *   <li>Sin reintentos: si crear los avisos falla después del commit, el error se
 *       registra y esa oferta queda sin avisos.</li>
 *   <li>El envío es sincrónico, en la misma petición del alta: con muchos
 *       trabajadores compatibles demora la respuesta (un INSERT por aviso).</li>
 * </ul>
 */
public interface AvisoNuevaOportunidadService {

    /**
     * Crea una notificación {@code NUEVA_OPORTUNIDAD} (referencia = id de la oferta)
     * para cada trabajador habilitado con alguna especialidad de la oferta y las
     * alertas de nuevas ofertas activas. No avisa al autor ni si la oferta ya no
     * existe, está cerrada o no tiene etiquetas.
     *
     * @param oportunidadId oferta ya confirmada en la base
     * @return cantidad de avisos creados
     */
    int avisarTrabajadoresCompatibles(Long oportunidadId);
}
