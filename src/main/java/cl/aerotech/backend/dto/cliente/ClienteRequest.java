package cl.aerotech.backend.dto.cliente;

import cl.aerotech.backend.domain.EstadoCliente;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClienteRequest(
        @NotBlank(message = "La empresa es obligatoria")
        @Size(max = 120)
        String empresa,

        @NotBlank(message = "El contacto es obligatorio")
        @Size(max = 120)
        String contacto,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato valido")
        @Size(max = 150)
        String correo,

        @Size(max = 30)
        String telefono,

        @Size(max = 60)
        String pais,

        @NotNull(message = "El estado es obligatorio")
        EstadoCliente estado
) {
}
