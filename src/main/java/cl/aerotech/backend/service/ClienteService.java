package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.Cliente;
import cl.aerotech.backend.domain.EstadoCliente;
import cl.aerotech.backend.dto.cliente.ClienteRequest;
import cl.aerotech.backend.dto.cliente.ClienteResponse;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.exception.ResourceNotFoundException;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.PedidoRepository;
import cl.aerotech.backend.repository.ProyectoRepository;
import cl.aerotech.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final ProyectoRepository proyectoRepository;
    private final UsuarioRepository usuarioRepository;

    public PageResponse<ClienteResponse> listar(String q, EstadoCliente estado,
                                                int pagina, int tamanio) {
        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        var paginaClientes = clienteRepository.buscar(q == null ? "" : q.trim(), estado, pageable);
        return PageResponse.desde(paginaClientes, ClienteResponse::from);
    }

    public ClienteResponse obtener(Long id) {
        return ClienteResponse.from(buscarEntidad(id));
    }

    @Transactional
    public ClienteResponse crear(ClienteRequest request) {
        if (clienteRepository.existsByCorreoIgnoreCase(request.correo())) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Ya existe un cliente registrado con el correo " + request.correo());
        }

        Cliente cliente = new Cliente();
        aplicarCambios(cliente, request);
        return ClienteResponse.from(clienteRepository.save(cliente));
    }

    @Transactional
    public ClienteResponse actualizar(Long id, ClienteRequest request) {
        Cliente cliente = buscarEntidad(id);

        if (clienteRepository.existsByCorreoIgnoreCaseAndIdNot(request.correo(), id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "El correo " + request.correo() + " ya esta en uso por otro cliente");
        }

        aplicarCambios(cliente, request);
        return ClienteResponse.from(clienteRepository.save(cliente));
    }

    @Transactional
    public void eliminar(Long id) {
        Cliente cliente = buscarEntidad(id);

        if (pedidoRepository.countByClienteId(id) > 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "No se puede eliminar a " + cliente.getEmpresa()
                            + " porque tiene pedidos registrados");
        }
        if (proyectoRepository.existsByClienteId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "No se puede eliminar a " + cliente.getEmpresa()
                            + " porque tiene proyectos asociados");
        }
        if (usuarioRepository.existsByClienteId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "No se puede eliminar a " + cliente.getEmpresa()
                            + " porque tiene usuarios vinculados");
        }

        clienteRepository.delete(cliente);
    }

    private Cliente buscarEntidad(Long id) {
        return clienteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el cliente con id " + id));
    }

    private void aplicarCambios(Cliente cliente, ClienteRequest request) {
        cliente.setEmpresa(request.empresa().trim());
        cliente.setContacto(request.contacto().trim());
        cliente.setCorreo(request.correo().trim().toLowerCase());
        cliente.setTelefono(request.telefono());
        cliente.setPais(request.pais());
        cliente.setEstado(request.estado());
    }
}
