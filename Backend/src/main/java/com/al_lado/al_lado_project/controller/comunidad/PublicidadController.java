package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.comunidad.PublicidadDTO;
import com.al_lado.al_lado_project.service.comunidad.PublicidadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Publicidades", description = "Anuncios de empleadores con fechas de publicación. Lectura pública "
        + "(regla de `SecurityConfig` sobre `GET /publicidades/**`); publicar, editar y borrar exigen rol EMPLEADOR "
        + "o ADMIN y ser el anunciante o ADMIN, y publicar o editar requiere que el anunciante tenga plan PRO "
        + "vigente. Sin sesión, o para quien no es el anunciante ni ADMIN, el anunciante se devuelve sin email "
        + "(AL-SEC-006).")
@RestController
@RequestMapping("/publicidades")
@RequiredArgsConstructor
public class PublicidadController {

    private static final String ID = "ID de la publicidad";
    private static final String CUERPO = "`titulo` (hasta 120 caracteres), `fechaInicio`, `fechaFin` (igual o "
            + "posterior al inicio) y `anunciante.id` (un empleador) obligatorios; `contenido`, `urlImagen` y "
            + "`urlDestino` opcionales.";
    private static final String ERROR_DATOS = "Datos inválidos: sin título, fechas o anunciante, fin anterior al "
            + "inicio, o el anunciante sin plan PRO vigente";

    private final PublicidadService service;

    @Operation(summary = "Listar todas las publicidades", description = "Público. Todas, activas o no y dentro o "
            + "fuera de sus fechas, sin paginación ni orden garantizado. Para mostrar anuncios usar "
            + "`GET /publicidades/vigentes`.")
    @ApiResponse(responseCode = "200", description = "Todas las publicidades")
    @GetMapping
    public ResponseEntity<List<PublicidadDTO>> obtenerTodas() {
        return ResponseEntity.ok(service.obtenerTodas());
    }

    @Operation(summary = "Obtener una publicidad por ID", description = "Público.")
    @ApiResponse(responseCode = "200", description = "Publicidad encontrada")
    @ApiResponse(responseCode = "404", description = "Publicidad no encontrada")
    @GetMapping("/{id}")
    public ResponseEntity<PublicidadDTO> obtenerPorId(
            @Parameter(description = ID) @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Listar las publicidades de un anunciante", description = "Público. Todas las del "
            + "empleador indicado, sin filtrar por vigencia ni paginar; vacía si no tiene.")
    @ApiResponse(responseCode = "200", description = "Publicidades del anunciante")
    @GetMapping("/anunciante/{anuncianteId}")
    public ResponseEntity<List<PublicidadDTO>> obtenerPorAnunciante(
            @Parameter(description = "ID del empleador anunciante") @PathVariable Long anuncianteId) {
        return ResponseEntity.ok(service.obtenerPorAnunciante(anuncianteId));
    }

    @Operation(summary = "Listar publicidades vigentes", description = "Público. Anuncios activos cuya fecha de "
            + "inicio y de fin abarcan hoy (ambos días inclusive), sin paginación.")
    @ApiResponse(responseCode = "200", description = "Publicidades vigentes hoy (vacía si no hay)")
    @GetMapping("/vigentes")
    public ResponseEntity<List<PublicidadDTO>> obtenerVigentes() {
        return ResponseEntity.ok(service.obtenerVigentes());
    }

    @Operation(summary = "Publicar un anuncio", description = "Exige rol EMPLEADOR o ADMIN, que `anunciante.id` sea "
            + "el propio empleador o que actúe un ADMIN, y que el anunciante tenga plan PRO vigente. El anuncio "
            + "nuevo queda activo aunque llegue `activa: false`. Si el cuerpo trae `id`, en lugar de crear edita esa "
            + "publicidad con las reglas de `PUT /publicidades/{id}` (y responde 201).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = CUERPO
                    + " `activa` se ignora en el alta."))
    @ApiResponse(responseCode = "201", description = "Publicidad creada y activa")
    @ApiResponse(responseCode = "400", description = ERROR_DATOS)
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o `anunciante.id` de otro usuario sin ser ADMIN")
    @ApiResponse(responseCode = "404", description = "Anunciante no encontrado entre los empleadores")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PostMapping
    public ResponseEntity<PublicidadDTO> guardar(@Valid @RequestBody PublicidadDTO publicidadDTO) {
        return new ResponseEntity<>(service.guardar(publicidadDTO), HttpStatus.CREATED);
    }

    @Operation(summary = "Editar un anuncio", description = "Exige rol EMPLEADOR o ADMIN, ser el anunciante de la "
            + "publicidad o ADMIN, y que el anunciante tenga plan PRO vigente. Reemplaza todos los campos con los "
            + "del cuerpo, incluido `activa` (si se omite, el anuncio queda inactivo). Solo ADMIN puede cambiar el "
            + "anunciante.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = CUERPO
                    + " `activa` indica si el anuncio se muestra; el `id` del cuerpo se reemplaza por el de la ruta."))
    @ApiResponse(responseCode = "200", description = "Publicidad actualizada")
    @ApiResponse(responseCode = "400", description = ERROR_DATOS)
    @ApiResponse(responseCode = "403", description = "Rol insuficiente, no es el anunciante ni ADMIN, o un no ADMIN "
            + "indica otro `anunciante.id`")
    @ApiResponse(responseCode = "404", description = "Publicidad o anunciante no encontrados")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<PublicidadDTO> actualizar(
            @Parameter(description = ID) @PathVariable Long id,
            @Valid @RequestBody PublicidadDTO publicidadDTO) {
        publicidadDTO.setId(id);
        return ResponseEntity.ok(service.guardar(publicidadDTO));
    }

    @Operation(summary = "Eliminar un anuncio", description = "Exige rol EMPLEADOR o ADMIN y ser el anunciante de "
            + "la publicidad o ADMIN. No exige plan PRO.")
    @ApiResponse(responseCode = "204", description = "Publicidad eliminada")
    @ApiResponse(responseCode = "403", description = "Rol insuficiente o no es el anunciante ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Publicidad no encontrada")
    @PreAuthorize("hasAnyRole('EMPLEADOR', 'ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = ID) @PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
