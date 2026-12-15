package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.UsuariosService.*;

import static org.springframework.http.HttpStatus.*;

import com.google.firebase.auth.*;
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
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
class UsuariosController {
    private final UsuariosService servicio;

    @GetMapping("/usuarios/{uid}")
    Map<String, Object> ver(@PathVariable String uid, @AuthenticationPrincipal Perfil p) {
        return servicio.ver(uid, p);
    }

    @PostMapping("/usuarios")
    @ResponseStatus(CREATED)
    Map<String, Object> vincular(@Valid @RequestBody Alta datos, @AuthenticationPrincipal Perfil p) {
        return servicio.vincular(datos, p);
    }

    @PutMapping("/usuarios/{uid}")
    Map<String, Object> editar(
            @PathVariable String uid,
            @Valid @RequestBody RolUsuario c,
            @AuthenticationPrincipal Perfil p) {
        return servicio.editar(uid, c, p);
    }

    @PatchMapping("/usuarios/{uid}/estado")
    Map<String, Object> estado(
            @PathVariable String uid,
            @Valid @RequestBody EstadoUsuario e,
            @AuthenticationPrincipal Perfil p) {
        return servicio.estado(uid, e, p);
    }

    @GetMapping("/obras/{obraId}/asignaciones")
    List<Map<String, Object>> asignaciones(@PathVariable long obraId) {
        return servicio.asignaciones(obraId);
    }
}
