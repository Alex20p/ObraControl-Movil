package com.quiroz.obracontrolservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/obras/{obraId}/invitaciones")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
class InvitacionesController {
    private final JdbcClient db;
    private final org.springframework.context.ApplicationEventPublisher eventos;
    private final ActivacionEquipo activacion;
    record Enviar(long id) {}

    record Invitacion(@NotBlank @Email @Size(max=320) String correo,
                      @NotBlank @Pattern(regexp="ALMACENERO|PROPIETARIO") String rolInvitado,
                      @Size(max=100) String nombre, @Size(max=100) String apellido,
                      @Pattern(regexp="[+0-9 ()-]{6,24}") String telefono,
                      @Size(max=50) Set<@NotNull @Positive Long> obras) {}

    @GetMapping
    List<Map<String,Object>> listar(@PathVariable long obraId) {
        return db.sql("SELECT id,correo,rol,vence,nombre,apellido,telefono,envio FROM invitaciones_google WHERE obra_id=? ORDER BY correo")
                .param(obraId).query().listOfRows();
    }

    @PostMapping
    @Transactional
    @ResponseStatus(NO_CONTENT)
    void autorizar(@PathVariable long obraId, @Valid @RequestBody Invitacion datos,
                   @AuthenticationPrincipal Accesos.Perfil admin) {
        guardar(obraId, datos, admin, false);
    }

    @PostMapping("/temporal")
    @Transactional
    Map<String,String> temporal(@PathVariable long obraId, @Valid @RequestBody Invitacion datos,
                                @AuthenticationPrincipal Accesos.Perfil admin) {
        return guardar(obraId, datos, admin, true);
    }

    @PostMapping("/{id}/temporal")
    @Transactional
    Map<String,String> renovar(@PathVariable long obraId,@PathVariable long id,
                               @AuthenticationPrincipal Accesos.Perfil admin) {
        String correo=db.sql("SELECT correo FROM invitaciones_google WHERE empresa_id=? AND obra_id=? AND id=? FOR UPDATE")
                .params(admin.empresaId(),obraId,id).query(String.class).optional()
                .orElseThrow(()->new ResponseStatusException(NOT_FOUND));
        return activacion.emitir(id,correo);
    }

    private Map<String,String> guardar(long obraId, Invitacion datos, Accesos.Perfil admin, boolean temporal) {
        String correo=datos.correo().toLowerCase(Locale.ROOT);
        if(db.sql("SELECT id FROM obras WHERE id=? AND empresa_id=? FOR UPDATE").params(obraId,admin.empresaId()).query(Long.class).optional().isEmpty())
            throw new ResponseStatusException(NOT_FOUND,"Obra inexistente");
        if(db.sql("SELECT p.uid FROM perfiles_firebase p JOIN miembros_empresa m ON p.uid=m.uid WHERE empresa_id=? AND lower(correo)=?").params(admin.empresaId(),correo).query(String.class).optional().isPresent())
            throw new ResponseStatusException(CONFLICT,"Este perfil ya existe. Revisa Usuarios y asigna la obra.");
        db.sql("DELETE FROM invitaciones_google WHERE empresa_id=? AND correo=? AND vence<=CURRENT_TIMESTAMP").params(admin.empresaId(),correo).update();
        try {
            var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
            db.sql("""
                    INSERT INTO invitaciones_google(empresa_id,correo,rol,obra_id,creado_por,vence,nombre,apellido,telefono)
                    VALUES(?,?,?,?,?,?,?,?,?)
                    """).params(admin.empresaId(),correo,datos.rolInvitado(),obraId,admin.uid(),
                            OffsetDateTime.now().plusDays(7),datos.nombre(),datos.apellido(),datos.telefono())
                    .update(key,"id");
            long id = Objects.requireNonNull(key.getKey()).longValue();
            if (datos.obras()!=null) for (long otra : datos.obras()) {
                if (otra==obraId) continue;
                int alta = db.sql("""
                        INSERT INTO obras_invitadas(empresa_id,invitacion_id,obra_id)
                        SELECT empresa_id,?,id FROM obras WHERE empresa_id=? AND id=?
                        """).params(id,admin.empresaId(),otra).update();
                if (alta!=1) throw new ResponseStatusException(FORBIDDEN);
            }
            if (temporal) return activacion.emitir(id,correo);
            eventos.publishEvent(new Enviar(id));
            return Map.of();
        } catch(org.springframework.dao.DuplicateKeyException ex) {
            throw new ResponseStatusException(CONFLICT,"Ya hay una invitación pendiente para este correo.");
        }
    }

    @PostMapping("/{id}/reenviar")
    @Transactional
    @ResponseStatus(NO_CONTENT)
    void reenviar(@PathVariable long obraId,@PathVariable long id) {
        var ahora=OffsetDateTime.now();
        int filas=db.sql("""
                UPDATE invitaciones_google SET vence=?,envio='PENDIENTE'
                WHERE obra_id=? AND id=? AND clave_hash IS NULL AND (intento IS NULL OR intento<?)
                """).params(ahora.plusDays(7),obraId,id,ahora.minusMinutes(1)).update();
        if (filas!=1) throw new ResponseStatusException(CONFLICT,"Actualiza la lista o espera un minuto para reenviar.");
        eventos.publishEvent(new Enviar(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void retirar(@PathVariable long obraId,@PathVariable long id) {
        if(db.sql("DELETE FROM invitaciones_google WHERE id=? AND obra_id=?").params(id,obraId).update()==0)
            throw new ResponseStatusException(NOT_FOUND,"Revisa si la cuenta ya figura en Usuarios.");
    }
}
