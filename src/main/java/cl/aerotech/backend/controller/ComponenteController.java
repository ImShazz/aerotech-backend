package cl.aerotech.backend.controller;

import cl.aerotech.backend.domain.CategoriaComponente;
import cl.aerotech.backend.domain.EstadoComponente;
import cl.aerotech.backend.dto.componente.ComponenteRequest;
import cl.aerotech.backend.dto.componente.ComponenteResponse;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.service.ComponenteService;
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
@RequestMapping("/api/componentes")
@RequiredArgsConstructor
@Tag(name = "Componentes", description = "Catalogo de equipos de avionica")
public class ComponenteController {

    private final ComponenteService componenteService;

    @GetMapping
    @Operation(summary = "Listar catalogo (publico)",
            description = "Busqueda por nombre, codigo o fabricante, con filtros de categoria y estado.")
    public PageResponse<ComponenteResponse> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) CategoriaComponente categoria,
            @RequestParam(required = false) EstadoComponente estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return componenteService.listar(q, categoria, estado, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un componente por id (publico)")
    public ComponenteResponse obtener(@PathVariable Long id) {
        return componenteService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Crear componente (ADMIN / VENDEDOR)",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ComponenteResponse crear(@Valid @RequestBody ComponenteRequest request) {
        return componenteService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Actualizar componente (ADMIN / VENDEDOR)",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ComponenteResponse actualizar(@PathVariable Long id,
                                         @Valid @RequestBody ComponenteRequest request) {
        return componenteService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Eliminar componente (ADMIN / VENDEDOR)",
            description = "No permite eliminar componentes que ya forman parte de pedidos.",
            security = @SecurityRequirement(name = "bearerAuth"))
    public void eliminar(@PathVariable Long id) {
        componenteService.eliminar(id);
    }
}
