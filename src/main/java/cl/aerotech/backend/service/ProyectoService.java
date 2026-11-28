package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.Cliente;
import cl.aerotech.backend.domain.EstadoProyecto;
import cl.aerotech.backend.domain.Proyecto;
import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.dto.proyecto.ProyectoRequest;
import cl.aerotech.backend.dto.proyecto.ProyectoResponse;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.exception.ResourceNotFoundException;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.ProyectoRepository;
import cl.aerotech.backend.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProyectoService {

    private final ProyectoRepository proyectoRepository;
    private final ClienteRepository clienteRepository;

    public PageResponse<ProyectoResponse> listar(String q, Long clienteId, EstadoProyecto estado,
                                                 int pagina, int tamanio,
                                                 UsuarioPrincipal actor) {
        Long filtroCliente = clienteId;

        if (actor.rol() == Rol.CLIENTE) {
            if (actor.clienteId() == null) {
                return new PageResponse<>(List.of(), 0, tamanio, 0, 0, true);
            }
            filtroCliente = actor.clienteId();
        }

        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        var paginaProyectos = proyectoRepository.buscar(
                q == null ? "" : q.trim(), filtroCliente, estado, pageable);
        return PageResponse.desde(paginaProyectos, ProyectoResponse::from);
    }

    public ProyectoResponse obtener(Long id, UsuarioPrincipal actor) {
        Proyecto proyecto = buscarEntidad(id);

        if (actor.rol() == Rol.CLIENTE
                && !proyecto.getCliente().getId().equals(actor.clienteId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN,
                    "Solo puedes consultar los proyectos de tu empresa");
        }

        return ProyectoResponse.from(proyecto);
    }

    @Transactional
    public ProyectoResponse crear(ProyectoRequest request) {
        validarFechas(request);
        Cliente cliente = buscarCliente(request.clienteId());

        Proyecto proyecto = new Proyecto();
        aplicarCambios(proyecto, request, cliente);
        return ProyectoResponse.from(proyectoRepository.save(proyecto));
    }

    @Transactional
    public ProyectoResponse actualizar(Long id, ProyectoRequest request) {
        validarFechas(request);
        Proyecto proyecto = buscarEntidad(id);
        Cliente cliente = buscarCliente(request.clienteId());

        aplicarCambios(proyecto, request, cliente);
        return ProyectoResponse.from(proyectoRepository.save(proyecto));
    }

    @Transactional
    public void eliminar(Long id) {
        proyectoRepository.delete(buscarEntidad(id));
    }

    private Proyecto buscarEntidad(Long id) {
        return proyectoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el proyecto con id " + id));
    }

    private Cliente buscarCliente(Long clienteId) {
        return clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el cliente con id " + clienteId));
    }

    private void aplicarCambios(Proyecto proyecto, ProyectoRequest request, Cliente cliente) {
        proyecto.setNombre(request.nombre().trim());
        proyecto.setDescripcion(request.descripcion());
        proyecto.setCliente(cliente);
        proyecto.setEstado(request.estado());
        proyecto.setPresupuesto(request.presupuesto());
        proyecto.setFechaInicio(request.fechaInicio());
        proyecto.setFechaEntrega(request.fechaEntrega());
    }

    private void validarFechas(ProyectoRequest request) {
        if (request.fechaInicio() != null && request.fechaEntrega() != null
                && request.fechaEntrega().isBefore(request.fechaInicio())) {
            throw new BusinessException(
                    "La fecha de entrega no puede ser anterior a la fecha de inicio");
        }
    }
}
