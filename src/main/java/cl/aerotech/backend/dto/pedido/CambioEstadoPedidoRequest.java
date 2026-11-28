package cl.aerotech.backend.dto.pedido;

import cl.aerotech.backend.domain.EstadoPedido;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CambioEstadoPedidoRequest(
        @NotNull(message = "El nuevo estado es obligatorio")
        EstadoPedido estado,

        @Size(max = 300, message = "El motivo no puede superar 300 caracteres")
        String motivo
) {
}
