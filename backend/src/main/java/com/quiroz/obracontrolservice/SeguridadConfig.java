package com.quiroz.obracontrolservice;

import com.google.firebase.auth.FirebaseAuth;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
class SeguridadConfig {
    @Bean
    @org.springframework.context.annotation.Profile("!prod")
    Pbkdf2PasswordEncoder encoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    @org.springframework.context.annotation.Profile("!prod")
    UserDetailsService usuarios(
            @Value("${spring.security.user.name}") String nombre,
            @Value("${spring.security.user.password}") String clave,
            Pbkdf2PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(
                User.withUsername(nombre)
                        .password(encoder.encode(clave))
                        .roles("JEFATURA")
                        .build());
    }

    @Bean
    @org.springframework.context.annotation.Profile("!prod")
    AuthenticationManager autenticacion(
            UserDetailsService usuarios, Pbkdf2PasswordEncoder encoder) {
        var proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(encoder);
        return new ProviderManager(proveedor);
    }

    @Bean
    SecurityFilterChain configurar(
            HttpSecurity http,
            ObjectProvider<JwtService> jwt,
            ObjectProvider<UserDetailsService> usuarios,
            Accesos accesos,
            ObjectProvider<FirebaseAuth> firebase)
            throws Exception {
        return http.cors(org.springframework.security.config.Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        r ->
                                r.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(
                                                HttpMethod.GET,
                                                "/actuator/health",
                                                "/swagger-ui/**",
                                                "/swagger-ui.html",
                                                "/v3/api-docs/**")
                                        .permitAll()
                                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/activar")
                                        .permitAll()
                                        .requestMatchers("/actuator/**")
                                        .denyAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        e ->
                                e.authenticationEntryPoint(
                                        (req, res, ex) -> {
                                            res.setHeader("WWW-Authenticate", "Bearer");
                                            res.setStatus(401);
                                        }))
                .addFilterBefore(
                        new JwtFilter(
                                jwt.getIfAvailable(),
                                usuarios.getIfAvailable(),
                                accesos,
                                firebase.getIfAvailable()),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
