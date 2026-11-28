package cl.aerotech.backend.controller;

import cl.aerotech.backend.dto.dashboard.ResumenResponse;
import cl.aerotech.backend.security.UsuarioPrincipal;
import cl.aerotech.backend.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Metricas del panel principal segun el rol")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/resumen")
    @Operation(summary = "Resumen del panel",
            description = "ADMIN/VENDEDOR: clientes, stock critico, pedidos pendientes y ventas del mes. " +
                    "CLIENTE: sus pedidos, proyectos y total comprado.")
    public ResumenResponse resumen(@AuthenticationPrincipal UsuarioPrincipal actor) {
        return dashboardService.resumen(actor);
    }
}
