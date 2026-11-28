package cl.aerotech.backend.dto.proyecto;

import cl.aerotech.backend.domain.Proyecto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ProyectoResponse(
        Long id,
        String nombre,
        String descripcion,
        Long clienteId,
        String clienteNombre,
        String estado,
        BigDecimal presupuesto,
        LocalDate fechaInicio,
        LocalDate fechaEntrega
) {

    public static ProyectoResponse from(Proyecto proyecto) {
        return new ProyectoResponse(
                proyecto.getId(),
                proyecto.getNombre(),
                proyecto.getDescripcion(),
                proyecto.getCliente().getId(),
                proyecto.getCliente().getEmpresa(),
                proyecto.getEstado().name(),
                proyecto.getPresupuesto(),
                proyecto.getFechaInicio(),
                proyecto.getFechaEntrega()
        );
    }
}
