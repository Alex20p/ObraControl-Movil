package com.quiroz.obracontrolservice;

import com.google.firebase.auth.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.ObjectMapper;

@Service
class CorreoInvitacion {
    private final JdbcClient db;
    private final ObjectProvider<FirebaseAuth> firebase;
    private final ObjectMapper json;
    private final String clave, remitente, apk;

    CorreoInvitacion(JdbcClient db, ObjectProvider<FirebaseAuth> firebase, ObjectMapper json,
            @Value("${RESEND_API_KEY:}") String clave,
            @Value("${RESEND_FROM:}") String remitente,
            @Value("${APK_DOWNLOAD_URL:}") String apk) {
        this.db=db;
        this.firebase=firebase;
        this.json=json;
        this.clave=clave;
        this.remitente=remitente;
        this.apk=apk;
    }

    record DatosCorreo(String correo, String nombre, String apellido, String rol, String empresa, String obra) {}

    @TransactionalEventListener
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void enviar(InvitacionesController.Enviar evento) {
        long id=evento.id();
        var datos=db.sql("""
                SELECT i.correo,i.nombre,i.apellido,i.rol,e.nombre empresa,o.nombre obra
                FROM invitaciones_google i JOIN empresas e ON e.id=i.empresa_id
                JOIN obras o ON o.id=i.obra_id
                WHERE i.id=? AND i.vence>CURRENT_TIMESTAMP AND e.activo AND i.envio='PENDIENTE'
                """).param(id).query(DatosCorreo.class).optional();
        if (datos.isEmpty()) return;
        var d=datos.get();
        var extras=db.sql("""
                SELECT o.nombre FROM obras_invitadas a JOIN obras o ON o.id=a.obra_id
                WHERE a.invitacion_id=? ORDER BY o.nombre
                """).param(id).query(String.class).list();
        String estado;
        try {
            estado=entregar(d, extras);
        } catch (Exception ex) {
            // El enlace de acción y los datos de acceso nunca se escriben en logs.
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            estado="ERROR";
        }
        db.sql("UPDATE invitaciones_google SET envio=?,intento=CURRENT_TIMESTAMP WHERE id=?")
                .params(estado,id).update();
    }

    private String entregar(DatosCorreo d, List<String> extras) throws Exception {
        FirebaseAuth auth=firebase.getObject();
        UserRecord usuario;
        try {
            usuario=auth.getUserByEmail(d.correo());
        } catch (FirebaseAuthException e) {
            if (e.getAuthErrorCode()!=AuthErrorCode.USER_NOT_FOUND) throw e;
            usuario=auth.createUser(new UserRecord.CreateRequest().setEmail(d.correo()));
        }
        if (usuario==null) return "SIN_CONFIGURAR";
        if (usuario.isDisabled()) return "ERROR";
        // La contraseña solo se define desde el enlace enviado al titular.
        boolean nuevo=usuario.getProviderData().length==0;
        if (clave.isBlank() || remitente.isBlank()) return nuevo ? "CREAR_CLAVE" : "SIN_CONFIGURAR";
        String enlace=nuevo
                ? auth.generatePasswordResetLink(d.correo()) : "";
        var payload=Map.of("from",remitente,"to",List.of(d.correo()),
                "subject","Te invitaron a ObraControl","html",plantilla(d,extras,enlace,apk));
        var req=HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                .header("Authorization","Bearer "+clave)
                .header("Content-Type","application/json")
                .timeout(Duration.ofSeconds(12))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
        try (var http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            int status=http.send(req,HttpResponse.BodyHandlers.discarding()).statusCode();
            return status>=200 && status<300 ? "ENVIADO" : "ERROR";
        }
    }

    private static String escapar(String s) {
        return HtmlUtils.htmlEscape(Objects.toString(s,""));
    }

    static String plantilla(DatosCorreo d,List<String> extras,String enlace,String apk) {
        String nombre=(escapar(d.nombre())+" "+escapar(d.apellido())).trim();
        String descarga="";
        if (apk.startsWith("https://drive.google.com/") && !apk.contains(" ")) {
            descarga="<p><a href='"+escapar(apk)+"'>Descargar ObraControl para Android</a></p>";
        }
        String obras=escapar(d.obra());
        for (String extra:extras) obras+="<br>"+escapar(extra);
        String boton=enlace.isBlank() ? "<p>Para agregar una contraseña usa Mi perfil o solicita un enlace en la app.</p>"
                : "<p><a style='background:#1856be;color:white;padding:12px 18px;border-radius:10px;display:inline-block' href='"
                    + escapar(enlace) + "'>Crear mi contraseña</a></p>";
        return """
                <div style="font:16px/1.55 Arial;color:#182c49;max-width:540px;margin:auto">
                <h2 style="color:#1856be">ObraControl</h2>
                <p>Hola%s. Te invitamos a formar parte del equipo de <b>%s</b>.</p>
                <p>Correo de acceso<br><b>%s</b></p>
                <p>Tu rol<br><b>%s</b></p><p>Obras asignadas<br><b>%s</b></p>
                <p>Entra con Google usando este correo o con tu contraseña de ObraControl.
                Si ya tienes contraseña, puedes seguir usando la misma.</p>
                %s
                <p>La invitación dura 7 días. El enlace de contraseña puede caducar antes.
                Si vence, solicita otro desde la pantalla de inicio de sesión.</p>
                %s<p>Si no reconoces esta invitación, ignora este mensaje. No compartas el enlace.</p></div>
                """.formatted(nombre.isEmpty()?"":", "+nombre,escapar(d.empresa()),escapar(d.correo()),
                    "ALMACENERO".equals(d.rol())?"Almacenero":"Dueño de obra",obras,boton,descarga);
    }
}
