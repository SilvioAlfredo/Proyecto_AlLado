package com.al_lado.al_lado_project.controller.comunidad;

import com.al_lado.al_lado_project.dto.admin.PaginaDTO;
import com.al_lado.al_lado_project.dto.comunidad.DonacionDTO;
import com.al_lado.al_lado_project.service.comunidad.DonacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Donaciones", description = "Aportes declarados por los usuarios (donaciones o pago de la suscripción "
        + "PRO por transferencia). No mueven dinero ni consultan bancos: el aporte nace PENDIENTE y un ADMIN lo "
        + "verifica contra el registro bancario. Todo el recurso exige sesión; cada usuario ve y registra solo sus "
        + "aportes, salvo ADMIN. Los listados responden un `PaginaDTO` con `content`, `page` (desde 0), "
        + "`totalPages` y `totalElements`.")
@RestController
@RequestMapping("/donaciones")
@RequiredArgsConstructor
public class DonacionController {

    private static final String PAGINA = "Número de página, desde 0";
    private static final String TAMANIO = "Tamaño de página, desde 1 (sin tope)";
    private static final String ERROR_PAGINACION = "Paginación inválida (página negativa o tamaño menor a 1)";

    private final DonacionService service;

    @Operation(summary = "Listar todos los aportes", description = "Exige rol ADMIN. Página de aportes de todos los "
            + "usuarios, del más reciente al más antiguo, sin filtrar por estado.")
    @ApiResponse(responseCode = "200", description = "Página de aportes con sus totales")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<PaginaDTO<DonacionDTO>> obtenerTodas(
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(PaginaDTO.from(service.obtenerTodas(PageRequest.of(page, size))));
    }

    @Operation(summary = "Obtener un aporte por ID", description = "Requiere sesión y ser el titular del aporte o "
            + "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Aporte encontrado")
    @ApiResponse(responseCode = "403", description = "No es el titular del aporte ni ADMIN")
    @ApiResponse(responseCode = "404", description = "Aporte no encontrado")
    @GetMapping("/{id}")
    public ResponseEntity<DonacionDTO> obtenerPorId(
            @Parameter(description = "ID del aporte") @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @Operation(summary = "Listar los aportes de un usuario", description = "Requiere sesión y ser el usuario "
            + "indicado o ADMIN. Página de aportes sin orden garantizado; un usuario sin aportes (o inexistente) "
            + "devuelve una página vacía.")
    @ApiResponse(responseCode = "200", description = "Página de aportes del usuario con sus totales")
    @ApiResponse(responseCode = "400", description = ERROR_PAGINACION)
    @ApiResponse(responseCode = "403", description = "No es el usuario indicado ni ADMIN")
    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<PaginaDTO<DonacionDTO>> obtenerPorUsuario(
            @Parameter(description = "ID del usuario titular de los aportes") @PathVariable Long usuarioId,
            @Parameter(description = PAGINA) @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = TAMANIO) @RequestParam(required = false, defaultValue = "10") int size) {
        return ResponseEntity.ok(PaginaDTO.from(service.obtenerPorUsuario(usuarioId, PageRequest.of(page, size))));
    }

    @Operation(summary = "Declarar un aporte", description = "Requiere sesión y que `usuario.id` sea el propio "
            + "usuario o que actúe un ADMIN. El aporte queda PENDIENTE de verificación (ignora el `estado` recibido) "
            + "y la fecha la asigna el servidor. Para verificarlo después, una transferencia o suscripción debe "
            + "declarar `asuntoTransferencia`.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "`usuario.id` y "
                    + "`monto` (mayor a cero) obligatorios; `moneda` opcional (por defecto `ARS`); `mecanismoPago` "
                    + "(texto libre, p. ej. `TRANSFERENCIA`; `SUSCRIPCION` otorga PRO al verificarse), `banco`, "
                    + "`tipoTransferencia` y `asuntoTransferencia` opcionales. `estado`, si llega, debe ser "
                    + "`PENDIENTE`, `VERIFICADO` o `RECHAZADO`, pero se ignora; `id` y `fechaDonacion` también."))
    @ApiResponse(responseCode = "201", description = "Aporte registrado en estado PENDIENTE")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: sin usuario, monto no positivo o `estado` "
            + "fuera de los valores permitidos")
    @ApiResponse(responseCode = "403", description = "`usuario.id` de otro usuario sin ser ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @PostMapping
    public ResponseEntity<DonacionDTO> crear(@Valid @RequestBody DonacionDTO donacionDTO) {
        return new ResponseEntity<>(service.crear(donacionDTO), HttpStatus.CREATED);
    }

    /**
     * Admin verifica y asigna la suscripción/donación si el asunto y monto son correctos
     */
    @Operation(summary = "Verificar un aporte contra el banco", description = "Exige rol ADMIN. Compara el asunto "
            + "(exacto) y el monto (sin importar los decimales escritos: 100.0 equivale a 100.00) con los "
            + "declarados; si coinciden, el aporte PENDIENTE pasa a VERIFICADO. Si su `mecanismoPago` es "
            + "`SUSCRIPCION`, además crea o reactiva el plan PRO del titular por un año desde hoy (no suma el año al "
            + "vencimiento anterior). Si algo no coincide, el aporte no cambia. No hay operación para marcarlo "
            + "RECHAZADO.")
    @ApiResponse(responseCode = "200", description = "Aporte verificado (y plan PRO otorgado si era una suscripción)")
    @ApiResponse(responseCode = "400", description = "Falta `asunto` o `monto`, el aporte ya fue procesado, el asunto "
            + "o el monto no coinciden, o una suscripción sin usuario")
    @ApiResponse(responseCode = "403", description = "Rol distinto de ADMIN")
    @ApiResponse(responseCode = "404", description = "Aporte o usuario titular no encontrados")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/verificar")
    public ResponseEntity<DonacionDTO> verificarTransferencia(
            @Parameter(description = "ID del aporte") @PathVariable Long id,
            @Parameter(description = "Asunto que figura en el registro bancario; debe coincidir exactamente con "
                    + "`asuntoTransferencia`") @RequestParam String asunto,
            @Parameter(description = "Monto que figura en el registro bancario") @RequestParam BigDecimal monto) {
        DonacionDTO resultado = service.verificarTransferencia(id, asunto, monto);
        return ResponseEntity.ok(resultado);
    }
}
