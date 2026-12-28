package com.al_lado.al_lado_project.docs;

import java.util.List;

import com.al_lado.al_lado_project.controller.auth.AuthController;
import com.al_lado.al_lado_project.controller.trabajo.OportunidadLaboralController;
import com.al_lado.al_lado_project.controller.trabajo.PostulacionController;
import com.al_lado.al_lado_project.controller.usuario.EmpleadorController;
import com.al_lado.al_lado_project.controller.usuario.TrabajadorController;
import com.al_lado.al_lado_project.controller.usuario.UsuarioController;

/**
 * Documentación de los controladores del flujo principal (#66, segunda tanda).
 * El criterio está en {@link OpenApiControladoresDocumentados}.
 */
class OpenApiFlujoPrincipalTest extends OpenApiControladoresDocumentados {

    @Override
    protected List<Class<?>> controladores() {
        return List.of(
                AuthController.class, OportunidadLaboralController.class, PostulacionController.class,
                UsuarioController.class, TrabajadorController.class, EmpleadorController.class);
    }
}
