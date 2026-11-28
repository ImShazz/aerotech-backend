package cl.aerotech.backend.controller;

import cl.aerotech.backend.domain.EstadoProyecto;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.proyecto.ProyectoRequest;
import cl.aerotech.backend.dto.proyecto.ProyectoResponse;
import cl.aerotech.backend.security.UsuarioPrincipal;
import cl.aerotech.backend.service.ProyectoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/proyectos")
@RequiredArgsConstructor
@Tag(name = "Proyectos", description = "Programas de integracion de avionica por cliente")
@SecurityRequirement(name = "bearerAuth")
public class ProyectoController {

    private final ProyectoService proyectoService;

    @GetMapping
    @Operation(summary = "Listar proyectos",
            description = "ADMIN y VENDEDOR ven todos. CLIENTE solo los de su empresa.")
    public PageResponse<ProyectoResponse> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) EstadoProyecto estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UsuarioPrincipal actor) {
        return proyectoService.listar(q, clienteId, estado, page, size, actor);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un proyecto por id")
    public ProyectoResponse obtener(@PathVariable Long id,
                                    @AuthenticationPrincipal UsuarioPrincipal actor) {
        return proyectoService.obtener(id, actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Crear proyecto (ADMIN / VENDEDOR)")
    public ProyectoResponse crear(@Valid @RequestBody ProyectoRequest request) {
        return proyectoService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Actualizar proyecto (ADMIN / VENDEDOR)")
    public ProyectoResponse actualizar(@PathVariable Long id,
                                       @Valid @RequestBody ProyectoRequest request) {
        return proyectoService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    @Operation(summary = "Eliminar proyecto (ADMIN / VENDEDOR)")
    public void eliminar(@PathVariable Long id) {
        proyectoService.eliminar(id);
    }
}
