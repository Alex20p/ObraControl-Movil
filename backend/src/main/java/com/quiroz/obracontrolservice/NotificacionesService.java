package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class NotificacionesService {
    private final Datos db;

    record Dispositivo(@NotBlank @Size(max = 2000) String token) {}

    Map<String, Object> registrar(Dispositivo d, Perfil p) {
        var registrados =
                db.filas("select id,uid from dispositivos_fcm where token=? for update", d.token());
        if (!registrados.isEmpty()) {
            var anterior = registrados.getFirst();
            if (p.uid().equals(anterior.get("uid"))) return Map.of("id", anterior.get("id"));
            db.cambiar("delete from dispositivos_fcm where id=?", anterior.get("id"));
        }
        return Map.of(
                "id",
                db.insertar(
                        "insert into dispositivos_fcm(uid,token) values(?,?)", p.uid(), d.token()));
    }

    void eliminar(long id, Perfil p) {
        db.cambiar("delete from dispositivos_fcm where uid=? and id=?", p.uid(), id);
    }

    List<Map<String, Object>> listar(Perfil p, boolean todas) {
        return db.filas(
                """
select id,obra_id,mensaje,fecha,leida from notificaciones
where uid=? and obra_id in (select id from obras where empresa_id=?) and (? or not leida) and (? or obra_id in (select obra_id from asignaciones_obra where uid=?))
order by id desc
""",
                p.uid(), p.empresaId(),
                todas,
                p.adminEmpresa(),
                p.uid());
    }

    private static final String MARCAR = """
            update notificaciones set leida=true where uid=?
            and obra_id in (select id from obras where empresa_id=?)
            and (? or obra_id in (select obra_id from asignaciones_obra where uid=?))
            """;

    void leer(long id, Perfil p) {
        if (db.cambiar(MARCAR + " and id=?", p.uid(), p.empresaId(), p.adminEmpresa(), p.uid(), id)
                == 0) throw new ResponseStatusException(NOT_FOUND);
    }

    void leerTodas(Perfil p) {
        db.cambiar(MARCAR, p.uid(), p.empresaId(), p.adminEmpresa(), p.uid());
    }
}
