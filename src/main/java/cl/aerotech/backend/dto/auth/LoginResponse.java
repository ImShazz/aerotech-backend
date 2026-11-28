package cl.aerotech.backend.dto.auth;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UsuarioSesionResponse usuario
) {
}
