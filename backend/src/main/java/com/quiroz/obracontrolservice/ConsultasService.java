package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.Datos.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class ConsultasService {
    private final Datos db;
    private final Avisos avisos;

    record Consulta(
            @NotBlank @Size(max = 150) String asunto, @NotBlank @Size(max = 2000) String mensaje) {}

    record Mensaje(@NotBlank @Size(max = 2000) String mensaje) {}

    record Cierre(@NotNull @Pattern(regexp = "CERRADA") String estado) {}

    List<Map<String, Object>> bandeja(Perfil p) {
        return db.filas("""
                SELECT c.id,c.obra_id,o.nombre AS nombre_obra,c.asunto,
                       LEFT(c.mensaje,180) AS mensaje,c.estado,c.fecha
                FROM consultas c JOIN obras o ON o.id=c.obra_id
                WHERE o.empresa_id=?
                ORDER BY c.id DESC
                """, p.empresaId());
    }

    List<Map<String, Object>> listar(long obraId, Perfil p) {
        return db.filas(
                "select * from consultas where obra_id=? and (? or autor=?) order by id desc",
                obraId,
                p.adminEmpresa(),
                p.uid());
    }

    Map<String, Object> ver(long obraId, long id, Perfil p) {
        var fila =
                db.uno(
                        "select * from consultas where obra_id=? and id=? and (? or autor=?)",
                        obraId,
                        id,
                        p.adminEmpresa(),
                        p.uid());
        fila.put(
                "respuestas",
                db.filas("select * from respuestas_consulta where consulta_id=? order by id", id));
        return fila;
    }

    Map<String, Object> crear(long obraId, Consulta c, Perfil p) {
        long id =
                db.insertar(
                        "insert into consultas(obra_id,autor,asunto,mensaje) values(?,?,?,?)",
                        obraId,
                        p.uid(),
                        c.asunto(),
                        c.mensaje());
        avisos.emitir(obraId, "Nueva consulta " + id, null, null);
        return ver(obraId, id, p);
    }

    Map<String, Object> responder(long obraId, long id, Mensaje m, Perfil p) {
        var consulta =
                db.uno(
                        "select autor,estado from consultas where obra_id=? and id=? for update",
                        obraId,
                        id);
        exigir(!"CERRADA".equals(consulta.get("estado")), "Consulta cerrada");
        db.cambiar(
                "insert into respuestas_consulta(consulta_id,autor,mensaje) values(?,?,?)",
                id,
                p.uid(),
                m.mensaje());
        db.cambiar("update consultas set estado='RESPONDIDA' where id=?", id);
        avisos.emitir(obraId, "Consulta respondida " + id, null, (String) consulta.get("autor"));
        return ver(obraId, id, p);
    }

    Map<String, Object> cerrar(long obraId, long id, Cierre cierre, Perfil p) {
        ver(obraId, id, p);
        db.cambiar("update consultas set estado='CERRADA' where id=?", id);
        return ver(obraId, id, p);
    }
}
