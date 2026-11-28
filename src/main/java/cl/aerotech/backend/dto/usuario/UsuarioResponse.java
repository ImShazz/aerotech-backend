package cl.aerotech.backend.dto.usuario;

import cl.aerotech.backend.domain.Usuario;

import java.time.Instant;

public record UsuarioResponse(
        Long id,
        String nombre,
        String email,
        String rol,
        boolean activo,
        Long clienteId,
        String clienteNombre,
        Instant fechaCreacion
) {

    public static UsuarioResponse from(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol().name(),
                usuario.isActivo(),
                usuario.getCliente() != null ? usuario.getCliente().getId() : null,
                usuario.getCliente() != null ? usuario.getCliente().getEmpresa() : null,
                usuario.getFechaCreacion()
        );
    }
}
