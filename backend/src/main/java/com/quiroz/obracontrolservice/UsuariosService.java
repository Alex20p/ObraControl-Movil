package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.google.firebase.auth.*;
import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class UsuariosService {
    private final Datos db;
    private final ObjectProvider<FirebaseAuth> proveedor;

    enum Rol {
        ADMINISTRADOR,
        PROPIETARIO,
        ALMACENERO
    }

    record Alta(
            @NotBlank @Email @Size(max = 320) String correo,
            String uidConfirmado,
            @NotNull Rol rol) {}

    record RolUsuario(@NotNull Rol rol) {}

    record EstadoUsuario(@NotNull Boolean activo) {}

    Map<String, Object> ver(String uid, Perfil p) {
        return db.uno("select p.uid,p.correo,m.rol,m.activo,c.nombre,c.apellido,c.telefono from perfiles_firebase p join miembros_empresa m on p.uid=m.uid left join contactos_equipo c on c.uid=m.uid and c.empresa_id=m.empresa_id where p.uid=? and m.empresa_id=?", uid, p.empresaId());
    }

    Map<String, Object> vincular(Alta datos, Perfil p) {
        var auth = proveedor.getIfAvailable();
        if (auth == null)
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Firebase no configurado");
        try {
            var usuario = auth.getUserByEmail(datos.correo());
            Datos.exigir(
                    usuario.isEmailVerified() || usuario.getUid().equals(datos.uidConfirmado()),
                    "Confirma el UID en Firebase para correos sin verificar");
            Datos.exigir(!usuario.isDisabled(), "Cuenta deshabilitada");
            verificarAdministrador(p);
            String uid = usuario.getUid();
            db.cambiar("""
                    insert into perfiles_firebase(uid,correo)
                    select ?,? where not exists (select 1 from perfiles_firebase where uid=?)
                    """, uid, usuario.getEmail(), uid);
            Datos.exigir(!db.filas("select uid from perfiles_firebase where uid=? and lower(correo)=lower(?)",
                    uid, usuario.getEmail()).isEmpty(), "Revisa el correo de la cuenta");
            db.cambiar("insert into miembros_empresa(empresa_id,uid,rol) values(?,?,?)",
                    p.empresaId(), uid, datos.rol().name());
            return ver(uid, p);
        } catch (FirebaseAuthException ex) {
            if (ex.getAuthErrorCode() == AuthErrorCode.USER_NOT_FOUND)
                throw new ResponseStatusException(
                        NOT_FOUND, "Primero registra la cuenta en Firebase Authentication");
            throw new ResponseStatusException(BAD_GATEWAY, "No se pudo consultar Firebase");
        }
    }

    // Serializa los cambios de permisos entre administradores y revalida al solicitante.
    private void verificarAdministrador(Perfil actor) {
        var administradores = db.filas(
                "select uid from miembros_empresa where empresa_id=? and activo and rol='ADMINISTRADOR' order by uid for update", actor.empresaId());
        if (administradores.stream().noneMatch(a -> actor.uid().equals(a.get("uid"))))
            throw new ResponseStatusException(FORBIDDEN, "Tu acceso de administrador ha cambiado");
    }

    Map<String, Object> editar(String uid, RolUsuario c, Perfil p) {
        verificarAdministrador(p);
        Datos.exigir(!uid.equals(p.uid()), "No puedes modificar tu propio rol");
        db.uno("select uid from miembros_empresa where empresa_id=? and uid=? for update", p.empresaId(), uid);
        if (db.cambiar(
                        "update miembros_empresa set rol=? where empresa_id=? and uid=? and rol<>?",
                        c.rol().name(), p.empresaId(),
                        uid,
                        c.rol().name())
                > 0) {
            db.cambiar("delete from asignaciones_obra where uid=? and obra_id in (select id from obras where empresa_id=?)", uid, p.empresaId());
            db.cambiar(
                    "update notificaciones set leida=true,mensaje='Aviso de perfil anterior' where"
                            + " uid=? and obra_id in (select id from obras where empresa_id=?)",
                    uid, p.empresaId());
        }
        return ver(uid, p);
    }

    Map<String, Object> estado(String uid, EstadoUsuario e, Perfil p) {
        verificarAdministrador(p);
        Datos.exigir(!uid.equals(p.uid()), "No puedes desactivar tu propia cuenta");
        db.cambiar("update miembros_empresa set activo=? where empresa_id=? and uid=?", e.activo(), p.empresaId(), uid);
        return ver(uid, p);
    }

    List<Map<String, Object>> asignaciones(long obraId) {
        return db.filas(
                "select p.uid,p.correo,m.rol,m.activo,c.nombre,c.apellido,c.telefono from perfiles_firebase p join asignaciones_obra a on p.uid=a.uid "
                        + "join obras o on o.id=a.obra_id join miembros_empresa m on m.uid=p.uid and m.empresa_id=o.empresa_id left join contactos_equipo c on c.uid=m.uid and c.empresa_id=m.empresa_id where"
                        + " obra_id=?",
                obraId);
    }
}
