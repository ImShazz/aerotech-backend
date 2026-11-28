package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.RefreshToken;
import cl.aerotech.backend.domain.Usuario;
import cl.aerotech.backend.dto.auth.AuthResult;
import cl.aerotech.backend.dto.auth.LoginRequest;
import cl.aerotech.backend.dto.auth.UsuarioSesionResponse;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.repository.RefreshTokenRepository;
import cl.aerotech.backend.repository.UsuarioRepository;
import cl.aerotech.backend.security.JwtService;
import cl.aerotech.backend.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final cl.aerotech.backend.config.AppProperties appProperties;

    @Transactional
    public AuthResult login(LoginRequest request) {
        var autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email().trim().toLowerCase(), request.password()));

        UsuarioPrincipal principal = (UsuarioPrincipal) autenticacion.getPrincipal();
        Usuario usuario = usuarioRepository.findById(principal.id())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED,
                        "Credenciales invalidas"));

        String refreshToken = crearRefreshToken(usuario);

        return new AuthResult(
                jwtService.generarAccessToken(principal),
                refreshToken,
                jwtService.getDuracionAccessSegundos(),
                sesion(usuario)
        );
    }

    /**
     * Rota el refresh token: el token usado queda revocado y se emite uno nuevo.
     * Si se detecta un token ya revocado (posible robo o replay), se revocan
     * todos los tokens del usuario y se obliga a iniciar sesion nuevamente.
     *
     * noRollbackFor permite que las revocaciones se persistan aunque se
     * responda con error.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public AuthResult refresh(String tokenEnClaro) {
        if (tokenEnClaro == null || tokenEnClaro.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED,
                    "No hay una sesion activa. Inicia sesion nuevamente.");
        }

        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(tokenEnClaro))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED,
                        "La sesion no es valida. Inicia sesion nuevamente."));

        if (token.isRevocado()) {
            refreshTokenRepository.revocarTodosDeUsuario(token.getUsuario().getId());
            throw new BusinessException(HttpStatus.UNAUTHORIZED,
                    "Se detecto un uso no autorizado de la sesion. " +
                            "Por seguridad, vuelve a iniciar sesion.");
        }

        if (token.getExpiraEn().isBefore(Instant.now())) {
            token.setRevocado(true);
            refreshTokenRepository.save(token);
            throw new BusinessException(HttpStatus.UNAUTHORIZED,
                    "La sesion expiro. Inicia sesion nuevamente.");
        }

        Usuario usuario = token.getUsuario();
        if (!usuario.isActivo()) {
            token.setRevocado(true);
            refreshTokenRepository.save(token);
            throw new BusinessException(HttpStatus.UNAUTHORIZED,
                    "La cuenta esta desactivada. Contacta al administrador.");
        }

        // Rotacion: se invalida el token actual y se emite uno nuevo.
        token.setRevocado(true);
        refreshTokenRepository.save(token);

        UsuarioPrincipal principal = new UsuarioPrincipal(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getPassword(),
                usuario.getRol(),
                usuario.getCliente() != null ? usuario.getCliente().getId() : null,
                usuario.isActivo()
        );

        String nuevoRefresh = crearRefreshToken(usuario);

        return new AuthResult(
                jwtService.generarAccessToken(principal),
                nuevoRefresh,
                jwtService.getDuracionAccessSegundos(),
                sesion(usuario)
        );
    }

    @Transactional
    public void logout(String tokenEnClaro) {        if (tokenEnClaro == null || tokenEnClaro.isBlank()) {
            return;
        }

        refreshTokenRepository.findByTokenHash(hash(tokenEnClaro)).ifPresent(token -> {
            token.setRevocado(true);
            refreshTokenRepository.save(token);
        });
    }

    @Transactional(readOnly = true)
    public UsuarioSesionResponse sesionActual(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED,
                        "La sesion ya no es valida"));
        return sesion(usuario);
    }

    private String crearRefreshToken(Usuario usuario) {        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String tokenEnClaro = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken token = new RefreshToken();
        token.setTokenHash(hash(tokenEnClaro));
        token.setUsuario(usuario);
        token.setExpiraEn(Instant.now().plus(Duration.ofDays(appProperties.jwt().refreshDays())));
        token.setRevocado(false);
        refreshTokenRepository.save(token);

        // Limpieza oportunista de tokens antiguos.
        refreshTokenRepository.eliminarExpiradosYRevocados(Instant.now());

        return tokenEnClaro;
    }

    private UsuarioSesionResponse sesion(Usuario usuario) {
        return new UsuarioSesionResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol().name(),
                usuario.getCliente() != null ? usuario.getCliente().getId() : null,
                usuario.getCliente() != null ? usuario.getCliente().getEmpresa() : null
        );
    }

    private String hash(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
