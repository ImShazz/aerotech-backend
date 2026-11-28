package cl.aerotech.backend.dto.dashboard;

import cl.aerotech.backend.dto.pedido.PedidoResponse;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resumen del panel principal. Los campos se completan segun el rol:
 * ADMIN/VENDEDOR reciben las metricas globales; CLIENTE recibe sus metricas.
 */
public record ResumenResponse(
        long clientes,
        long componentes,
        long stockCritico,
        long pedidosPendientes,
        BigDecimal ventasMes,
        long proyectosActivos,
        long misPedidos,
        BigDecimal totalComprado,
        List<PedidoResponse> pedidosRecientes
) {
}
