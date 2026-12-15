package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.ConsultasService.*;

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
@RequestMapping("/api/obras/{obraId}/consultas")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','PROPIETARIO') and @accesos.puedeVer(principal,#obraId)")
class ConsultasController {
    private final ConsultasService servicio;

    @GetMapping
    List<Map<String, Object>> listar(@PathVariable long obraId, @AuthenticationPrincipal Perfil p) {
        return servicio.listar(obraId, p);
    }

    @GetMapping("/{id}")
    Map<String, Object> ver(
            @PathVariable long obraId, @PathVariable long id, @AuthenticationPrincipal Perfil p) {
        return servicio.ver(obraId, id, p);
    }

    @PostMapping
    @ResponseStatus(CREATED)
    @PreAuthorize("hasRole('PROPIETARIO') and @accesos.puedeVer(principal,#obraId)")
    Map<String, Object> crear(
            @PathVariable long obraId,
            @RequestBody @Valid Consulta c,
            @AuthenticationPrincipal Perfil p) {
        return servicio.crear(obraId, c, p);
    }

    @PostMapping("/{id}/respuestas")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(CREATED)
    Map<String, Object> responder(
            @PathVariable long obraId,
            @PathVariable long id,
            @RequestBody @Valid Mensaje m,
            @AuthenticationPrincipal Perfil p) {
        return servicio.responder(obraId, id, m, p);
    }

    @PatchMapping("/{id}/estado")
    Map<String, Object> cerrar(
            @PathVariable long obraId,
            @PathVariable long id,
            @RequestBody @Valid Cierre cierre,
            @AuthenticationPrincipal Perfil p) {
        return servicio.cerrar(obraId, id, cierre, p);
    }
}

@RestController
@RequiredArgsConstructor
class BandejaConsultasController {
    private final ConsultasService servicio;

    @GetMapping("/api/consultas")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    List<Map<String, Object>> bandeja(@AuthenticationPrincipal Perfil p) {
        return servicio.bandeja(p);
    }
}
