package com.quiroz.obracontrolservice;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.quiroz.obracontrolservice.Accesos.Perfil;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
final class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UserDetailsService usuarios;

    private final Accesos accesos;
    private final FirebaseAuth firebase;

    private Perfil verificar(String token, boolean entrar, boolean alta, Long empresa) throws FirebaseAuthException {
        if (jwt != null)
            try {
                usuarios.loadUserByUsername(jwt.verificar(token));
                return new Perfil(null, null, "JEFATURA", 1L);
            } catch (JwtException | IllegalArgumentException e) {
                if (firebase == null || e instanceof io.jsonwebtoken.ExpiredJwtException) throw e;
            }
        if (firebase == null) throw new IllegalArgumentException("Firebase no configurado");
        var identidad = firebase.verifyIdToken(token, true);
        if (identidad == null) throw new IllegalArgumentException("Identidad inválida");
        if ((entrar || alta) && identidad.isEmailVerified() && identidad.getEmail() != null
                && identidad.getClaims().get("firebase") instanceof java.util.Map<?,?> firebaseInfo
                && firebaseInfo.get("sign_in_provider") instanceof String proveedor
                && ("google.com".equals(proveedor) || "password".equals(proveedor))) {
            if (alta) {
                if (empresa != null || identidad.getEmail().isBlank()) return null;
                return new Perfil(identidad.getUid(), identidad.getEmail(), "REGISTRO", 0);
            }
            return accesos.aceptarInvitaciones(identidad.getUid(), identidad.getEmail(), empresa,
                    "google.com".equals(proveedor));
        }
        return alta ? null : accesos.buscar(identidad.getUid(), empresa);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("/actuator/health".equals(request.getRequestURI())) response.setHeader("X-ObraControl-Version","1.24");
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                String seleccion = request.getHeader("X-Empresa-Id");
                if (seleccion != null && !seleccion.matches("[1-9][0-9]{0,17}")) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
                var perfil = verificar(header.substring(7), "GET".equals(request.getMethod()) && "/api/auth/me".equals(request.getRequestURI()),
                        "POST".equals(request.getMethod()) && "/api/auth/constructora".equals(request.getRequestURI()),
                        seleccion == null ? null : Long.valueOf(seleccion));
                if (perfil == null) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }
                var auth =
                        UsernamePasswordAuthenticationToken.authenticated(
                                perfil,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + perfil.rol())));
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(auth);
                SecurityContextHolder.setContext(context);
            } catch (JwtException
                    | IllegalArgumentException
                    | UsernameNotFoundException
                    | FirebaseAuthException e) {
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
