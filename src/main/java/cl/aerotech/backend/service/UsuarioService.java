package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.Cliente;
import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.domain.Usuario;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.usuario.UsuarioRequest;
import cl.aerotech.backend.dto.usuario.UsuarioResponse;
import cl.aerotech.backend.dto.usuario.UsuarioUpdateRequest;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.exception.ResourceNotFoundException;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.UsuarioRepository;
import cl.aerotech.backend.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;

    public PageResponse<UsuarioResponse> listar(String q, Rol rol, int pagina, int tamanio) {
        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        var paginaUsuarios = usuarioRepository.buscar(
                q == null ? "" : q.trim(), rol, pageable);
        return PageResponse.desde(paginaUsuarios, UsuarioResponse::from);
    }

    public UsuarioResponse obtener(Long id) {
        return UsuarioResponse.from(buscarEntidad(id));
    }

    @Transactional
    public UsuarioResponse crear(UsuarioRequest request) {
        if (usuarioRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Ya existe un usuario con el correo " + request.email());
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(request.nombre().trim());
        usuario.setEmail(request.email().trim().toLowerCase());
        usuario.setPassword(passwordEncoder.encode(request.password()));
        usuario.setRol(request.rol());
        usuario.setCliente(resolverCliente(request.rol(), request.clienteId()));
        usuario.setActivo(true);

        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request, UsuarioPrincipal actor) {
        Usuario usuario = buscarEntidad(id);

        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "El correo " + request.email() + " ya esta en uso por otro usuario");
        }

        if (usuario.getId().equals(actor.id()) && !request.activo()) {
            throw new BusinessException("No puedes desactivar tu propia cuenta");
        }

        if (usuario.getId().equals(actor.id()) && request.rol() != Rol.ADMIN) {
            throw new BusinessException("No puedes quitarte el rol de administrador");
        }

        if (usuario.getRol() == Rol.ADMIN && request.rol() != Rol.ADMIN
                && usuarioRepository.countByRol(Rol.ADMIN) <= 1) {
            throw new BusinessException(
                    "Debe existir al menos un usuario con rol ADMIN en el sistema");
        }

        usuario.setNombre(request.nombre().trim());
        usuario.setEmail(request.email().trim().toLowerCase());
        usuario.setRol(request.rol());
        usuario.setActivo(request.activo());
        usuario.setCliente(resolverCliente(request.rol(), request.clienteId()));

        if (request.password() != null && !request.password().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.password()));
        }

        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    @Transactional
    public void desactivar(Long id, UsuarioPrincipal actor) {
        Usuario usuario = buscarEntidad(id);

        if (usuario.getId().equals(actor.id())) {
            throw new BusinessException("No puedes desactivar tu propia cuenta");
        }

        if (usuario.getRol() == Rol.ADMIN && usuarioRepository.countByRol(Rol.ADMIN) <= 1) {
            throw new BusinessException(
                    "Debe existir al menos un usuario con rol ADMIN en el sistema");
        }

        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    private Usuario buscarEntidad(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el usuario con id " + id));
    }

    /**
     * Un usuario CLIENTE debe estar vinculado a una empresa para poder
     * crear pedidos. ADMIN y VENDEDOR pueden no tener empresa.
     */
    private Cliente resolverCliente(Rol rol, Long clienteId) {
        if (rol != Rol.CLIENTE) {
            return clienteId != null ? buscarCliente(clienteId) : null;
        }

        if (clienteId == null) {
            throw new BusinessException(
                    "Un usuario con rol CLIENTE debe estar vinculado a una empresa cliente");
        }
        return buscarCliente(clienteId);
    }

    private Cliente buscarCliente(Long clienteId) {
        return clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el cliente con id " + clienteId));
    }
}
