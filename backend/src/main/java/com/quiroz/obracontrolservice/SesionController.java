package com.quiroz.obracontrolservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

@org.springframework.context.annotation.Profile("!prod")
@RestController
@RequiredArgsConstructor
class SesionController {
    private final AuthenticationManager autenticacion;
    private final JwtService jwt;

    record Credenciales(
            @NotBlank @Size(max = 100) String usuario,
            @NotBlank @Size(max = 512) String password) {}

    @PostMapping("/api/auth/login")
    ResponseEntity<JwtService.Sesion> login(@Valid @RequestBody Credenciales datos) {
        try {
            var auth =
                    autenticacion.authenticate(
                            UsernamePasswordAuthenticationToken.unauthenticated(
                                    datos.usuario(), datos.password()));
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(jwt.emitir(auth.getName()));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
    }
}
