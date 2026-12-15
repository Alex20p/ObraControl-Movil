package com.quiroz.obracontrolservice;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "obra.firebase.credentials")
class FirebaseConfig {
    @Bean(destroyMethod = "delete")
    FirebaseApp firebaseApp(
            @Value("${obra.firebase.credentials}") Path archivo,
            @Value("${FIREBASE_PROJECT_ID:obracontrol-3b03f}") String proyecto)
            throws IOException {
        try (var entrada = Files.newInputStream(archivo)) {
            var credenciales = ServiceAccountCredentials.fromStream(entrada);
            if (!proyecto.equals(credenciales.getProjectId()))
                throw new IOException("Proyecto Firebase incorrecto");
            var opciones =
                    FirebaseOptions.builder()
                            .setCredentials(credenciales)
                            .setProjectId(credenciales.getProjectId())
                            .build();
            return FirebaseApp.initializeApp(opciones, "obracontrolservice");
        }
    }

    @Bean
    com.google.firebase.messaging.FirebaseMessaging messaging(FirebaseApp app) {
        return com.google.firebase.messaging.FirebaseMessaging.getInstance(app);
    }

    @Bean
    FirebaseAuth firebaseAuth(FirebaseApp app) {
        return FirebaseAuth.getInstance(app);
    }
}
