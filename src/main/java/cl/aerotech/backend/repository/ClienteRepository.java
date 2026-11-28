package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCaseAndIdNot(String correo, Long id);

    @Query("""
            select c from Cliente c
            where (:q = '' or lower(c.empresa) like lower(concat('%', :q, '%'))
                   or lower(c.contacto) like lower(concat('%', :q, '%'))
                   or lower(c.correo) like lower(concat('%', :q, '%')))
              and (:estado is null or c.estado = :estado)
            order by c.empresa
            """)
    Page<Cliente> buscar(@Param("q") String q,
                         @Param("estado") cl.aerotech.backend.domain.EstadoCliente estado,
                         Pageable pageable);
}
