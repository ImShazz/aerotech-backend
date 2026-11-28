package cl.aerotech.backend.controller;

import cl.aerotech.backend.domain.EstadoCliente;
import cl.aerotech.backend.dto.cliente.ClienteRequest;
import cl.aerotech.backend.dto.cliente.ClienteResponse;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.service.ClienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
@Tag(name = "Clientes", description = "Empresas compradoras (solo ADMIN y VENDEDOR)")
@SecurityRequirement(name = "bearerAuth")
public class ClienteController {

    private final ClienteService clienteService;

    @GetMapping
    @Operation(summary = "Listar clientes")
    public PageResponse<ClienteResponse> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) EstadoCliente estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return clienteService.listar(q, estado, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un cliente por id")
    public ClienteResponse obtener(@PathVariable Long id) {
        return clienteService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear cliente")
    public ClienteResponse crear(@Valid @RequestBody ClienteRequest request) {
        return clienteService.crear(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar cliente")
    public ClienteResponse actualizar(@PathVariable Long id,
                                      @Valid @RequestBody ClienteRequest request) {
        return clienteService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar cliente",
            description = "No permite eliminar clientes con pedidos, proyectos o usuarios asociados.")
    public void eliminar(@PathVariable Long id) {
        clienteService.eliminar(id);
    }
}
