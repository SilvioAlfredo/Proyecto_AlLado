package com.al_lado.al_lado_project.docs;

import java.util.List;

import com.al_lado.al_lado_project.controller.admin.AdminGestionController;
import com.al_lado.al_lado_project.controller.admin.AdminRestController;
import com.al_lado.al_lado_project.controller.perfil.HorarioDisponibilidadController;
import com.al_lado.al_lado_project.controller.perfil.PortafolioItemController;
import com.al_lado.al_lado_project.controller.perfil.PreferenciaNotificacionController;
import com.al_lado.al_lado_project.controller.trabajo.ContratoController;
import com.al_lado.al_lado_project.controller.trabajo.EtiquetaController;
import com.al_lado.al_lado_project.controller.usuario.AdministradorController;
import com.al_lado.al_lado_project.controller.usuario.SuscripcionController;

/**
 * Documentación de perfil del trabajador, planes, etiquetas, contratos y panel de
 * administración (#66, tercera tanda). El criterio está en
 * {@link OpenApiControladoresDocumentados}.
 */
class OpenApiPerfilAdminTest extends OpenApiControladoresDocumentados {

    @Override
    protected List<Class<?>> controladores() {
        return List.of(
                SuscripcionController.class, EtiquetaController.class, ContratoController.class,
                HorarioDisponibilidadController.class, PortafolioItemController.class,
                PreferenciaNotificacionController.class, AdministradorController.class,
                AdminGestionController.class, AdminRestController.class);
    }
}
