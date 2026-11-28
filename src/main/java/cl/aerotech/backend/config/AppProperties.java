package cl.aerotech.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Propiedades propias de la aplicacion, externalizadas en application.yml
 * y sobrescribibles con variables de entorno.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Seed seed) {

    public record Jwt(
            String secret,
            long accessMinutes,
            long refreshDays,
            String cookieName,
            boolean cookieSecure
    ) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Seed(boolean enabled) {
    }
}
