package com.quiroz.obracontrolservice;

import static org.junit.jupiter.api.Assertions.*;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.*;

@ActiveProfiles("prod")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "server.address=127.0.0.1",
            "DB_URL=jdbc:h2:mem:prod;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
            "DB_USERNAME=sa",
            "DB_PASSWORD=",
            "GOOGLE_APPLICATION_CREDENTIALS=sin-archivo",
            "CORS_ORIGINS=http://localhost:3000",
            "obra.avisos=false"
        })
class ProduccionTest {
    @MockitoBean FirebaseApp app;
    @MockitoBean com.google.firebase.messaging.FirebaseMessaging mensajes;
    @MockitoBean FirebaseAuth auth;
    @LocalServerPort int port;

    @Test
    void accesoProduccion() throws Exception {
        var cliente = HttpClient.newHttpClient();
        var base = "http://127.0.0.1:" + port;
        for (var ruta :
                new String[] {
                    "/actuator/health", "/api/obras", "/api/auth/login", "/v3/api-docs"
                }) {
            var req = HttpRequest.newBuilder(URI.create(base + ruta));
            if (ruta.endsWith("login"))
                req.POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .header("Content-Type", "application/json");
            int status =
                    cliente.send(req.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
            assertEquals(
                    switch (ruta) {
                        case "/actuator/health" -> 200;
                        case "/api/obras" -> 401;
                        default -> 404;
                    },
                    status,
                    ruta);
        }
    }
}
