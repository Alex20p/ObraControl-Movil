package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.*;

import jakarta.servlet.http.*;
import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;

import java.time.*;
import java.util.*;

@Configuration
@RequiredArgsConstructor
@SecurityScheme(
        name = "firebase",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
@OpenAPIDefinition(security = @SecurityRequirement(name = "firebase"))
class Infraestructura implements WebMvcConfigurer {
    private final Datos db;
    private final Accesos accesos;

    @org.springframework.beans.factory.annotation.Value("${obra.origenes:http://localhost:3000}")
    private String[] origenes;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origenes)
                .allowedHeaders("Content-Type", "Authorization", "X-Empresa-Id")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(
                        new HandlerInterceptor() {
                            @Override
                            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
                                if (!(req.getUserPrincipal() instanceof Authentication auth)
                                        || !(auth.getPrincipal() instanceof Perfil p)) return true;
                                var variables = req.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
                                if (!(variables instanceof Map<?, ?> ruta)) return true;
                                Object obra = ruta.get("obraId");
                                if (obra == null && String.valueOf(req.getAttribute(
                                        HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).startsWith("/api/obras/{id}"))
                                    obra = ruta.get("id");
                                if (obra == null) return true;
                                try {
                                    if (accesos.puedeVer(p, Long.parseLong(obra.toString()))) return true;
                                    res.setStatus(403);
                                } catch (NumberFormatException e) {
                                    res.setStatus(400);
                                }
                                return false;
                            }

                            @Override
                            public void afterCompletion(
                                    HttpServletRequest req,
                                    HttpServletResponse res,
                                    Object handler,
                                    Exception ex) {
                                if (res.getStatus() >= 300
                                        || ex != null
                                        || Set.of("GET", "HEAD", "OPTIONS")
                                                .contains(req.getMethod())) return;
                                if (!(req.getUserPrincipal() instanceof Authentication auth)
                                        || !(auth.getPrincipal() instanceof Perfil p)) return;
                                String ruta = req.getRequestURI();
                                var matcher =
                                        java.util.regex.Pattern.compile("/obras/(\\d+)")
                                                .matcher(ruta);
                                db.cambiar(
                                        "insert into"
                                            + " auditoria(uid,rol,accion,entidad,referencia,obra_id,empresa_id)"
                                            + " values(?,?,?,?,?,?,?)",
                                        p.getName(),
                                        p.rol(),
                                        req.getMethod(),
                                        req.getAttribute(
                                                        HandlerMapping
                                                                .BEST_MATCHING_PATTERN_ATTRIBUTE)
                                                .toString(),
                                        Objects.toString(res.getHeader("Location"), ruta),
                                        matcher.find() ? Long.valueOf(matcher.group(1)) : null, p.empresaId());
                            }
                        })
                .addPathPatterns("/api/**");
    }
}

@RestControllerAdvice
class Errores {
    @ExceptionHandler(com.google.cloud.storage.StorageException.class)
    org.springframework.http.ProblemDetail almacen() {
        return org.springframework.http.ProblemDetail.forStatusAndDetail(
                BAD_GATEWAY, "Almacenamiento no disponible");
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    org.springframework.http.ProblemDetail conflicto() {
        return org.springframework.http.ProblemDetail.forStatusAndDetail(
                CONFLICT, "Registro duplicado o referencia incompatible");
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    org.springframework.http.ProblemDetail validacion(
            org.springframework.web.bind.MethodArgumentNotValidException e) {
        var campo = e.getBindingResult().getFieldError();
        return org.springframework.http.ProblemDetail.forStatusAndDetail(
                BAD_REQUEST,
                "Revisa el campo " + (campo == null ? "solicitado" : campo.getField()));
    }
}
