package cl.aerotech.backend.config;

import cl.aerotech.backend.domain.CategoriaComponente;
import cl.aerotech.backend.domain.Cliente;
import cl.aerotech.backend.domain.Componente;
import cl.aerotech.backend.domain.DetallePedido;
import cl.aerotech.backend.domain.EstadoCliente;
import cl.aerotech.backend.domain.EstadoComponente;
import cl.aerotech.backend.domain.EstadoPedido;
import cl.aerotech.backend.domain.EstadoProyecto;
import cl.aerotech.backend.domain.Pedido;
import cl.aerotech.backend.domain.Proyecto;
import cl.aerotech.backend.domain.Rol;
import cl.aerotech.backend.domain.Usuario;
import cl.aerotech.backend.repository.ClienteRepository;
import cl.aerotech.backend.repository.ComponenteRepository;
import cl.aerotech.backend.repository.PedidoRepository;
import cl.aerotech.backend.repository.ProyectoRepository;
import cl.aerotech.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Carga datos de demostracion la primera vez que se levanta la aplicacion.
 * Si ya existen usuarios, no vuelve a insertar informacion.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final BigDecimal IVA = new BigDecimal("0.19");

    private final ClienteRepository clienteRepository;
    private final ComponenteRepository componenteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProyectoRepository proyectoRepository;
    private final PedidoRepository pedidoRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarioRepository.count() > 0) {
            log.info("Datos existentes detectados: se omite la carga inicial");
            return;
        }

        log.info("Cargando datos de demostracion de AeroTech Avionics...");

        Cliente aerosur = crearCliente("AeroSur Ingeniería", "Carlos Pérez",
                "contacto@aerosur.cl", "+56 2 2345 6789", "Chile");
        Cliente andes = crearCliente("Andes Aerospace", "María González",
                "contacto@andesaerospace.cl", "+56 2 2987 6543", "Chile");
        Cliente condor = crearCliente("Cóndor Defense Systems", "Jorge Ramírez",
                "compras@condor.cl", "+56 2 2456 7890", "Chile");
        Cliente skyline = crearCliente("Skyline UAV", "Valentina Soto",
                "adquisiciones@skylineuav.cl", "+56 2 2765 4321", "Chile");
        Cliente pacifico = crearCliente("Pacífico Airlines", "Andrés Fuentes",
                "abastecimiento@pacificoairlines.cl", "+56 2 2678 1234", "Chile");

        Componente irs = crearComponente("NAV-1001", "Unidad de referencia inercial IRS-900",
                CategoriaComponente.NAVEGACION, "AeroTech Labs",
                "Sistema de navegación inercial de alta precisión para aeronaves de ala fija.",
                "48500.00", 12, 3, EstadoComponente.DISPONIBLE);
        crearComponente("NAV-1002", "Receptor GPS diferencial DGPS-5",
                CategoriaComponente.NAVEGACION, "Northstar Avionics",
                "Receptor GNSS con corrección diferencial para aproximaciones de precisión.",
                "12800.00", 20, 5, EstadoComponente.DISPONIBLE);
        crearComponente("COM-2001", "Transceptor VHF/UHF ARC-210",
                CategoriaComponente.COMUNICACIONES, "Rockwell Collins",
                "Radio multimodo VHF/UHF con capacidad de salto de frecuencia.",
                "35900.00", 8, 2, EstadoComponente.DISPONIBLE);
        Componente satcom = crearComponente("COM-2002", "Sistema de comunicaciones SATCOM-7",
                CategoriaComponente.COMUNICACIONES, "AeroTech Labs",
                "Terminal satelital para comunicaciones de largo alcance en vuelo.",
                "92500.00", 3, 1, EstadoComponente.DISPONIBLE);
        Componente mfd = crearComponente("INS-3001", "Pantalla multifunción MFD-15",
                CategoriaComponente.INSTRUMENTACION, "Garmin Defense",
                "Display táctil de 15 pulgadas para cabina glass cockpit.",
                "18400.00", 15, 4, EstadoComponente.DISPONIBLE);
        crearComponente("INS-3002", "Computadora de vuelo FCC-320",
                CategoriaComponente.INSTRUMENTACION, "Honeywell",
                "Computadora de control de vuelo con redundancia triple.",
                "67200.00", 5, 2, EstadoComponente.DISPONIBLE);
        Componente afcs = crearComponente("UAV-4001", "Controlador de vuelo autónomo AFCS-2",
                CategoriaComponente.UAV, "Skyline Systems",
                "Autopiloto digital para plataformas UAV tácticas.",
                "24750.00", 9, 3, EstadoComponente.DISPONIBLE);
        crearComponente("UAV-4002", "Estación de control terrestre GCS-Mobile",
                CategoriaComponente.UAV, "Skyline Systems",
                "Estación móvil de comando y control para flotas UAV.",
                "41800.00", 4, 2, EstadoComponente.DISPONIBLE);
        crearComponente("CON-5001", "Módem de enlace táctico Link-16",
                CategoriaComponente.CONECTIVIDAD, "ViaSat",
                "Terminal de datos táctico compatible con estándares aliados.",
                "78900.00", 6, 2, EstadoComponente.DISPONIBLE);
        Componente antena = crearComponente("CON-5002", "Antena conformal multibanda",
                CategoriaComponente.CONECTIVIDAD, "AeroTech Labs",
                "Antena de bajo perfil para integración en fuselaje.",
                "9600.00", 30, 6, EstadoComponente.DISPONIBLE);
        crearComponente("DEF-6001", "Sistema de identificación amigo-enemigo IFF",
                CategoriaComponente.DEFENSA, "Leonardo",
                "Transpondedor IFF Modo 5 para identificación segura.",
                "110000.00", 2, 3, EstadoComponente.DISPONIBLE);
        crearComponente("DEF-6002", "Contramedidas electrónicas ECM-4",
                CategoriaComponente.DEFENSA, "Elbit Systems",
                "Suite de guerra electrónica defensiva para aeronaves tácticas.",
                "132500.00", 1, 2, EstadoComponente.DISPONIBLE);
        crearComponente("DEF-6003", "Radar AESA compacto",
                CategoriaComponente.DEFENSA, "AeroTech Labs",
                "Radar de barrido electrónico activo para plataformas ligeras.",
                "158000.00", 0, 1, EstadoComponente.AGOTADO);
        crearComponente("COM-2003", "Receptor de alerta radar RWR",
                CategoriaComponente.COMUNICACIONES, "Thales",
                "Sistema pasivo de alerta y clasificación de amenazas.",
                "54300.00", 5, 2, EstadoComponente.EN_MANTENIMIENTO);

        Usuario admin = crearUsuario("Administrador AeroTech", "admin@aerotech.cl",
                "Admin123!", Rol.ADMIN, null);
        Usuario vendedor = crearUsuario("Vendedor AeroTech", "vendedor@aerotech.cl",
                "Vendedor123!", Rol.VENDEDOR, null);
        Usuario cliente = crearUsuario("Carlos Pérez", "cliente@aerotech.cl",
                "Cliente123!", Rol.CLIENTE, aerosur);

        crearProyecto("Modernización de aviónica", aerosur,
                "Actualización de la suite de navegación y comunicaciones de la flota.",
                EstadoProyecto.EN_EJECUCION, "1250000.00",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 12, 31));
        crearProyecto("Integración SATCOM flota regional", pacifico,
                "Instalación de terminales satelitales en aeronaves de mediano alcance.",
                EstadoProyecto.EN_EJECUCION, "480000.00",
                LocalDate.of(2026, 5, 15), LocalDate.of(2027, 2, 28));
        crearProyecto("Programa UAV de vigilancia", skyline,
                "Integración de control de vuelo autónomo y enlace táctico.",
                EstadoProyecto.PLANIFICACION, "320000.00",
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 6, 30));
        crearProyecto("Actualización IFF Cóndor", condor,
                "Reemplazo de transpondedores por equipos IFF Modo 5.",
                EstadoProyecto.FINALIZADO, "900000.00",
                LocalDate.of(2025, 10, 1), LocalDate.of(2026, 6, 30));
        crearProyecto("Certificación de navegación", andes,
                "Proceso de certificación de receptores DGPS para operaciones IFR.",
                EstadoProyecto.PLANIFICACION, "150000.00",
                LocalDate.of(2026, 10, 1), LocalDate.of(2027, 1, 31));

        crearPedido("PO-2026-0001", aerosur, cliente, EstadoPedido.PENDIENTE,
                Instant.now().minus(Duration.ofDays(2)),
                "Reposición para el programa de modernización.",
                List.of(new Linea(irs, 2), new Linea(mfd, 1)));

        crearPedido("PO-2026-0002", condor, vendedor, EstadoPedido.APROBADO,
                Instant.now().minus(Duration.ofDays(8)),
                "Orden aprobada para integración SATCOM.",
                List.of(new Linea(satcom, 1)));

        crearPedido("PO-2026-0003", skyline, vendedor, EstadoPedido.ENTREGADO,
                Instant.now().minus(Duration.ofDays(25)),
                "Entregado en bodega Santiago.",
                List.of(new Linea(afcs, 2), new Linea(antena, 1)));

        crearPedido("PO-2026-0004", andes, vendedor, EstadoPedido.RECHAZADO,
                Instant.now().minus(Duration.ofDays(12)),
                "[RECHAZADO] Presupuesto no aprobado por el cliente.",
                List.of(new Linea(mfd, 3)));

        log.info("Datos de demostracion cargados: 5 clientes, 14 componentes, 5 proyectos y 4 pedidos");
        log.info("Credenciales: admin@aerotech.cl/Admin123! - vendedor@aerotech.cl/Vendedor123! - cliente@aerotech.cl/Cliente123!");
    }

    private Cliente crearCliente(String empresa, String contacto, String correo,
                                 String telefono, String pais) {
        Cliente cliente = new Cliente();
        cliente.setEmpresa(empresa);
        cliente.setContacto(contacto);
        cliente.setCorreo(correo);
        cliente.setTelefono(telefono);
        cliente.setPais(pais);
        cliente.setEstado(EstadoCliente.ACTIVO);
        return clienteRepository.save(cliente);
    }

    private Componente crearComponente(String codigo, String nombre, CategoriaComponente categoria,
                                       String fabricante, String descripcion, String precio,
                                       int stock, int stockMinimo, EstadoComponente estado) {
        Componente componente = new Componente();
        componente.setCodigo(codigo);
        componente.setNombre(nombre);
        componente.setCategoria(categoria);
        componente.setFabricante(fabricante);
        componente.setDescripcion(descripcion);
        componente.setPrecio(new BigDecimal(precio));
        componente.setStock(stock);
        componente.setStockMinimo(stockMinimo);
        componente.setEstado(estado);
        return componenteRepository.save(componente);
    }

    private Usuario crearUsuario(String nombre, String email, String password,
                                 Rol rol, Cliente cliente) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setRol(rol);
        usuario.setCliente(cliente);
        usuario.setActivo(true);
        return usuarioRepository.save(usuario);
    }

    private void crearProyecto(String nombre, Cliente cliente, String descripcion,
                               EstadoProyecto estado, String presupuesto,
                               LocalDate inicio, LocalDate entrega) {
        Proyecto proyecto = new Proyecto();
        proyecto.setNombre(nombre);
        proyecto.setCliente(cliente);
        proyecto.setDescripcion(descripcion);
        proyecto.setEstado(estado);
        proyecto.setPresupuesto(new BigDecimal(presupuesto));
        proyecto.setFechaInicio(inicio);
        proyecto.setFechaEntrega(entrega);
        proyectoRepository.save(proyecto);
    }

    private void crearPedido(String numero, Cliente cliente, Usuario creador,
                             EstadoPedido estado, Instant fecha, String observaciones,
                             List<Linea> lineas) {
        Pedido pedido = new Pedido();
        pedido.setNumeroOrden(numero);
        pedido.setCliente(cliente);
        pedido.setCreadoPor(creador);
        pedido.setEstado(estado);
        pedido.setObservaciones(observaciones);
        pedido.setFechaCreacion(fecha);
        pedido.setFechaActualizacion(fecha.plus(Duration.ofHours(3)));

        BigDecimal subtotal = BigDecimal.ZERO;

        for (Linea linea : lineas) {
            BigDecimal valorLinea = linea.componente().getPrecio()
                    .multiply(BigDecimal.valueOf(linea.cantidad()))
                    .setScale(2, RoundingMode.HALF_UP);

            DetallePedido detalle = new DetallePedido();
            detalle.setComponente(linea.componente());
            detalle.setCantidad(linea.cantidad());
            detalle.setPrecioUnitario(linea.componente().getPrecio());
            detalle.setSubtotal(valorLinea);
            pedido.agregarDetalle(detalle);

            subtotal = subtotal.add(valorLinea);

            // Los pedidos aprobados o entregados ya reservaron stock.
            if (estado == EstadoPedido.APROBADO || estado == EstadoPedido.ENTREGADO) {
                linea.componente().setStock(linea.componente().getStock() - linea.cantidad());
                componenteRepository.save(linea.componente());
            }
        }

        BigDecimal impuesto = subtotal.multiply(IVA).setScale(2, RoundingMode.HALF_UP);
        pedido.setSubtotal(subtotal);
        pedido.setImpuesto(impuesto);
        pedido.setTotal(subtotal.add(impuesto));

        pedidoRepository.save(pedido);
    }

    private record Linea(Componente componente, int cantidad) {
    }
}
