package com.quiroz.obracontrolservice.inventario;

import static com.quiroz.obracontrolservice.inventario.SolicitudesService.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.*;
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
@RequestMapping("/api/obras/{obraId}/solicitudes")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','ALMACENERO') and @accesos.puedeVer(principal,#obraId)")
class SolicitudesController {
    private final SolicitudesService servicio;

    @GetMapping
    List<Map<String, Object>> lista(@PathVariable long obraId) {
        return servicio.lista(obraId);
    }

    @GetMapping("/{id}")
    Map<String, Object> detalle(@PathVariable long obraId, @PathVariable long id) {
        return servicio.detalle(obraId, id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(CREATED)
    Map<String, Object> crear(
            @PathVariable long obraId,
            @Valid @RequestBody Pedido p,
            @AuthenticationPrincipal Perfil usuario) {
        return servicio.crear(obraId, p, usuario);
    }

    @PostMapping("/{id}/atender")
    Map<String, Object> atender(
            @PathVariable long obraId,
            @PathVariable long id,
            @RequestBody @Valid Entrega e,
            @AuthenticationPrincipal Perfil u) {
        return servicio.atender(obraId, id, e, u);
    }

    @PostMapping("/{id}/rechazar")
    Map<String, Object> rechazar(@PathVariable long obraId, @PathVariable long id) {
        return servicio.rechazar(obraId, id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    Map<String, Object> cancelar(@PathVariable long obraId, @PathVariable long id) {
        return servicio.cancelar(obraId, id);
    }
}
