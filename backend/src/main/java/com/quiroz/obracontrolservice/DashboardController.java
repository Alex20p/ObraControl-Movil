package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.DashboardService.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class DashboardController {
    private final DashboardService servicio;

    @GetMapping("/auditoria")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    List<Map<String, Object>> auditoria(@AuthenticationPrincipal Perfil p, @RequestParam(defaultValue = "0") @Min(0) int pagina) {
        return servicio.auditoria(pagina, p);
    }

    @GetMapping("/dashboard")
    Map<String, Object> general(@AuthenticationPrincipal Perfil p) {
        return servicio.general(p);
    }

    @GetMapping("/obras/{obraId}/dashboard")
    @PreAuthorize("@accesos.puedeVer(principal,#obraId)")
    Map<String, Object> panel(@PathVariable long obraId, @AuthenticationPrincipal Perfil p) {
        return servicio.panel(obraId, p);
    }
}
