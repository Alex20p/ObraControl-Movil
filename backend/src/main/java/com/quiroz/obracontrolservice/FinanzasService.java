package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.Datos.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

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
class FinanzasService {
    private final Datos db;
    private final Avisos avisos;

    enum Categoria {
        MATERIALES,
        MANO_DE_OBRA,
        EQUIPOS,
        TRANSPORTE,
        OTROS
    }

    record Monto(@NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal monto) {}

    record LineaPresupuesto(
            @Positive long partidaId,
            @NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal monto) {}

    record Gasto(
            Long partidaId,
            @NotNull Categoria categoria,
            @Size(max = 150) String proveedor,
            @NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal monto,
            @Size(max = 100) String comprobante,
            @Size(max = 500) String observacion,
            @NotNull LocalDate fecha) {}

    Map<String, Object> presupuesto(long obraId) {
        return db.uno("select * from presupuestos where obra_id=?", obraId);
    }

    Map<String, Object> fijar(long obraId, Monto datos) {
        db.obra(obraId);
        exigir(datos.monto().compareTo(asignado(obraId, 0)) >= 0, "El monto es menor al asignado");
        if (db.cambiar(
                        "update presupuestos set actualizado=? where obra_id=?",
                        datos.monto(),
                        obraId)
                == 0)
            db.cambiar(
                    "insert into presupuestos values(?,?,?)", obraId, datos.monto(), datos.monto());
        return presupuesto(obraId);
    }

    private BigDecimal asignado(long obra, long excluir) {
        return db.numero(
                "select sum(monto) from detalles_presupuesto where obra_id=? and partida_id<>?",
                obra,
                excluir);
    }

    List<Map<String, Object>> detalles(long obraId) {
        return db.filas(
                "select * from detalles_presupuesto where obra_id=? order by partida_id", obraId);
    }

    List<Map<String, Object>> distribuir(long obraId, LineaPresupuesto l) {
        db.obra(obraId);
        db.partida(obraId, l.partidaId());
        exigir(
                asignado(obraId, l.partidaId())
                                .add(l.monto())
                                .compareTo((BigDecimal) presupuesto(obraId).get("actualizado"))
                        <= 0,
                "Excede el presupuesto");
        if (db.cambiar(
                        "update detalles_presupuesto set monto=? where obra_id=? and partida_id=?",
                        l.monto(),
                        obraId,
                        l.partidaId())
                == 0)
            db.cambiar(
                    "insert into detalles_presupuesto values(?,?,?)",
                    obraId,
                    l.partidaId(),
                    l.monto());
        return detalles(obraId);
    }

    List<Map<String, Object>> gastos(long obraId) {
        return db.filas("select * from gastos where obra_id=? order by fecha desc,id desc", obraId);
    }

    Map<String, Object> registrar(long obraId, Gasto g, Perfil p) {
        db.obra(obraId);
        db.partida(obraId, g.partidaId());
        var previo = db.numero("select sum(monto) from gastos where obra_id=?", obraId);
        long id =
                db.insertar(
                        """
insert into gastos(obra_id,partida_id,categoria,proveedor,monto,comprobante,observacion,fecha,responsable)
values(?,?,?,?,?,?,?,?,?)
""",
                        obraId,
                        g.partidaId(),
                        g.categoria().name(),
                        g.proveedor(),
                        g.monto(),
                        g.comprobante(),
                        g.observacion(),
                        g.fecha(),
                        p.uid());
        var limite =
                db.numero("select max(actualizado) from presupuestos where obra_id=?", obraId)
                        .multiply(new BigDecimal("0.9"));
        if (previo.compareTo(limite) < 0 && previo.add(g.monto()).compareTo(limite) >= 0)
            avisos.emitir(obraId, "Se alcanzó el 90% del presupuesto", "PROPIETARIO", null);
        return db.uno("select * from gastos where id=?", id);
    }

    Map<String, Object> resumen(long obraId) {
        var datos =
                db.uno(
                        """
select o.id obra_id,p.inicial,p.actualizado,coalesce(sum(g.monto),0) gastado,
p.actualizado-coalesce(sum(g.monto),0) saldo,
round(100.0*coalesce(sum(g.monto),0)/p.actualizado,2) avance_financiero
from obras o left join presupuestos p on o.id=p.obra_id left join gastos g on o.id=g.obra_id
where o.id=? group by o.id,p.inicial,p.actualizado
""",
                        obraId);
        datos.put(
                "porCategoria",
                db.filas(
                        "select categoria,sum(monto) total from gastos where obra_id=? group by"
                                + " categoria",
                        obraId));
        datos.put(
                "porPartida",
                db.filas(
                        "select partida_id,sum(monto) total from gastos where obra_id=? group by"
                                + " partida_id",
                        obraId));
        return datos;
    }
}
