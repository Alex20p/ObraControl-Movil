package com.quiroz.obracontrolservice;

import com.quiroz.obracontrolservice.obras.ObraRespuesta;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class Accesos {
    private final JdbcClient db;

    public record Perfil(String uid, String correo, String rol, long empresaId) implements java.security.Principal {
        @Override
        public String getName() {
            return uid == null ? "jefatura" : uid;
        }

        public boolean adminEmpresa() {
            return "ADMINISTRADOR".equals(rol) || "JEFATURA".equals(rol);
        }
    }

    public record Empresa(long id, String nombre, String rol) {}

    public List<Empresa> empresas(Perfil p) {
        return db.sql("""
                SELECT e.id,e.nombre,m.rol FROM miembros_empresa m JOIN empresas e ON e.id=m.empresa_id
                WHERE m.uid=? AND m.activo AND e.activo ORDER BY e.id
                """).param(p.uid()).query(Empresa.class).list();
    }

    public Perfil buscar(String uid, Long empresa) {
        String sql = """
                SELECT p.uid,p.correo,m.rol,m.empresa_id FROM perfiles_firebase p
                JOIN miembros_empresa m ON m.uid=p.uid JOIN empresas e ON e.id=m.empresa_id
                WHERE p.uid=? AND m.activo AND e.activo
                """;
        var query = empresa == null
                ? db.sql(sql + " ORDER BY e.id LIMIT 1").param(uid)
                : db.sql(sql + " AND e.id=?").params(uid, empresa);
        return query.query(Perfil.class).optional().orElse(null);
    }

    record Pendiente(long id,long obraId,String rol,long empresaId) {}

    @org.springframework.transaction.annotation.Transactional
    public Perfil aceptarInvitaciones(String uid, String email, Long empresa, boolean google) {
        return aceptar(uid,email,empresa,google,null);
    }

    Perfil aceptar(String uid, String email, Long empresa, boolean google, Long soloInvitacion) {
        String correo = email.toLowerCase(java.util.Locale.ROOT);
        var altas = !google ? List.<Long>of() : db.sql("""
                SELECT empresa_id FROM altas_empresa WHERE correo=? AND vence>CURRENT_TIMESTAMP
                ORDER BY empresa_id FOR UPDATE
                """).param(correo).query(Long.class).list();
        var pendientes = db.sql("""
                SELECT id,obra_id,rol,empresa_id FROM invitaciones_google
                WHERE correo=? AND vence>CURRENT_TIMESTAMP AND (id=? OR ?=0) ORDER BY empresa_id FOR UPDATE
                """).params(correo,soloInvitacion==null?0L:soloInvitacion,soloInvitacion==null?0L:soloInvitacion).query(Pendiente.class).list();
        if (altas.isEmpty() && pendientes.isEmpty()) return buscar(uid, empresa);
        var cuentas = db.sql("SELECT uid FROM perfiles_firebase WHERE uid=? OR lower(correo)=? FOR UPDATE")
                .params(uid,correo).query(String.class).list();
        if (cuentas.isEmpty()) {
            db.sql("INSERT INTO perfiles_firebase(uid,correo) VALUES(?,?)").params(uid,correo).update();
        } else if (cuentas.size()!=1 || !db.sql("SELECT uid FROM perfiles_firebase WHERE uid=? AND lower(correo)=?")
                .params(uid,correo).query(String.class).optional().isPresent()) {
            return buscar(uid, empresa);
        }
        for (long id : altas) {
            db.sql("""
                    INSERT INTO miembros_empresa(empresa_id,uid,rol)
                    SELECT ?,?,'ADMINISTRADOR' WHERE NOT EXISTS
                    (SELECT 1 FROM miembros_empresa WHERE empresa_id=?)
                    """).params(id,uid,id).update();
            db.sql("DELETE FROM altas_empresa WHERE empresa_id=?").param(id).update();
        }
        for (var inv : pendientes) {
            int nuevos = db.sql("""
                    INSERT INTO miembros_empresa(empresa_id,uid,rol)
                    SELECT ?,?,? WHERE NOT EXISTS
                    (SELECT 1 FROM miembros_empresa WHERE empresa_id=? AND uid=?)
                    """).params(inv.empresaId(),uid,inv.rol(),inv.empresaId(),uid).update();
            if (nuevos == 1) {
                db.sql("INSERT INTO asignaciones_obra(obra_id,uid) VALUES(?,?)").params(inv.obraId(),uid).update();
                db.sql("""
                        INSERT INTO asignaciones_obra(obra_id,uid)
                        SELECT obra_id,? FROM obras_invitadas WHERE invitacion_id=? AND empresa_id=?
                        """).params(uid,inv.id(),inv.empresaId()).update();
                db.sql("""
                        INSERT INTO contactos_equipo(empresa_id,uid,nombre,apellido,telefono)
                        SELECT empresa_id,?,nombre,apellido,telefono FROM invitaciones_google WHERE id=?
                        """).params(uid,inv.id()).update();
            }
            db.sql("DELETE FROM invitaciones_google WHERE id=?").param(inv.id()).update();
        }
        return buscar(uid, empresa);
    }

    private static final String VISIBLES = """
            FROM obras o WHERE o.empresa_id=? AND (? OR EXISTS
            (SELECT 1 FROM asignaciones_obra a WHERE a.uid=? AND a.obra_id=o.id))
            """;

    public boolean puedeVer(Perfil perfil, long obraId) {
        return db.sql("SELECT 1 " + VISIBLES + " AND o.id=?")
                .params(perfil.empresaId(), perfil.adminEmpresa(), perfil.uid(), obraId)
                .query(Integer.class).optional().isPresent();
    }

    public List<ObraRespuesta> obras(Perfil perfil) {
        return db.sql("SELECT o.* " + VISIBLES + " ORDER BY o.nombre,o.id")
                .params(perfil.empresaId(), perfil.adminEmpresa(), perfil.uid())
                .query(ObraRespuesta.class).list();
    }
}
