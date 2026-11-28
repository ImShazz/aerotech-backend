package cl.aerotech.backend.dto.pedido;

import cl.aerotech.backend.domain.DetallePedido;

import java.math.BigDecimal;

public record DetallePedidoResponse(
        Long componenteId,
        String codigo,
        String nombre,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {

    public static DetallePedidoResponse from(DetallePedido detalle) {
        return new DetallePedidoResponse(
                detalle.getComponente().getId(),
                detalle.getComponente().getCodigo(),
                detalle.getComponente().getNombre(),
                detalle.getCantidad(),
                detalle.getPrecioUnitario(),
                detalle.getSubtotal()
        );
    }
}
