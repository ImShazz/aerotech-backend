package cl.aerotech.backend.controller;

import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.usuario.UsuarioRequest;
import cl.aerotech.backend.dto.usuario.UsuarioResponse;
import cl.aerotech.backend.dto.usuario.UsuarioUpdateRequest;
import cl.aerotech.backend.security.UsuarioPrincipal;
import cl.aerotech.backend.service.UsuarioService;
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
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Usuarios", description = "Gestion de cuentas y roles (solo ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    @Operation(summary = "Listar usuarios")
    public PageResponse<UsuarioResponse> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Rol rol,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return usuarioService.listar(q, rol, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un usuario por id")
    public UsuarioResponse obtener(@PathVariable Long id) {
        return usuarioService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear usuario",
            description = "El rol CLIENTE exige clienteId para vincular la cuenta a una empresa.")
    public UsuarioResponse crear(@Valid @RequestBody UsuarioRequest request) {
        return usuarioService.crear(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar usuario",
            description = "La contrasena es opcional: si se omite, se conserva la actual.")
    public UsuarioResponse actualizar(@PathVariable Long id,
                                      @Valid @RequestBody UsuarioUpdateRequest request,
                                      @AuthenticationPrincipal UsuarioPrincipal actor) {
        return usuarioService.actualizar(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desactivar usuario",
            description = "No elimina el historial: desactiva la cuenta para conservar auditoria.")
    public void desactivar(@PathVariable Long id,
                           @AuthenticationPrincipal UsuarioPrincipal actor) {
        usuarioService.desactivar(id, actor);
    }
}
