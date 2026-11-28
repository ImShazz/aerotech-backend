package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.DetallePedido;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DetallePedidoRepository extends JpaRepository<DetallePedido, Long> {

    boolean existsByComponenteId(Long componenteId);
}
