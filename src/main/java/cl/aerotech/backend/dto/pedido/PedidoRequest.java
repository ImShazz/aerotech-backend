package cl.aerotech.backend.dto.pedido;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PedidoRequest(
        /**
         * Obligatorio para ADMIN y VENDEDOR. Para CLIENTE se ignora:
         * el pedido siempre se asocia a la empresa del usuario autenticado.
         */
        Long clienteId,

        @Size(max = 500, message = "Las observaciones no pueden superar 500 caracteres")
        String observaciones,

        @NotEmpty(message = "El pedido debe tener al menos un componente")
        @Valid
        List<ItemPedidoRequest> items
) {
}
