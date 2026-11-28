package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.EstadoComponente;
import cl.aerotech.backend.domain.EstadoPedido;
import cl.aerotech.backend.domain.EstadoProyecto;
import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.dto.dashboard.ResumenResponse;
import cl.aerotech.backend.dto.pedido.PedidoResponse;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.ComponenteRepository;
import cl.aerotech.backend.repository.PedidoRepository;
import cl.aerotech.backend.repository.ProyectoRepository;
import cl.aerotech.backend.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private static final EnumSet<EstadoPedido> ESTADOS_VENTA =
            EnumSet.of(EstadoPedido.APROBADO, EstadoPedido.ENVIADO, EstadoPedido.ENTREGADO);

    private final ClienteRepository clienteRepository;
    private final ComponenteRepository componenteRepository;
    private final PedidoRepository pedidoRepository;
    private final ProyectoRepository proyectoRepository;

    public ResumenResponse resumen(UsuarioPrincipal actor) {
        if (actor.rol() == Rol.CLIENTE) {
            return resumenCliente(actor);
        }
        return resumenInterno();
    }

    private ResumenResponse resumenCliente(UsuarioPrincipal actor) {
        Long clienteId = actor.clienteId();

        if (clienteId == null) {
            return new ResumenResponse(0, 0, 0, 0, null, 0, 0, BigDecimal.ZERO, List.of());
        }

        List<PedidoResponse> recientes = pedidoRepository
                .findTop5ByClienteIdOrderByFechaCreacionDesc(clienteId)
                .stream()
                .map(PedidoResponse::from)
                .toList();

        return new ResumenResponse(
                0,
                0,
                0,
                pedidoRepository.countByEstado(EstadoPedido.PENDIENTE),
                null,
                proyectoRepository.countByClienteId(clienteId),
                pedidoRepository.countByClienteId(clienteId),
                pedidoRepository.sumarComprasCliente(ESTADOS_VENTA, clienteId),
                recientes
        );
    }

    private ResumenResponse resumenInterno() {
        var inicioMes = LocalDate.now().withDayOfMonth(1)
                .atStartOfDay().toInstant(ZoneOffset.UTC);

        List<PedidoResponse> recientes = pedidoRepository
                .findTop5ByOrderByFechaCreacionDesc()
                .stream()
                .map(PedidoResponse::from)
                .toList();

        return new ResumenResponse(
                clienteRepository.count(),
                componenteRepository.count(),
                componenteRepository.contarStockCritico(EstadoComponente.DESCONTINUADO),
                pedidoRepository.countByEstado(EstadoPedido.PENDIENTE),
                pedidoRepository.sumarVentasDesde(ESTADOS_VENTA, inicioMes),
                proyectoRepository.countByEstado(EstadoProyecto.EN_EJECUCION),
                0,
                null,
                recientes
        );
    }
}
