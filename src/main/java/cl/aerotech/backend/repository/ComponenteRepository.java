package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.CategoriaComponente;
import cl.aerotech.backend.domain.Componente;
import cl.aerotech.backend.domain.EstadoComponente;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ComponenteRepository extends JpaRepository<Componente, Long> {

    Optional<Componente> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @Query("""
            select c from Componente c
            where (:q = '' or lower(c.nombre) like lower(concat('%', :q, '%'))
                   or lower(c.codigo) like lower(concat('%', :q, '%'))
                   or lower(c.fabricante) like lower(concat('%', :q, '%')))
              and (:categoria is null or c.categoria = :categoria)
              and (:estado is null or c.estado = :estado)
            order by c.nombre
            """)
    Page<Componente> buscar(@Param("q") String q,
                            @Param("categoria") CategoriaComponente categoria,
                            @Param("estado") EstadoComponente estado,
                            Pageable pageable);

    /**
     * Bloqueo pesimista usado al aprobar un pedido: la fila del componente
     * queda bloqueada hasta que termina la transaccion, evitando vender
     * dos veces la misma unidad de stock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Componente c where c.id = :id")
    Optional<Componente> findByIdParaActualizar(@Param("id") Long id);

    @Query("""
            select count(c) from Componente c
            where c.stock <= c.stockMinimo
              and c.estado <> :descontinuado
            """)
    long contarStockCritico(@Param("descontinuado") EstadoComponente descontinuado);
}
