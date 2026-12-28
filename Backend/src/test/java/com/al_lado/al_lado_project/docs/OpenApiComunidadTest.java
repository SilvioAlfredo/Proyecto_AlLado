package com.al_lado.al_lado_project.docs;

import java.util.List;

import com.al_lado.al_lado_project.controller.comunidad.ComunicadoController;
import com.al_lado.al_lado_project.controller.comunidad.DonacionController;
import com.al_lado.al_lado_project.controller.comunidad.FavoritoController;
import com.al_lado.al_lado_project.controller.comunidad.NotificacionController;
import com.al_lado.al_lado_project.controller.comunidad.PerfilEmpresarialController;
import com.al_lado.al_lado_project.controller.comunidad.PublicacionForoController;
import com.al_lado.al_lado_project.controller.comunidad.PublicidadController;
import com.al_lado.al_lado_project.controller.comunidad.ReporteController;
import com.al_lado.al_lado_project.controller.comunidad.ValoracionController;

/**
 * Documentación de los controladores de comunidad: comunicados, aportes, favoritos,
 * notificaciones, perfiles empresariales, foro, publicidades, reportes y valoraciones
 * (#66, cuarta tanda). El criterio está en {@link OpenApiControladoresDocumentados}.
 */
class OpenApiComunidadTest extends OpenApiControladoresDocumentados {

    @Override
    protected List<Class<?>> controladores() {
        return List.of(
                ComunicadoController.class, DonacionController.class, FavoritoController.class,
                NotificacionController.class, PerfilEmpresarialController.class,
                PublicacionForoController.class, PublicidadController.class, ReporteController.class,
                ValoracionController.class);
    }
}
