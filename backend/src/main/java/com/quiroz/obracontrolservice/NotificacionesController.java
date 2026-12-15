package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.NotificacionesService.*;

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
@RequestMapping("/api")
@PreAuthorize("principal.uid()!=null")
@RequiredArgsConstructor
class NotificacionesController {
    private final NotificacionesService servicio;

    @PostMapping("/dispositivos")
    Map<String, Object> registrar(
            @RequestBody @Valid Dispositivo d, @AuthenticationPrincipal Perfil p) {
        return servicio.registrar(d, p);
    }

    @DeleteMapping("/dispositivos/{id}")
    @ResponseStatus(NO_CONTENT)
    void eliminar(@PathVariable long id, @AuthenticationPrincipal Perfil p) {
        servicio.eliminar(id, p);
    }

    @GetMapping({"/notificaciones", "/notificaciones/pendientes"})
    List<Map<String, Object>> listar(
            @AuthenticationPrincipal Perfil p, jakarta.servlet.http.HttpServletRequest request) {
        return servicio.listar(p, !request.getRequestURI().endsWith("/pendientes"));
    }

    @PatchMapping("/notificaciones/{id}/leida")
    @ResponseStatus(NO_CONTENT)
    void leer(@PathVariable long id, @AuthenticationPrincipal Perfil p) {
        servicio.leer(id, p);
    }

    @PatchMapping("/notificaciones/leer-todas")
    @ResponseStatus(NO_CONTENT)
    void leerTodas(@AuthenticationPrincipal Perfil p) {
        servicio.leerTodas(p);
    }
}
