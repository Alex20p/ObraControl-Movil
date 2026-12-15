package com.quiroz.obracontrolservice;

import com.google.firebase.auth.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequiredArgsConstructor
class ActivacionEquipo {
    private final JdbcClient db;
    private final ObjectProvider<FirebaseAuth> firebase;
    private final Accesos accesos;
    private static final SecureRandom azar = new SecureRandom();
    private static final String letras = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    static String hash(String clave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(clave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    // El flujo anterior reservaba el correo antes de enviar el enlace.
    // No confundir esa reserva con una cuenta que ya tiene un método de acceso.
    private boolean reservaVacia(UserRecord usuario) {
        return !usuario.isDisabled() && !usuario.isEmailVerified()
                && usuario.getProviderData().length==0 && usuario.getPhoneNumber()==null
                && usuario.getCustomClaims().isEmpty() && usuario.getUserMetadata()!=null
                // El emulador registra el alta como primer inicio, con la misma marca de tiempo.
                && usuario.getUserMetadata().getLastSignInTimestamp()<=usuario.getUserMetadata().getCreationTimestamp()
                && usuario.getUserMetadata().getLastRefreshTimestamp()<=0
                && db.sql("SELECT uid FROM perfiles_firebase WHERE uid=? OR lower(correo)=lower(?)")
                    .params(usuario.getUid(),usuario.getEmail()).query(String.class).list().isEmpty();
    }

    Map<String,String> emitir(long id,String correo) {
        String reserva=null;
        try {
            var usuario=firebase.getObject().getUserByEmail(correo);
            if (usuario.isDisabled())
                throw new ResponseStatusException(CONFLICT,"La cuenta está deshabilitada.");
            if (!reservaVacia(usuario)) {
                db.sql("UPDATE invitaciones_google SET clave_hash=NULL,reserva_uid=NULL,envio='EXISTENTE',vence=? WHERE id=?")
                        .params(OffsetDateTime.now().plusDays(7),id).update();
                if(usuario.isEmailVerified()) {
                    long empresa=db.sql("SELECT empresa_id FROM invitaciones_google WHERE id=?")
                            .param(id).query(Long.class).single();
                    var perfil=accesos.aceptar(usuario.getUid(),correo,empresa,false,id);
                    if(perfil==null || db.sql("SELECT id FROM invitaciones_google WHERE id=?")
                            .param(id).query(Long.class).optional().isPresent())
                        throw new ResponseStatusException(CONFLICT);
                    return Map.of("estado","ASIGNADO");
                }
                return Map.of("estado","EXISTENTE");
            }
            reserva=usuario.getUid();
        } catch (FirebaseAuthException ex) {
            if (ex.getAuthErrorCode()!=AuthErrorCode.USER_NOT_FOUND)
                throw new ResponseStatusException(SERVICE_UNAVAILABLE);
        }
        var clave=new StringBuilder("OC");
        for(int i=0;i<16;i++) {
            if(i%4==0) clave.append('-');
            clave.append(letras.charAt(azar.nextInt(letras.length())));
        }
        db.sql("UPDATE invitaciones_google SET clave_hash=?,reserva_uid=?,envio='TEMPORAL',vence=? WHERE id=?")
                .params(hash(clave.toString()),reserva,OffsetDateTime.now().plusDays(1),id).update();
        return Map.of("temporal",clave.toString());
    }

    record Pendiente(long id,long empresaId,String reservaUid) {}

    @PostMapping("/api/auth/activar")
    @ResponseStatus(NO_CONTENT)
    @Transactional
    void activar(@RequestBody Map<String,String> datos) {
        String correo=Objects.toString(datos.get("correo"),"").trim().toLowerCase(Locale.ROOT);
        String temporal=Objects.toString(datos.get("temporal"),"");
        String nueva=Objects.toString(datos.get("nueva"),"");
        if (correo.length()>320 || temporal.length()!=22 || nueva.length()<8 || nueva.length()>128
                || nueva.isBlank() || nueva.toUpperCase(Locale.ROOT).startsWith("OC-") && nueva.length()==22)
            throw new ResponseStatusException(BAD_REQUEST);
        var inv=db.sql("""
                SELECT id,empresa_id,reserva_uid FROM invitaciones_google WHERE clave_hash=? AND correo=?
                AND vence>CURRENT_TIMESTAMP AND empresa_id IN (SELECT id FROM empresas WHERE activo)
                FOR UPDATE
                """).params(hash(temporal),correo).query(Pendiente.class).optional()
                .orElseThrow(()->new ResponseStatusException(BAD_REQUEST));
        if(db.sql("SELECT uid FROM perfiles_firebase WHERE lower(correo)=?").param(correo)
                .query(String.class).optional().isPresent()) throw new ResponseStatusException(CONFLICT);
        try {
            var auth=firebase.getObject();
            boolean reservada=inv.reservaUid()!=null;
            String uid=reservada?inv.reservaUid():UUID.randomUUID().toString();
            if(reservada) {
                var usuario=auth.getUser(uid);
                if(!correo.equalsIgnoreCase(usuario.getEmail()) || !reservaVacia(usuario))
                    throw new ResponseStatusException(CONFLICT);
            }
            if (accesos.aceptar(uid,correo,inv.empresaId(),false,inv.id())==null)
                throw new ResponseStatusException(CONFLICT);
            if(reservada) {
                auth.updateUser(new UserRecord.UpdateRequest(uid).setPassword(nueva));
            } else {
                auth.createUser(new UserRecord.CreateRequest().setUid(uid)
                        .setEmail(correo).setPassword(nueva).setEmailVerified(false));
            }
        } catch (FirebaseAuthException ex) {
            throw new ResponseStatusException(ex.getAuthErrorCode()==AuthErrorCode.EMAIL_ALREADY_EXISTS
                    ?CONFLICT:SERVICE_UNAVAILABLE);
        }
    }
}
