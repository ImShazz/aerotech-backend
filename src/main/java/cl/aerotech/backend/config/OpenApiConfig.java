package cl.aerotech.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuracion de Swagger / OpenAPI.
 * Disponible en /swagger-ui.html y el JSON en /v3/api-docs.
 */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_JWT = "bearerAuth";

    @Bean
    public OpenAPI aeroTechOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AeroTech Avionics API")
                        .version("1.0.0")
                        .description("""
                                API REST del portal B2B de aprovisionamiento de avionica de AeroTech Avionics.

                                **Roles disponibles**
                                - `ADMIN`: acceso total, incluida la gestion de usuarios.
                                - `VENDEDOR`: catalogo, clientes, proyectos y aprobacion de pedidos.
                                - `CLIENTE`: catalogo publico, creacion y seguimiento de pedidos de su empresa.

                                **Autenticacion**
                                1. Ejecutar `POST /api/auth/login` con las credenciales de demostracion.
                                2. Copiar el `accessToken` de la respuesta.
                                3. Presionar **Authorize** e ingresar el token.
                                4. El refresh token se entrega en una cookie HttpOnly y se renueva en `POST /api/auth/refresh`.
                                """)
                        .contact(new Contact()
                                .name("Equipo AeroTech Avionics - DSY1104")
                                .email("contacto@aerotech.cl"))
                        .license(new License().name("Uso academico - Duoc UC")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Desarrollo local")))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT,
                        new SecurityScheme()
                                .name(ESQUEMA_JWT)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT de acceso obtenido en /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
    }
}
