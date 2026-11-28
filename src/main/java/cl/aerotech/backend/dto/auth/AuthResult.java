package cl.aerotech.backend.dto.auth;

/**
 * Resultado interno del servicio de autenticacion. Contiene el refresh token
 * en claro para que el controlador lo escriba en una cookie HttpOnly.
 */
public record AuthResult(
        String accessToken,
        String refreshToken,
        long expiresIn,
        UsuarioSesionResponse usuario
) {
}
