package cl.aerotech.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loginConCredencialesValidasEntregaAccessTokenYCookieDeRefresh() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "email", "admin@aerotech.cl",
                                "password", "Admin123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
                .andReturn();

        Cookie refresh = resultado.getResponse().getCookie("aerotech_refresh");
        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getValue()).isNotBlank();
    }

    @Test
    void loginConPasswordIncorrectaResponde401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "email", "admin@aerotech.cl",
                                "password", "incorrecta"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endpointProtegidoSinTokenResponde401() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioAutenticadoPuedeConsultarSuSesion() throws Exception {
        String token = login("vendedor@aerotech.cl", "Vendedor123!");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("vendedor@aerotech.cl"))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));
    }

    @Test
    void refreshRotaElTokenYEntregaUnNuevoAccessToken() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "email", "cliente@aerotech.cl",
                                "password", "Cliente123!"))))
                .andExpect(status().isOk())
                .andReturn();

        Cookie cookieOriginal = login.getResponse().getCookie("aerotech_refresh");
        assertThat(cookieOriginal).isNotNull();

        MvcResult refresh = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(cookieOriginal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.usuario.clienteNombre").value("AeroSur Ingeniería"))
                .andReturn();

        Cookie cookieNueva = refresh.getResponse().getCookie("aerotech_refresh");
        assertThat(cookieNueva).isNotNull();
        assertThat(cookieNueva.getValue()).isNotEqualTo(cookieOriginal.getValue());
    }

    @Test
    void clienteNoPuedeAccederALaGestionDeUsuarios() throws Exception {
        String token = login("cliente@aerotech.cl", "Cliente123!");

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorNoPuedeAccederALaGestionDeUsuarios() throws Exception {
        String token = login("vendedor@aerotech.cl", "Vendedor123!");

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPuedeListarUsuarios() throws Exception {
        String token = login("admin@aerotech.cl", "Admin123!");

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3));
    }

    private String login(String email, String password) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cuerpo = objectMapper.readTree(resultado.getResponse().getContentAsString());
        return cuerpo.get("accessToken").asText();
    }

    private String json(Object valor) throws Exception {
        return objectMapper.writeValueAsString(valor);
    }
}
