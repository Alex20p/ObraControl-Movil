package com.quiroz.obracontrolservice.obras;

import com.quiroz.obracontrolservice.Accesos;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/obras")
class ObraController {
    private final ObraRepository obras;
    private final Accesos accesos;

    enum Estado {
        PLANIFICADA,
        EN_EJECUCION,
        SUSPENDIDA,
        FINALIZADA,
        CANCELADA
    }

    record Cambio(@jakarta.validation.constraints.NotNull Estado estado) {}

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    ObraRespuesta estado(@PathVariable long id, @RequestBody @Valid Cambio cambio) {
        var obra = buscar(id);
        obra.estado = cambio.estado().name();
        return obras.save(obra).respuesta();
    }

    private void validar(ObraDatos d, long empresaId) {
        if (d.ingenieroUid() != null) {
            var p = accesos.buscar(d.ingenieroUid(), empresaId);
            if (p == null || !p.adminEmpresa())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingeniero inválido");
        }
    }

    @GetMapping
    List<ObraRespuesta> listar(@AuthenticationPrincipal Accesos.Perfil perfil) {
        return accesos.obras(perfil);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@accesos.puedeVer(principal, #id)")
    ObraRespuesta detalle(@PathVariable long id) {
        return buscar(id).respuesta();
    }

    @PreAuthorize("principal.adminEmpresa()")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<ObraRespuesta> crear(@AuthenticationPrincipal Accesos.Perfil actor, @Valid @RequestBody ObraDatos datos) {
        Obra obra = new Obra();
        obra.empresaId = actor.empresaId();
        validar(datos, obra.empresaId);
        obra.actualizar(datos);
        var nueva = obras.save(obra).respuesta();
        return ResponseEntity.created(URI.create("/api/obras/" + nueva.id())).body(nueva);
    }

    @PreAuthorize("principal.adminEmpresa()")
    @PutMapping("/{id}")
    ObraRespuesta editar(@PathVariable long id, @Valid @RequestBody ObraDatos datos) {
        var obra = buscar(id);
        validar(datos, obra.empresaId);
        obra.actualizar(datos);
        return obras.save(obra).respuesta();
    }

    private Obra buscar(long id) {
        return obras.findById(id)
                .orElseThrow(
                        () ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND, "La obra no existe."));
    }
}
