package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.Datos.*;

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
@RequiredArgsConstructor
@RequestMapping("/api/obras/{obraId}/evidencias")
@PreAuthorize("!hasRole('ALMACENERO') and @accesos.puedeVer(principal,#obraId)")
class EvidenciasController {
    private final EvidenciasService servicio;

    @GetMapping
    List<Map<String, Object>> listar(@PathVariable long obraId, @AuthenticationPrincipal Perfil p) {
        return servicio.listar(obraId, p);
    }

    @GetMapping(
            value = "/{id}",
            produces = {"image/jpeg", "image/png"})
    org.springframework.http.ResponseEntity<byte[]> descargar(
            @PathVariable long obraId, @PathVariable long id, @AuthenticationPrincipal Perfil p) {
        return servicio.descargar(obraId, id, p);
    }

    @PostMapping(consumes = "multipart/form-data")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(CREATED)
    Map<String, Object> subir(
            @PathVariable long obraId,
            @RequestPart org.springframework.web.multipart.MultipartFile archivo,
            @RequestParam @NotBlank @Size(max = 500) String descripcion,
            @RequestParam(required = false) Long avanceId,
            @RequestParam(defaultValue = "false") boolean visible,
            @AuthenticationPrincipal Perfil p) {
        return servicio.subir(obraId, archivo, descripcion, avanceId, visible, p);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(NO_CONTENT)
    void ocultar(@PathVariable long obraId, @PathVariable long id) {
        servicio.ocultar(obraId, id);
    }
}
