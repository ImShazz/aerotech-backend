package cl.aerotech.backend.dto.auth;

public record UsuarioSesionResponse(
        Long id,
        String nombre,
        String email,
        String rol,
        Long clienteId,
        String clienteNombre
) {
}
