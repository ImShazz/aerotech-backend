package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.EstadoPedido;
import cl.aerotech.backend.domain.Pedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    boolean existsByNumeroOrden(String numeroOrden);

    long countByNumeroOrdenStartingWith(String prefijo);

    long countByEstado(EstadoPedido estado);

    long countByClienteId(Long clienteId);

    List<Pedido> findTop5ByOrderByFechaCreacionDesc();

    List<Pedido> findTop5ByClienteIdOrderByFechaCreacionDesc(Long clienteId);

    @Query("""
            select p from Pedido p
            where (:q = '' or lower(p.numeroOrden) like lower(concat('%', :q, '%')))
              and (:estado is null or p.estado = :estado)
              and (:clienteId is null or p.cliente.id = :clienteId)
            order by p.fechaCreacion desc
            """)
    Page<Pedido> buscar(@Param("q") String q,
                        @Param("estado") EstadoPedido estado,
                        @Param("clienteId") Long clienteId,
                        Pageable pageable);

    @Query("""
            select coalesce(sum(p.total), 0) from Pedido p
            where p.estado in :estados
              and p.fechaCreacion >= :desde
            """)
    BigDecimal sumarVentasDesde(@Param("estados") Collection<EstadoPedido> estados,
                                @Param("desde") Instant desde);

    @Query("""
            select coalesce(sum(p.total), 0) from Pedido p
            where p.estado in :estados
              and p.cliente.id = :clienteId
            """)
    BigDecimal sumarComprasCliente(@Param("estados") Collection<EstadoPedido> estados,
                                   @Param("clienteId") Long clienteId);
}
