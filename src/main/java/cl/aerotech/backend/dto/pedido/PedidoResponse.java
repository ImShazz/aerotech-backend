package cl.aerotech.backend.dto.pedido;

import cl.aerotech.backend.domain.Pedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PedidoResponse(
        Long id,
        String numeroOrden,
        Long clienteId,
        String clienteNombre,
        String creadoPor,
        String estado,
        String observaciones,
        BigDecimal subtotal,
        BigDecimal impuesto,
        BigDecimal total,
        Instant fechaCreacion,
        Instant fechaActualizacion,
        int cantidadItems,
        List<DetallePedidoResponse> detalles
) {

    public static PedidoResponse from(Pedido pedido) {
        List<DetallePedidoResponse> detalles = pedido.getDetalles().stream()
                .map(DetallePedidoResponse::from)
                .toList();

        return new PedidoResponse(
                pedido.getId(),
                pedido.getNumeroOrden(),
                pedido.getCliente().getId(),
                pedido.getCliente().getEmpresa(),
                pedido.getCreadoPor().getNombre(),
                pedido.getEstado().name(),
                pedido.getObservaciones(),
                pedido.getSubtotal(),
                pedido.getImpuesto(),
                pedido.getTotal(),
                pedido.getFechaCreacion(),
                pedido.getFechaActualizacion(),
                detalles.stream().mapToInt(DetallePedidoResponse::cantidad).sum(),
                detalles
        );
    }
}
