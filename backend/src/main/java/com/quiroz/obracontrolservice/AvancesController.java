package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.AvancesService.*;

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
class AvancesController {
    private final AvancesService servicio;

    @GetMapping("/cronograma")
    List<Map<String, Object>> actividades(@PathVariable long obraId) {
        return servicio.actividades(obraId);
    }

    @PostMapping("/cronograma")
    @ResponseStatus(CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    Map<String, Object> crear(@PathVariable long obraId, @RequestBody @Valid Actividad a) {
        return servicio.crear(obraId, a);
    }

    @GetMapping("/avances")
    List<Map<String, Object>> historial(@PathVariable long obraId) {
        return servicio.historial(obraId);
    }

    @PostMapping("/avances")
    @ResponseStatus(CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    Map<String, Object> registrar(
            @PathVariable long obraId,
            @RequestBody @Valid Avance a,
            @AuthenticationPrincipal Perfil usuario) {
        return servicio.registrar(obraId, a, usuario);
    }

    @GetMapping("/resumen-avance")
    Map<String, Object> resumen(@PathVariable long obraId) {
        return servicio.resumen(obraId);
    }
}
