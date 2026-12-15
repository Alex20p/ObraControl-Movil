package com.quiroz.obracontrolservice.inventario;

import static com.quiroz.obracontrolservice.Datos.exigir;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.*;
import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class SolicitudesService {
    private final Datos db;
    private final InventarioService inventario;
    private final Avisos avisos;

    enum Prioridad {
        BAJA,
        MEDIA,
        ALTA,
        URGENTE
    }

    record Linea(
            @Positive long materialId,
            @NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal cantidad) {}

    record Pedido(
            @NotBlank @Size(max = 150) String partida,
            @NotBlank @Size(max = 150) String zona,
            @NotNull Prioridad prioridad,
            @Size(max = 500) String observacion,
            @NotEmpty @Size(max = 100) List<@NotNull @Valid Linea> detalles) {}

    record Entrega(
            @NotNull UUID solicitudId,
            @Positive long materialId,
            @NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal cantidad) {}

    List<Map<String, Object>> lista(long obraId) {
        var filas =
                db.filas(
                        "select * from solicitudes_materiales where obra_id=? order by id desc",
                        obraId);
        filas.forEach(p -> p.put("codigo", "SOL-" + p.get("id")));
        return filas;
    }

    Map<String, Object> detalle(long obraId, long id) {
        var p = db.uno("select * from solicitudes_materiales where obra_id=? and id=?", obraId, id);
        p.put("codigo", "SOL-" + id);
        p.put(
                "detalles",
                db.filas(
                        "select material_id,cantidad,atendida,cantidad-atendida pendiente from"
                                + " detalles_solicitud where pedido_id=?",
                        id));
        p.put(
                "entregas",
                db.filas(
                        "select operacion,movimiento_id,material_id from entregas_solicitud where"
                                + " pedido_id=?",
                        id));
        return p;
    }

    Map<String, Object> crear(long obraId, Pedido p, Perfil usuario) {
        db.obra(obraId);
        long id =
                db.insertar(
                        """
insert into solicitudes_materiales(obra_id,solicitante,partida,zona,prioridad,observacion)
values(?,?,?,?,?,?)
""",
                        obraId,
                        usuario.uid(),
                        p.partida().strip(),
                        p.zona().strip(),
                        p.prioridad().name(),
                        p.observacion());
        for (var linea : p.detalles()) {
            exigir(
                    inventario.material(obraId, linea.materialId(), false).activo(),
                    "Material inactivo");
            db.cambiar(
                    "insert into detalles_solicitud(pedido_id,material_id,cantidad) values(?,?,?)",
                    id,
                    linea.materialId(),
                    linea.cantidad());
        }
        avisos.emitir(obraId, "Nueva solicitud SOL-" + id, "ALMACENERO", null);
        return detalle(obraId, id);
    }

    private Map<String, Object> bloquear(long obra, long id) {
        return db.uno(
                "select * from solicitudes_materiales where obra_id=? and id=? for update",
                obra,
                id);
    }

    Map<String, Object> atender(long obraId, long id, Entrega e, Perfil u) {
        var p = bloquear(obraId, id);
        var previa =
                db.filas(
                        """
select m.cantidad,m.registrado_por from entregas_solicitud e join movimientos m on m.id=e.movimiento_id
where e.pedido_id=? and e.material_id=? and e.operacion=?
""",
                        id,
                        e.materialId(),
                        e.solicitudId());
        if (!previa.isEmpty()) {
            var m = previa.getFirst();
            exigir(
                    u.uid().equals(m.get("registradoPor"))
                            && e.cantidad().compareTo((BigDecimal) m.get("cantidad")) == 0,
                    "Reintento incompatible");
            return detalle(obraId, id);
        }
        exigir(Set.of("PENDIENTE", "PARCIAL").contains(p.get("estado")), "Solicitud cerrada");
        exigir(
                db.cambiar(
                                """
                                update detalles_solicitud set atendida=atendida+?
                                where pedido_id=? and material_id=? and atendida+?<=cantidad
                                """,
                                e.cantidad(),
                                id,
                                e.materialId(),
                                e.cantidad())
                        == 1,
                "Material o cantidad pendiente inválidos");
        var datos =
                new MovimientoDatos(
                        e.solicitudId(),
                        e.materialId(),
                        MovimientoDatos.Tipo.SALIDA,
                        e.cantidad(),
                        (String) p.get("partida"),
                        (String) p.get("zona"),
                        "SOL-" + id,
                        null,
                        null);
        var salida = inventario.registrar(obraId, datos, u.uid());
        exigir(salida.nuevo(), "La operación ya corresponde a otro movimiento");
        db.cambiar(
                "insert into entregas_solicitud(operacion,pedido_id,material_id,movimiento_id)"
                        + " values(?,?,?,?)",
                e.solicitudId(),
                id,
                e.materialId(),
                salida.movimiento().id());
        boolean completo =
                db.numero(
                                        "select count(*) from detalles_solicitud where pedido_id=?"
                                                + " and atendida<cantidad",
                                        id)
                                .signum()
                        == 0;
        return estado(obraId, id, completo ? "ATENDIDA" : "PARCIAL");
    }

    Map<String, Object> rechazar(long obraId, long id) {
        exigir(
                "PENDIENTE".equals(bloquear(obraId, id).get("estado")),
                "Solo se rechazan solicitudes pendientes");
        return estado(obraId, id, "RECHAZADA");
    }

    Map<String, Object> cancelar(long obraId, long id) {
        exigir(
                Set.of("PENDIENTE", "PARCIAL").contains(bloquear(obraId, id).get("estado")),
                "Solicitud cerrada");
        return estado(obraId, id, "CANCELADA");
    }

    private Map<String, Object> estado(long obra, long id, String estado) {
        db.cambiar("update solicitudes_materiales set estado=? where id=?", estado, id);
        avisos.emitir(obra, "SOL-" + id + " " + estado, "ALMACENERO", null);
        return detalle(obra, id);
    }
}
