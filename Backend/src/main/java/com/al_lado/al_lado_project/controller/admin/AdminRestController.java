package com.al_lado.al_lado_project.controller.admin;

import com.al_lado.al_lado_project.dto.admin.DashboardMetricsDTO;
import com.al_lado.al_lado_project.service.usuario.AdministradorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Panel de administración: métricas", description = "Indicadores del dashboard administrativo. "
        + "Exige rol ADMIN.")
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRestController {

    private final AdministradorService administradorService;

    @Operation(summary = "Métricas del dashboard", description = "Exige rol ADMIN. Conteos y montos calculados al "
            + "momento. Los montos son estimaciones, no pagos confirmados, y llegan como texto con formato de moneda "
            + "argentina sin decimales: `totalIngresos` suma los aportes más 15.000 por cada plan PRO vigente; "
            + "`metricContratos` cuenta postulaciones; `dineroComunidad` suma la remuneración pretendida de las "
            + "postulaciones COMPLETADA. `tendencias` son las 5 etiquetas con más ofertas: una oferta cuenta en "
            + "cada etiqueta, así que los porcentajes pueden sumar más de 100.")
    @ApiResponse(responseCode = "200", description = "Métricas del sistema")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @GetMapping("/dashboard/metrics")
    public ResponseEntity<DashboardMetricsDTO> getDashboardMetrics() {
        DashboardMetricsDTO dto = administradorService.obtenerMetricasDashboard();
        return ResponseEntity.ok(dto);
    }
}
