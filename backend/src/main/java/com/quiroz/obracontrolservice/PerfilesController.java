package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;
import com.quiroz.obracontrolservice.obras.ObraRespuesta;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

@RestController
@RequiredArgsConstructor
class PerfilesController {
    private final Accesos accesos;
    private final JdbcClient db;

    record PerfilSesion(String uid, String correo, String rol, List<ObraRespuesta> obras,
                        long empresaId, List<Accesos.Empresa> empresas, Contacto contacto) {}

    record Contacto(@NotBlank @Size(max=100) String nombre,
                    @NotBlank @Size(max=100) String apellido,
                    @Pattern(regexp="[+]?(?:[0-9][ ()-]*){6,15}") @Size(max=24) String telefono) {}

    record Alta(@NotBlank @Size(max=150) String constructora,
                @NotBlank @Size(max=100) String nombre, @NotBlank @Size(max=100) String apellido) {}

    @PostMapping("/api/auth/constructora")
    @PreAuthorize("hasRole('REGISTRO')")
    @Transactional
    @ResponseStatus(CREATED)
    void alta(@AuthenticationPrincipal Perfil actor, @Valid @RequestBody Alta datos) {
        String correo = actor.correo().strip().toLowerCase(java.util.Locale.ROOT);
        // Solo un alta inicial. Ni el rol ni la empresa proceden del dispositivo.
        if (!db.sql("SELECT uid FROM perfiles_firebase WHERE uid=? OR lower(correo)=?")
                .params(actor.uid(),correo).query(String.class).list().isEmpty())
            throw new ResponseStatusException(CONFLICT, "Cuenta ya registrada");
        // La unicidad de uid y correo protege también frente a dos envíos simultáneos.
        db.sql("INSERT INTO perfiles_firebase(uid,correo) VALUES (?,?)").params(actor.uid(),correo).update();
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        db.sql("INSERT INTO empresas(nombre) VALUES (?)").param(datos.constructora().strip()).update(key, "id");
        long id = java.util.Objects.requireNonNull(key.getKey()).longValue();
        db.sql("INSERT INTO miembros_empresa(empresa_id,uid,rol) VALUES (?,?,'ADMINISTRADOR')")
                .params(id,actor.uid()).update();
        db.sql("INSERT INTO contactos_equipo(empresa_id,uid,nombre,apellido) VALUES (?,?,?,?)")
                .params(id,actor.uid(),datos.nombre().strip(),datos.apellido().strip()).update();
    }

    @PutMapping("/api/auth/me")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','ALMACENERO','PROPIETARIO')")
    @Transactional
    @ResponseStatus(NO_CONTENT)
    void editar(@AuthenticationPrincipal Perfil actor, @RequestBody java.util.Map<String,String> datos) {
        if (!datos.keySet().equals(java.util.Set.of("telefono")))
            throw new ResponseStatusException(BAD_REQUEST, "Solo puedes editar el teléfono");
        String telefono=datos.get("telefono");
        if (telefono != null && (telefono.length()>24 || !telefono.matches("[+]?(?:[0-9][ ()-]*){6,15}")))
            throw new ResponseStatusException(BAD_REQUEST, "Teléfono inválido");
        db.sql("SELECT uid FROM miembros_empresa WHERE empresa_id=? AND uid=? AND activo FOR UPDATE")
                .params(actor.empresaId(),actor.uid()).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(FORBIDDEN));
        int filas=db.sql("UPDATE contactos_equipo SET telefono=? WHERE empresa_id=? AND uid=?")
                .params(telefono,actor.empresaId(),actor.uid()).update();
        if (filas==0)
            db.sql("INSERT INTO contactos_equipo(telefono,empresa_id,uid) VALUES (?,?,?)")
                .params(telefono,actor.empresaId(),actor.uid()).update();
    }

    @GetMapping("/api/auth/me")
    ResponseEntity<PerfilSesion> actual(@AuthenticationPrincipal Perfil perfil) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        new PerfilSesion(
                                perfil.uid(),
                                perfil.correo(),
                                perfil.rol(),
                                accesos.obras(perfil), perfil.empresaId(), accesos.empresas(perfil),
                                db.sql("SELECT nombre,apellido,telefono FROM contactos_equipo WHERE empresa_id=? AND uid=?")
                                  .params(perfil.empresaId(),perfil.uid()).query(Contacto.class).optional().orElse(null)));
    }

    @PutMapping("/api/empresa/nombre")
    @PreAuthorize("denyAll()")
    void renombrar() {
        throw new ResponseStatusException(FORBIDDEN, "El nombre de la constructora es fijo");
    }

    @GetMapping("/api/usuarios")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    List<java.util.Map<String, Object>> usuarios(@AuthenticationPrincipal Perfil actor) {
        return db.sql("SELECT p.uid,p.correo,m.rol,m.activo,c.nombre,c.apellido,c.telefono FROM perfiles_firebase p JOIN miembros_empresa m ON p.uid=m.uid LEFT JOIN contactos_equipo c ON c.uid=m.uid AND c.empresa_id=m.empresa_id WHERE m.empresa_id=? ORDER BY correo").param(actor.empresaId())
                .query()
                .listOfRows();
    }

    @PutMapping("/api/obras/{obraId}/asignaciones/{uid}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(NO_CONTENT)
    @Transactional
    void asignar(@PathVariable long obraId, @PathVariable String uid, @AuthenticationPrincipal Perfil actor) {
        var perfil = accesos.buscar(uid, actor.empresaId());
        if (perfil == null
                || db.sql("SELECT id FROM obras WHERE id=? FOR UPDATE")
                        .param(obraId)
                        .query(Long.class)
                        .optional()
                        .isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "Obra o usuario inexistente");
        }
        if (perfil.adminEmpresa())
            throw new ResponseStatusException(CONFLICT, "El administrador ya tiene acceso");
        if (!accesos.puedeVer(perfil, obraId)) {
            db.sql("INSERT INTO asignaciones_obra(obra_id,uid) VALUES (?,?)")
                    .params(obraId, uid)
                    .update();
        }
    }

    @DeleteMapping("/api/obras/{obraId}/asignaciones/{uid}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @ResponseStatus(NO_CONTENT)
    void quitar(@PathVariable long obraId, @PathVariable String uid,
                @AuthenticationPrincipal Perfil actor) {
        if (uid.equals(actor.uid()))
            throw new ResponseStatusException(CONFLICT, "No puedes retirarte de tu propia obra");
        db.sql("DELETE FROM asignaciones_obra WHERE obra_id=? AND uid=?")
                .params(obraId, uid)
                .update();
    }
}
