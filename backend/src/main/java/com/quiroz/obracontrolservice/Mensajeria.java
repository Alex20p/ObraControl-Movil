package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.google.firebase.messaging.*;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@Component
@EnableScheduling
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "obra.avisos",
        matchIfMissing = true)
class Mensajeria {
    private final ObjectProvider<FirebaseMessaging> firebase;
    private final Datos db;
    private final Avisos avisos;

    @Scheduled(fixedDelay = 3600000, initialDelay = 60000)
    @Transactional
    public void retrasadas() {
        for (var c :
                db.filas(
                        "select id,obra_id,nombre from cronogramas where fin<? and ejecutado<100"
                                + " and not aviso_retraso for update",
                        LocalDate.now(Datos.LIMA))) {
            db.cambiar("update cronogramas set aviso_retraso=true where id=?", c.get("id"));
            avisos.emitir(
                    (long) c.get("obraId"),
                    "Actividad retrasada: " + c.get("nombre"),
                    "PROPIETARIO",
                    null);
        }
    }

    // Solo lee notificaciones confirmadas. Un fallo de FCM no revierte la operación original.
    // Los tres clientes envían tokens FCM. Un FID identifica otra clase de destino.
    @SuppressWarnings("deprecation")
    @Scheduled(fixedDelay = 30000, initialDelay = 20000)
    public void enviar() {
        var app = firebase.getIfAvailable();
        if (app == null) return;
        for (var n :
                db.filas(
                        """
select n.id,n.uid,n.obra_id,n.intentos from notificaciones n join obras o on n.obra_id=o.id
join empresas e on e.id=o.empresa_id and e.activo
join miembros_empresa p on n.uid=p.uid and p.empresa_id=o.empresa_id
where not n.enviada and not n.leida and n.intentos<4 and p.activo
and (p.rol='ADMINISTRADOR' or exists(select 1 from asignaciones_obra a where a.obra_id=n.obra_id and a.uid=n.uid))
and exists(select 1 from dispositivos_fcm d where d.uid=n.uid and d.fecha<=n.fecha)
order by n.id limit 50
""")) {
            if (db.cambiar(
                            "update notificaciones set intentos=intentos+1 where id=? and"
                                    + " intentos=? and not enviada",
                            n.get("id"),
                            n.get("intentos"))
                    != 1) continue;
            boolean ok = true;
            for (var d :
                    db.filas(
                            "select id,token from dispositivos_fcm where uid=? and fecha<=(select"
                                    + " fecha from notificaciones where id=?)",
                            n.get("uid"),
                            n.get("id"))) {
                var mensaje =
                        Message.builder()
                                .setToken((String) d.get("token"))
                                .setNotification(
                                        Notification.builder()
                                                .setTitle("ObraControl")
                                                .setBody("Tienes una actualización en tu obra")
                                                .build())
                                .putData("notificacionId", n.get("id").toString())
                                .putData("obraId", n.get("obraId").toString())
                                .build();
                try {
                    app.send(mensaje);
                } catch (FirebaseMessagingException error) {
                    if (error.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED)
                        db.cambiar("delete from dispositivos_fcm where id=?", d.get("id"));
                    else ok = false;
                }
            }
            if (ok) db.cambiar("update notificaciones set enviada=true where id=?", n.get("id"));
        }
    }
}
