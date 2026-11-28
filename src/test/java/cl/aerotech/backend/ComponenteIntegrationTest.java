package cl.aerotech.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComponenteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void catalogoEsPublicoYPaginado() throws Exception {
        mockMvc.perform(get("/api/componentes")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isArray())
                .andExpect(jsonPath("$.totalElementos").value(14))
                .andExpect(jsonPath("$.tamanio").value(5));
    }

    @Test
    void catalogoPermiteFiltrarPorCategoriaYBusqueda() throws Exception {
        mockMvc.perform(get("/api/componentes")
                        .param("q", "SATCOM")
                        .param("categoria", "COMUNICACIONES"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].codigo").value("COM-2002"));
    }

    @Test
    void crearComponenteSinTokenResponde401() throws Exception {
        mockMvc.perform(post("/api/componentes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(componenteValido("TEST-0001"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNoPuedeCrearComponentes() throws Exception {
        String token = login("cliente@aerotech.cl", "Cliente123!");

        mockMvc.perform(post("/api/componentes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(componenteValido("TEST-0001"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorPuedeCrearComponenteYQuedaDocumentadoEnElCatalogo() throws Exception {
        String token = login("vendedor@aerotech.cl", "Vendedor123!");

        mockMvc.perform(post("/api/componentes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(componenteValido("TEST-0001"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("TEST-0001"))
                .andExpect(jsonPath("$.estado").value("DISPONIBLE"));
    }

    @Test
    void precioInvalidoResponde400ConDetalleDeValidacion() throws Exception {
        String token = login("vendedor@aerotech.cl", "Vendedor123!");
        Map<String, Object> invalido = componenteValido("TEST-0002");
        invalido.put("precio", 0);

        mockMvc.perform(post("/api/componentes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.precio").exists());
    }

    @Test
    void stockCeroConEstadoDisponibleSeGuardaComoAgotado() throws Exception {
        String token = login("vendedor@aerotech.cl", "Vendedor123!");
        Map<String, Object> datos = componenteValido("TEST-0003");
        datos.put("stock", 0);

        mockMvc.perform(post("/api/componentes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(datos)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("AGOTADO"))
                .andExpect(jsonPath("$.stockCritico").value(true));
    }

    private Map<String, Object> componenteValido(String codigo) {
        return new java.util.LinkedHashMap<>(Map.of(
                "codigo", codigo,
                "nombre", "Componente de prueba " + codigo,
                "categoria", "NAVEGACION",
                "descripcion", "Componente creado por las pruebas de integracion",
                "fabricante", "AeroTech Labs",
                "precio", 15000.00,
                "stock", 5,
                "stockMinimo", 1,
                "estado", "DISPONIBLE"
        ));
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
