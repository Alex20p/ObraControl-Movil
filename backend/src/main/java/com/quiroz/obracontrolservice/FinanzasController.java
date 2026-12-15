package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.FinanzasService.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/obras/{obraId}")
@PreAuthorize("!hasRole('ALMACENERO') and @accesos.puedeVer(principal,#obraId)")
class FinanzasController {
    private final FinanzasService servicio;

    @GetMapping("/presupuesto")
    Map<String, Object> presupuesto(@PathVariable long obraId) {
        return servicio.presupuesto(obraId);
    }

    @RequestMapping(
            path = "/presupuesto",
            method = {RequestMethod.PUT, RequestMethod.POST})
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    Map<String, Object> fijar(@PathVariable long obraId, @Valid @RequestBody Monto datos) {
        return servicio.fijar(obraId, datos);
    }

    @GetMapping("/presupuesto/detalles")
    List<Map<String, Object>> detalles(@PathVariable long obraId) {
        return servicio.detalles(obraId);
    }

    @PutMapping("/presupuesto/detalles")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    List<Map<String, Object>> distribuir(
            @PathVariable long obraId, @Valid @RequestBody LineaPresupuesto l) {
        return servicio.distribuir(obraId, l);
    }

    @GetMapping("/gastos")
    List<Map<String, Object>> gastos(@PathVariable long obraId) {
        return servicio.gastos(obraId);
    }

    @PostMapping("/gastos")
    @ResponseStatus(CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    Map<String, Object> registrar(
            @PathVariable long obraId,
            @Valid @RequestBody Gasto g,
            @AuthenticationPrincipal Perfil p) {
        return servicio.registrar(obraId, g, p);
    }

    @GetMapping("/resumen-financiero")
    Map<String, Object> resumen(@PathVariable long obraId) {
        return servicio.resumen(obraId);
    }
}
