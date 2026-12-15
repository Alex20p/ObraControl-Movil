package com.quiroz.obracontrolservice;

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
@Transactional(readOnly = true)
class DashboardService {
    private final Datos db;
    private final Accesos accesos;
    private final FinanzasService finanzas;
    private final AvancesService avances;

    List<Map<String, Object>> auditoria(int pagina, Perfil p) {
        return db.filas(
                "select * from auditoria where empresa_id=? order by id desc limit 100 offset ?", p.empresaId(), 100L * pagina);
    }

    Map<String, Object> general(Perfil p) {
        var obras = accesos.obras(p);
        return Map.of(
                "totalObras",
                obras.size(),
                "activas",
                obras.stream().filter(o -> "EN_EJECUCION".equals(o.estado())).count(),
                "obras",
                obras.stream().map(o -> panel(o.id(), p)).toList());
    }

    Map<String, Object> panel(long obraId, Perfil p) {
        var d = db.uno("select id,nombre,estado from obras where id=?", obraId);
        if (!"PROPIETARIO".equals(p.rol())) {
            var stock =
                    db.uno(
                            """
select count(*) materiales,count(case when stock_actual=0 then 1 end) agotados,
count(case when stock_actual>0 then 1 end) disponibles,
count(case when stock_actual>0 and stock_actual<=stock_minimo then 1 end) bajos,
coalesce(sum(stock_actual*costo_unitario),0) valorizado
from materiales where obra_id=? and activo
""",
                            obraId);
            if (!p.adminEmpresa()) stock.remove("valorizado");
            d.put("inventario", stock);
            d.put(
                    "solicitudesPendientes",
                    db.numero(
                            "select count(*) from solicitudes_materiales where obra_id=? and estado"
                                    + " in ('PENDIENTE','PARCIAL')",
                            obraId));
            var hoy = LocalDate.now(Datos.LIMA).atStartOfDay(Datos.LIMA).toOffsetDateTime();
            d.put(
                    "movimientosHoy",
                    db.filas(
                            """
select m.tipo,count(*) operaciones from movimientos m join materiales a on m.material_id=a.id
where a.obra_id=? and m.fecha>=? group by m.tipo
""",
                            obraId,
                            hoy));
            d.put(
                    "ultimosMovimientos",
                    db.filas(
                            """
select m.* from movimientos m join materiales a on m.material_id=a.id where a.obra_id=? order by m.id desc limit 5
""",
                            obraId));
        }
        if (!"ALMACENERO".equals(p.rol())) {
            d.put("finanzas", finanzas.resumen(obraId));
            d.put("avance", avances.resumen(obraId));
            d.put(
                    "actividades",
                    db.filas(
                            "select nombre,ejecutado,fin from cronogramas where obra_id=? order by"
                                    + " id desc limit 5",
                            obraId));
            d.put(
                    "evidencias",
                    db.filas(
                            "select id,descripcion,fecha from evidencias where obra_id=? and activo"
                                    + " and (visible or ?) order by id desc limit 5",
                            obraId,
                            p.adminEmpresa()));
            d.put(
                    "consultasPendientes",
                    db.numero(
                            "select count(*) from consultas where obra_id=? and estado='PENDIENTE'"
                                    + " and (? or autor=?)",
                            obraId,
                            p.adminEmpresa(),
                            p.getName()));
        }
        if (p.uid() != null)
            d.put(
                    "alertas",
                    db.numero(
                            "select count(*) from notificaciones where uid=? and obra_id=? and not"
                                    + " leida",
                            p.uid(),
                            obraId));
        return d;
    }
}
