package cl.aerotech.backend.dto.proyecto;

import cl.aerotech.backend.domain.EstadoProyecto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ProyectoRequest(
        @NotBlank(message = "El nombre del proyecto es obligatorio")
        @Size(max = 160)
        String nombre,

        @Size(max = 600)
        String descripcion,

        @NotNull(message = "El cliente es obligatorio")
        Long clienteId,

        @NotNull(message = "El estado es obligatorio")
        EstadoProyecto estado,

        @DecimalMin(value = "0.00", message = "El presupuesto no puede ser negativo")
        BigDecimal presupuesto,

        LocalDate fechaInicio,

        LocalDate fechaEntrega
) {
}
