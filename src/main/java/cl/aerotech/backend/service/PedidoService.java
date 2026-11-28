package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.Cliente;
import cl.aerotech.backend.domain.Componente;
import cl.aerotech.backend.domain.DetallePedido;
import cl.aerotech.backend.domain.EstadoCliente;
import cl.aerotech.backend.domain.EstadoComponente;
import cl.aerotech.backend.domain.EstadoPedido;
import cl.aerotech.backend.domain.Pedido;
import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.pedido.CambioEstadoPedidoRequest;
import cl.aerotech.backend.dto.pedido.ItemPedidoRequest;
import cl.aerotech.backend.dto.pedido.PedidoRequest;
import cl.aerotech.backend.dto.pedido.PedidoResponse;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.exception.ResourceNotFoundException;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.ComponenteRepository;
import cl.aerotech.backend.repository.PedidoRepository;
import cl.aerotech.backend.repository.UsuarioRepository;
import cl.aerotech.backend.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PedidoService {

    /** IVA aplicado a las ordenes de compra (Chile). */
    private static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    private static final Map<EstadoPedido, Set<EstadoPedido>> TRANSICIONES = Map.of(
            EstadoPedido.PENDIENTE,
            EnumSet.of(EstadoPedido.APROBADO, EstadoPedido.RECHAZADO, EstadoPedido.CANCELADO),
            EstadoPedido.APROBADO,
            EnumSet.of(EstadoPedido.ENVIADO, EstadoPedido.CANCELADO),
            EstadoPedido.ENVIADO,
            EnumSet.of(EstadoPedido.ENTREGADO)
    );

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ComponenteRepository componenteRepository;
    private final UsuarioRepository usuarioRepository;

    public PageResponse<PedidoResponse> listar(String q, EstadoPedido estado, Long clienteId,
                                                int pagina, int tamanio,
                                                UsuarioPrincipal actor) {
        Long filtroCliente = clienteId;

        if (actor.rol() == Rol.CLIENTE) {
            if (actor.clienteId() == null) {
                return new PageResponse<>(List.of(), 0, tamanio, 0, 0, true);
            }
            filtroCliente = actor.clienteId();
        }

        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        var paginaPedidos = pedidoRepository.buscar(
                q == null ? "" : q.trim(), estado, filtroCliente, pageable);

        return PageResponse.desde(paginaPedidos, PedidoResponse::from);
    }

    public PedidoResponse obtener(Long id, UsuarioPrincipal actor) {
        Pedido pedido = buscarEntidad(id);
        validarAcceso(pedido, actor);
        return PedidoResponse.from(pedido);
    }

    /**
     * Crea una orden de compra en estado PENDIENTE.
     * El precio de cada componente se congela al momento de la compra y el
     * total se calcula en el servidor (nunca se confia en el cliente).
     */
    @Transactional
    public PedidoResponse crear(PedidoRequest request, UsuarioPrincipal actor) {
        Cliente cliente = resolverCliente(request.clienteId(), actor);

        if (cliente.getEstado() == EstadoCliente.INACTIVO) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "La empresa " + cliente.getEmpresa() + " esta inactiva y no puede comprar");
        }

        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setCreadoPor(usuarioRepository.getReferenceById(actor.id()));
        pedido.setNumeroOrden(generarNumeroOrden());
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setObservaciones(request.observaciones());

        Set<Long> componentesUsados = new HashSet<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (ItemPedidoRequest item : request.items()) {
            if (!componentesUsados.add(item.componenteId())) {
                throw new BusinessException(
                        "El componente con id " + item.componenteId()
                                + " esta repetido. Ajusta la cantidad en una sola linea.");
            }

            Componente componente = componenteRepository.findById(item.componenteId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No existe el componente con id " + item.componenteId()));

            validarDisponible(componente, item.cantidad());

            BigDecimal subtotalLinea = componente.getPrecio()
                    .multiply(BigDecimal.valueOf(item.cantidad()))
                    .setScale(2, RoundingMode.HALF_UP);

            DetallePedido detalle = new DetallePedido();
            detalle.setComponente(componente);
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(componente.getPrecio());
            detalle.setSubtotal(subtotalLinea);
            pedido.agregarDetalle(detalle);

            subtotal = subtotal.add(subtotalLinea);
        }

        BigDecimal impuesto = subtotal.multiply(TASA_IVA).setScale(2, RoundingMode.HALF_UP);
        pedido.setSubtotal(subtotal);
        pedido.setImpuesto(impuesto);
        pedido.setTotal(subtotal.add(impuesto));

        return PedidoResponse.from(pedidoRepository.save(pedido));
    }

    /**
     * Flujo de estados:
     * PENDIENTE -> APROBADO | RECHAZADO | CANCELADO
     * APROBADO  -> ENVIADO | CANCELADO
     * ENVIADO   -> ENTREGADO
     *
     * El stock se descuenta al APROBAR y se repone si se cancela despues.
     * El CLIENTE solo puede cancelar sus propios pedidos PENDIENTES.
     */
    @Transactional
    public PedidoResponse cambiarEstado(Long id, CambioEstadoPedidoRequest request,
                                         UsuarioPrincipal actor) {
        Pedido pedido = buscarEntidad(id);
        EstadoPedido actual = pedido.getEstado();
        EstadoPedido nuevo = request.estado();

        if (actual == nuevo) {
            throw new BusinessException("El pedido ya se encuentra en estado " + actual);
        }

        if (actor.rol() == Rol.CLIENTE) {
            validarAcceso(pedido, actor);
            if (nuevo != EstadoPedido.CANCELADO || actual != EstadoPedido.PENDIENTE) {
                throw new BusinessException(HttpStatus.FORBIDDEN,
                        "Solo puedes cancelar tus propios pedidos en estado PENDIENTE");
            }
        } else {
            Set<EstadoPedido> permitidos = TRANSICIONES.get(actual);
            if (permitidos == null || !permitidos.contains(nuevo)) {
                throw new BusinessException(
                        "No se puede pasar de " + actual + " a " + nuevo);
            }
        }

        if (nuevo == EstadoPedido.APROBADO) {
            reservarStock(pedido);
        }

        if (nuevo == EstadoPedido.CANCELADO
                && (actual == EstadoPedido.APROBADO || actual == EstadoPedido.ENVIADO)) {
            liberarStock(pedido);
        }

        if (request.motivo() != null && !request.motivo().isBlank()) {
            String nota = "[" + nuevo + "] " + request.motivo().trim();
            String observaciones = pedido.getObservaciones();
            pedido.setObservaciones(observaciones == null || observaciones.isBlank()
                    ? nota
                    : (observaciones + " | " + nota));
        }

        pedido.setEstado(nuevo);
        pedido.setFechaActualizacion(Instant.now());
        return PedidoResponse.from(pedidoRepository.save(pedido));
    }

    private void validarDisponible(Componente componente, int cantidad) {
        if (componente.getEstado() == EstadoComponente.DESCONTINUADO
                || componente.getEstado() == EstadoComponente.EN_MANTENIMIENTO) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "El componente " + componente.getNombre() + " no esta disponible para venta");
        }

        if (componente.getStock() < cantidad) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Stock insuficiente de " + componente.getNombre()
                            + ". Disponible: " + componente.getStock()
                            + ", solicitado: " + cantidad);
        }
    }

    /**
     * Descuenta stock con bloqueo pesimista para evitar sobreventa cuando
     * dos pedidos se aprueban simultaneamente.
     */
    private void reservarStock(Pedido pedido) {
        for (DetallePedido detalle : pedido.getDetalles()) {
            Componente componente = componenteRepository
                    .findByIdParaActualizar(detalle.getComponente().getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No existe el componente con id " + detalle.getComponente().getId()));

            validarDisponible(componente, detalle.getCantidad());

            componente.setStock(componente.getStock() - detalle.getCantidad());
            if (componente.getStock() == 0) {
                componente.setEstado(EstadoComponente.AGOTADO);
            }
            componenteRepository.save(componente);
        }
    }

    private void liberarStock(Pedido pedido) {
        for (DetallePedido detalle : pedido.getDetalles()) {
            Componente componente = componenteRepository
                    .findByIdParaActualizar(detalle.getComponente().getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No existe el componente con id " + detalle.getComponente().getId()));

            componente.setStock(componente.getStock() + detalle.getCantidad());
            if (componente.getEstado() == EstadoComponente.AGOTADO && componente.getStock() > 0) {
                componente.setEstado(EstadoComponente.DISPONIBLE);
            }
            componenteRepository.save(componente);
        }
    }

    private Cliente resolverCliente(Long clienteId, UsuarioPrincipal actor) {
        if (actor.rol() == Rol.CLIENTE) {
            if (actor.clienteId() == null) {
                throw new BusinessException(
                        "Tu usuario no tiene una empresa vinculada. Contacta al administrador.");
            }
            return clienteRepository.findById(actor.clienteId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No existe la empresa vinculada a tu usuario"));
        }

        if (clienteId == null) {
            throw new BusinessException(
                    "Debes indicar la empresa cliente para generar el pedido");
        }

        return clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el cliente con id " + clienteId));
    }

    private void validarAcceso(Pedido pedido, UsuarioPrincipal actor) {
        if (actor.rol() == Rol.CLIENTE
                && !pedido.getCliente().getId().equals(actor.clienteId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN,
                    "Solo puedes acceder a los pedidos de tu empresa");
        }
    }

    private Pedido buscarEntidad(Long id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el pedido con id " + id));
    }

    private String generarNumeroOrden() {
        int anio = LocalDate.now().getYear();
        String prefijo = "PO-" + anio + "-";
        long correlativo = pedidoRepository.countByNumeroOrdenStartingWith(prefijo) + 1;
        String numero;

        do {
            numero = prefijo + String.format("%04d", correlativo++);
        } while (pedidoRepository.existsByNumeroOrden(numero));

        return numero;
    }
}
