package com.quiroz.obracontrolservice;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

@org.springframework.context.annotation.Profile("!prod")
@Service
class JwtService {
    private static final String EMISOR = "obracontrolservice";
    private final SecretKey clave;
    private final JwtParser parser;
    private final Duration vigencia;

    JwtService(
            @Value("${obra.jwt.secret}") String secreto,
            @Value("${obra.jwt.vigencia:PT1H}") Duration vigencia) {
        clave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secreto));
        parser =
                Jwts.parser()
                        .verifyWith(clave)
                        .requireIssuer(EMISOR)
                        .sig()
                        .clear()
                        .add(Jwts.SIG.HS256)
                        .and()
                        .build();
        if (vigencia.toSeconds() < 1)
            throw new IllegalArgumentException("La vigencia debe ser positiva.");
        this.vigencia = vigencia;
    }

    record Sesion(String token, String tipo, String usuario, long expiresIn) {}

    Sesion emitir(String usuario) {
        Instant ahora = Instant.now();
        String token =
                Jwts.builder()
                        .issuer(EMISOR)
                        .subject(usuario)
                        .issuedAt(Date.from(ahora))
                        .expiration(Date.from(ahora.plus(vigencia)))
                        .signWith(clave, Jwts.SIG.HS256)
                        .compact();
        return new Sesion(token, "Bearer", usuario, vigencia.toSeconds());
    }

    String verificar(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        if (claims.getExpiration() == null || claims.getSubject() == null) {
            throw new JwtException("Faltan datos de sesión.");
        }
        return claims.getSubject();
    }
}
