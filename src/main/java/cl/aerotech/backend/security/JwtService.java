package cl.aerotech.backend.security;

import cl.aerotech.backend.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Generacion y validacion de access tokens JWT firmados con HS256.
 *
 * El token de acceso es de corta duracion y viaja en el header Authorization.
 * El refresh token NO es un JWT: es un valor aleatorio persistido como hash
 * y enviado al navegador en una cookie HttpOnly.
 */
@Service
public class JwtService {

    private final SecretKey clave;
    private final long duracionAccessMillis;

    public JwtService(AppProperties propiedades) {
        byte[] secreto = Decoders.BASE64.decode(propiedades.jwt().secret());
        if (secreto.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET debe tener al menos 256 bits (32 bytes) codificados en Base64");
        }
        this.clave = Keys.hmacShaKeyFor(secreto);
        this.duracionAccessMillis = Duration.ofMinutes(propiedades.jwt().accessMinutes()).toMillis();
    }

    public String generarAccessToken(UsuarioPrincipal usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario.getUsername())
                .claim("uid", usuario.id())
                .claim("nombre", usuario.nombre())
                .claim("rol", usuario.rol().name())
                .claim("clienteId", usuario.clienteId())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusMillis(duracionAccessMillis)))
                .signWith(clave)
                .compact();
    }

    public String extraerEmail(String token) {
        return leerClaims(token).getSubject();
    }

    public boolean esValido(String token, UserDetails usuario) {
        try {
            Claims claims = leerClaims(token);
            return claims.getSubject().equalsIgnoreCase(usuario.getUsername())
                    && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getDuracionAccessSegundos() {
        return duracionAccessMillis / 1000;
    }

    private Claims leerClaims(String token) {
        return Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
