package cl.aerotech.backend.controller;

import cl.aerotech.backend.domain.EstadoPedido;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.pedido.CambioEstadoPedidoRequest;
import cl.aerotech.backend.dto.pedido.PedidoRequest;
import cl.aerotech.backend.dto.pedido.PedidoResponse;
import cl.aerotech.backend.security.UsuarioPrincipal;
import cl.aerotech.backend.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
@Tag(name = "Pedidos", description = "Ordenes de compra B2B y flujo de aprobacion")
@SecurityRequirement(name = "bearerAuth")
public class PedidoController {

    private final PedidoService pedidoService;

    @GetMapping
    @Operation(summary = "Listar pedidos",
            description = "ADMIN y VENDEDOR ven todos. CLIENTE solo los de su empresa.")
    public PageResponse<PedidoResponse> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UsuarioPrincipal actor) {
        return pedidoService.listar(q, estado, clienteId, page, size, actor);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un pedido por id")
    public PedidoResponse obtener(@PathVariable Long id,
                                  @AuthenticationPrincipal UsuarioPrincipal actor) {
        return pedidoService.obtener(id, actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una orden de compra",
            description = "CLIENTE compra para su empresa. ADMIN y VENDEDOR deben indicar clienteId. " +
                    "El servidor valida stock, congela precios y calcula IVA 19%.")
    public PedidoResponse crear(@Valid @RequestBody PedidoRequest request,
                                @AuthenticationPrincipal UsuarioPrincipal actor) {
        return pedidoService.crear(request, actor);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado del pedido",
            description = "ADMIN/VENDEDOR: aprobar, rechazar, enviar, entregar o cancelar. " +
                    "CLIENTE: solo cancelar sus pedidos PENDIENTES. " +
                    "Al aprobar se descuenta stock; al cancelar despues de aprobar se repone.")
    public PedidoResponse cambiarEstado(@PathVariable Long id,
                                        @Valid @RequestBody CambioEstadoPedidoRequest request,
                                        @AuthenticationPrincipal UsuarioPrincipal actor) {
        return pedidoService.cambiarEstado(id, request, actor);
    }
}
