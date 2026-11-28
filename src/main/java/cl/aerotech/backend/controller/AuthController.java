package cl.aerotech.backend.controller;

import cl.aerotech.backend.config.AppProperties;
import cl.aerotech.backend.dto.auth.AuthResult;
import cl.aerotech.backend.dto.auth.LoginRequest;
import cl.aerotech.backend.dto.auth.LoginResponse;
import cl.aerotech.backend.dto.auth.UsuarioSesionResponse;
import cl.aerotech.backend.security.UsuarioPrincipal;
import cl.aerotech.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticacion", description = "Login, refresh, logout y sesion actual")
public class AuthController {

    private final AuthService authService;
    private final AppProperties appProperties;

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesion",
            description = "Valida credenciales con BCrypt, entrega un access token JWT " +
                    "(15 min) y un refresh token en cookie HttpOnly (7 dias).")
    public LoginResponse login(@Valid @RequestBody LoginRequest request,
                               HttpServletResponse response) {
        AuthResult resultado = authService.login(request);
        response.addHeader(HttpHeaders.SET_COOKIE,
                construirCookie(resultado.refreshToken(),
                        Duration.ofDays(appProperties.jwt().refreshDays())).toString());

        return new LoginResponse(
                resultado.accessToken(),
                "Bearer",
                resultado.expiresIn(),
                resultado.usuario()
        );
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar el access token",
            description = "Rota el refresh token (cookie HttpOnly) y emite un nuevo access token. " +
                    "Detecta reutilizacion de tokens y revoca toda la sesion si corresponde.")
    public LoginResponse refresh(
            @CookieValue(name = "aerotech_refresh", required = false) String refreshToken,
            HttpServletResponse response) {
        AuthResult resultado = authService.refresh(refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE,
                construirCookie(resultado.refreshToken(),
                        Duration.ofDays(appProperties.jwt().refreshDays())).toString());

        return new LoginResponse(
                resultado.accessToken(),
                "Bearer",
                resultado.expiresIn(),
                resultado.usuario()
        );
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar sesion",
            description = "Revoca el refresh token y elimina la cookie HttpOnly.")
    public void logout(
            @CookieValue(name = "aerotech_refresh", required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE,
                construirCookie("", Duration.ZERO).toString());
    }

    @GetMapping("/me")
    @Operation(summary = "Datos del usuario autenticado",
            security = @SecurityRequirement(name = "bearerAuth"))
    public UsuarioSesionResponse me(@AuthenticationPrincipal UsuarioPrincipal actor) {
        return authService.sesionActual(actor.id());
    }

    private ResponseCookie construirCookie(String valor, Duration duracion) {
        return ResponseCookie.from(appProperties.jwt().cookieName(), valor)
                .httpOnly(true)
                .secure(appProperties.jwt().cookieSecure())
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(duracion)
                .build();
    }
}
