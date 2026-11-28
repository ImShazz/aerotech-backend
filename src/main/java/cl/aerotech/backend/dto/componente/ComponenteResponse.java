package cl.aerotech.backend.dto.componente;

import cl.aerotech.backend.domain.Componente;

import java.math.BigDecimal;
import java.time.Instant;

public record ComponenteResponse(
        Long id,
        String codigo,
        String nombre,
        String categoria,
        String descripcion,
        String fabricante,
        BigDecimal precio,
        int stock,
        int stockMinimo,
        String estado,
        boolean stockCritico,
        Instant fechaCreacion
) {

    public static ComponenteResponse from(Componente componente) {
        return new ComponenteResponse(
                componente.getId(),
                componente.getCodigo(),
                componente.getNombre(),
                componente.getCategoria().name(),
                componente.getDescripcion(),
                componente.getFabricante(),
                componente.getPrecio(),
                componente.getStock(),
                componente.getStockMinimo(),
                componente.getEstado().name(),
                componente.getStock() <= componente.getStockMinimo(),
                componente.getFechaCreacion()
        );
    }
}
