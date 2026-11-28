package cl.aerotech.backend.repository;

import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.domain.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByClienteId(Long clienteId);

    long countByRol(Rol rol);

    @Query("""
            select u from Usuario u
            where (:q = '' or lower(u.nombre) like lower(concat('%', :q, '%'))
                   or lower(u.email) like lower(concat('%', :q, '%')))
              and (:rol is null or u.rol = :rol)
            order by u.nombre
            """)
    Page<Usuario> buscar(@Param("q") String q,
                         @Param("rol") Rol rol,
                         Pageable pageable);
}
