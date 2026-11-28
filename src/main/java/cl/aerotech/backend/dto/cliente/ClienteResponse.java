package cl.aerotech.backend.dto.cliente;

import cl.aerotech.backend.domain.Cliente;

import java.time.Instant;

public record ClienteResponse(
        Long id,
        String empresa,
        String contacto,
        String correo,
        String telefono,
        String pais,
        String estado,
        Instant fechaRegistro
) {

    public static ClienteResponse from(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(),
                cliente.getEmpresa(),
                cliente.getContacto(),
                cliente.getCorreo(),
                cliente.getTelefono(),
                cliente.getPais(),
                cliente.getEstado().name(),
                cliente.getFechaRegistro()
        );
    }
}
