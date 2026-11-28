package cl.aerotech.backend.service;

import cl.aerotech.backend.domain.CategoriaComponente;
import cl.aerotech.backend.domain.Componente;
import cl.aerotech.backend.domain.EstadoComponente;
import cl.aerotech.backend.dto.componente.ComponenteRequest;
import cl.aerotech.backend.dto.componente.ComponenteResponse;
import cl.aerotech.backend.dto.comun.PageResponse;
import cl.aerotech.backend.exception.BusinessException;
import cl.aerotech.backend.exception.ResourceNotFoundException;
import cl.aerotech.backend.repository.ComponenteRepository;
import cl.aerotech.backend.repository.DetallePedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ComponenteService {

    private final ComponenteRepository componenteRepository;
    private final DetallePedidoRepository detallePedidoRepository;

    public PageResponse<ComponenteResponse> listar(String q, CategoriaComponente categoria,
                                                    EstadoComponente estado,
                                                    int pagina, int tamanio) {
        var pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        var paginaComponentes = componenteRepository.buscar(
                q == null ? "" : q.trim(), categoria, estado, pageable);
        return PageResponse.desde(paginaComponentes, ComponenteResponse::from);
    }

    public ComponenteResponse obtener(Long id) {
        return ComponenteResponse.from(buscarEntidad(id));
    }

    @Transactional
    public ComponenteResponse crear(ComponenteRequest request) {
        if (componenteRepository.existsByCodigoIgnoreCase(request.codigo())) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Ya existe un componente con el codigo " + request.codigo());
        }

        Componente componente = new Componente();
        aplicarCambios(componente, request);
        return ComponenteResponse.from(componenteRepository.save(componente));
    }

    @Transactional
    public ComponenteResponse actualizar(Long id, ComponenteRequest request) {
        Componente componente = buscarEntidad(id);

        if (componenteRepository.existsByCodigoIgnoreCaseAndIdNot(request.codigo(), id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "El codigo " + request.codigo() + " ya esta en uso por otro componente");
        }

        aplicarCambios(componente, request);
        return ComponenteResponse.from(componenteRepository.save(componente));
    }

    @Transactional
    public void eliminar(Long id) {
        Componente componente = buscarEntidad(id);

        if (detallePedidoRepository.existsByComponenteId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "No se puede eliminar " + componente.getNombre()
                            + " porque forma parte de pedidos registrados. "
                            + "Puedes marcarlo como DESCONTINUADO.");
        }

        componenteRepository.delete(componente);
    }

    private Componente buscarEntidad(Long id) {
        return componenteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe el componente con id " + id));
    }

    private void aplicarCambios(Componente componente, ComponenteRequest request) {
        EstadoComponente estado = request.estado();

        // Regla de negocio: el estado acompania al stock disponible.
        if (request.stock() == 0 && estado == EstadoComponente.DISPONIBLE) {
            estado = EstadoComponente.AGOTADO;
        } else if (request.stock() > 0 && estado == EstadoComponente.AGOTADO) {
            estado = EstadoComponente.DISPONIBLE;
        }

        componente.setCodigo(request.codigo().trim().toUpperCase());
        componente.setNombre(request.nombre().trim());
        componente.setCategoria(request.categoria());
        componente.setDescripcion(request.descripcion());
        componente.setFabricante(request.fabricante());
        componente.setPrecio(request.precio());
        componente.setStock(request.stock());
        componente.setStockMinimo(request.stockMinimo());
        componente.setEstado(estado);
    }
}
