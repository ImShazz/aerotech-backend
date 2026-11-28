package cl.aerotech.backend;

import cl.aerotech.backend.domain.Componente;
import cl.aerotech.backend.repository.ComponenteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PedidoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ComponenteRepository componenteRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void clienteCreaPedidoYElServidorCalculaTotalesConIva() throws Exception {
        String token = login("cliente@aerotech.cl", "Cliente123!");
        Componente componente = buscarComponente("NAV-1002");

        MvcResult resultado = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "observaciones", "Pedido de prueba de integracion",
                                "items", List.of(Map.of(
                                        "componenteId", componente.getId(),
                                        "cantidad", 2))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.clienteNombre").value("AeroSur Ingeniería"))
                .andExpect(jsonPath("$.numeroOrden").isNotEmpty())
                .andReturn();

        JsonNode pedido = objectMapper.readTree(resultado.getResponse().getContentAsString());
        BigDecimal subtotal = componente.getPrecio().multiply(BigDecimal.valueOf(2));
        BigDecimal impuesto = subtotal.multiply(new BigDecimal("0.19"))
                .setScale(2, RoundingMode.HALF_UP);

        assertThat(new BigDecimal(pedido.get("subtotal").asText()))
                .isEqualByComparingTo(subtotal);
        assertThat(new BigDecimal(pedido.get("impuesto").asText()))
                .isEqualByComparingTo(impuesto);
        assertThat(new BigDecimal(pedido.get("total").asText()))
                .isEqualByComparingTo(subtotal.add(impuesto));
    }

    @Test
    void aprobacionDescuentaStockYYaNoPermiteReaprobar() throws Exception {
        String tokenCliente = login("cliente@aerotech.cl", "Cliente123!");
        String tokenVendedor = login("vendedor@aerotech.cl", "Vendedor123!");
        Componente componente = buscarComponente("NAV-1002");
        int stockInicial = componente.getStock();

        long pedidoId = crearPedido(tokenCliente, componente.getId(), 2);

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header("Authorization", "Bearer " + tokenVendedor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "APROBADO"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADO"));

        entityManager.flush();
        entityManager.clear();

        Componente actualizado = componenteRepository.findById(componente.getId()).orElseThrow();
        assertThat(actualizado.getStock()).isEqualTo(stockInicial - 2);

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header("Authorization", "Bearer " + tokenVendedor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "APROBADO"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelarPedidoAprobadoReponeElStock() throws Exception {
        String tokenCliente = login("cliente@aerotech.cl", "Cliente123!");
        String tokenVendedor = login("vendedor@aerotech.cl", "Vendedor123!");
        Componente componente = buscarComponente("NAV-1002");
        int stockInicial = componente.getStock();

        long pedidoId = crearPedido(tokenCliente, componente.getId(), 3);

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header("Authorization", "Bearer " + tokenVendedor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "APROBADO"))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header("Authorization", "Bearer " + tokenVendedor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "CANCELADO", "motivo", "Prueba de reposicion"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));

        entityManager.flush();
        entityManager.clear();

        Componente actualizado = componenteRepository.findById(componente.getId()).orElseThrow();
        assertThat(actualizado.getStock()).isEqualTo(stockInicial);
    }

    @Test
    void clienteNoPuedeAprobarSuPropioPedido() throws Exception {
        String tokenCliente = login("cliente@aerotech.cl", "Cliente123!");
        Componente componente = buscarComponente("NAV-1002");
        long pedidoId = crearPedido(tokenCliente, componente.getId(), 1);

        mockMvc.perform(patch("/api/pedidos/{id}/estado", pedidoId)
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "APROBADO"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void noPermiteComprarMasStockDelDisponible() throws Exception {
        String token = login("cliente@aerotech.cl", "Cliente123!");
        Componente componente = buscarComponente("DEF-6002");

        mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "items", List.of(Map.of(
                                        "componenteId", componente.getId(),
                                        "cantidad", 999))))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Stock insuficiente")));
    }

    @Test
    void clienteSoloVeLosPedidosDeSuEmpresa() throws Exception {
        String token = login("cliente@aerotech.cl", "Cliente123!");

        MvcResult resultado = mockMvc.perform(get("/api/pedidos")
                        .header("Authorization", "Bearer " + token)
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode contenido = objectMapper.readTree(resultado.getResponse().getContentAsString())
                .get("contenido");

        assertThat(contenido).isNotEmpty();
        contenido.forEach(pedido ->
                assertThat(pedido.get("clienteNombre").asText()).isEqualTo("AeroSur Ingeniería"));
    }

    private long crearPedido(String token, Long componenteId, int cantidad) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "items", List.of(Map.of(
                                        "componenteId", componenteId,
                                        "cantidad", cantidad))))))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(resultado.getResponse().getContentAsString())
                .get("id").asLong();
    }

    private Componente buscarComponente(String codigo) {
        return componenteRepository.findByCodigoIgnoreCase(codigo).orElseThrow();
    }

    private String login(String email, String password) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(resultado.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    private String json(Object valor) throws Exception {
        return objectMapper.writeValueAsString(valor);
    }
}
