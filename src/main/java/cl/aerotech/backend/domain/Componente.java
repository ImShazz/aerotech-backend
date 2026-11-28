package cl.aerotech.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "componentes")
@Getter
@Setter
@NoArgsConstructor
public class Componente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 140)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoriaComponente categoria;

    @Column(length = 600)
    private String descripcion;

    @Column(length = 100)
    private String fabricante;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private int stockMinimo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private EstadoComponente estado = EstadoComponente.DISPONIBLE;

    @Column(nullable = false, updatable = false)
    private Instant fechaCreacion = Instant.now();

    /**
     * Bloqueo optimista: evita descuadres de stock cuando dos vendedores
     * aprueban pedidos que usan el mismo componente al mismo tiempo.
     */
    @Version
    private Long version;
}
