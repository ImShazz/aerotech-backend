package cl.aerotech.backend.dto.usuario;

import cl.aerotech.backend.domain.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Actualizacion de usuario: la contrasena es opcional (null = conservar).
 */
public record UsuarioUpdateRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120)
        String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato valido")
        @Size(max = 150)
        String email,

        @Size(min = 8, max = 60, message = "La contrasena debe tener entre 8 y 60 caracteres")
        String password,

        @NotNull(message = "El rol es obligatorio")
        Rol rol,

        Long clienteId,

        boolean activo
) {
}
