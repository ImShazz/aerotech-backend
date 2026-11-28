package cl.aerotech.backend.dto.pedido;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ItemPedidoRequest(
        @NotNull(message = "El componente es obligatorio")
        Long componenteId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad minima es 1")
        @Max(value = 999, message = "La cantidad maxima por linea es 999")
        Integer cantidad
) {
}
