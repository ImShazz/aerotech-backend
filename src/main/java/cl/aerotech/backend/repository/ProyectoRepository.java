package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.EstadoProyecto;
import cl.aerotech.backend.domain.Proyecto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProyectoRepository extends JpaRepository<Proyecto, Long> {

    boolean existsByClienteId(Long clienteId);

    long countByEstado(EstadoProyecto estado);

    long countByClienteId(Long clienteId);

    @Query("""
            select p from Proyecto p
            where (:q = '' or lower(p.nombre) like lower(concat('%', :q, '%'))
                   or lower(p.descripcion) like lower(concat('%', :q, '%')))
              and (:clienteId is null or p.cliente.id = :clienteId)
              and (:estado is null or p.estado = :estado)
            order by p.nombre
            """)
    Page<Proyecto> buscar(@Param("q") String q,
                          @Param("clienteId") Long clienteId,
                          @Param("estado") EstadoProyecto estado,
                          Pageable pageable);
}
