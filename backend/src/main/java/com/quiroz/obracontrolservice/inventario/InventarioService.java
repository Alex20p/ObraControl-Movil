package com.quiroz.obracontrolservice.inventario;

import static com.quiroz.obracontrolservice.inventario.MovimientoDatos.Tipo.*;

import static org.springframework.http.HttpStatus.*;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class InventarioService {
    private final JdbcClient db;
    private final com.quiroz.obracontrolservice.Avisos avisos;
    private static final String MATERIAL = "SELECT * FROM materiales WHERE obra_id=:obra";
    private static final String MOVIMIENTO =
            """
            SELECT m.* FROM movimientos m JOIN materiales a ON a.id=m.material_id
            WHERE a.obra_id=:obra
            """;

    List<Material> materiales(long obra) {
        verificarObra(obra);
        return db.sql(MATERIAL + " ORDER BY nombre,id")
                .param("obra", obra)
                .query(Material.class)
                .list();
    }

    Material material(long obra, long id, boolean bloquear) {
        return db.sql(MATERIAL + " AND id=:id" + (bloquear ? " FOR UPDATE" : ""))
                .param("obra", obra)
                .param("id", id)
                .query(Material.class)
                .optional()
                .orElseThrow(
                        () ->
                                new ResponseStatusException(
                                        NOT_FOUND, "El material no existe en esta obra."));
    }

    private void verificarObra(long obra) {
        if (db.sql("SELECT id FROM obras WHERE id=?")
                .param(obra)
                .query(Long.class)
                .optional()
                .isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "La obra no existe.");
        }
    }

    @Transactional
    Material guardarMaterial(long obra, Long id, MaterialDatos datos) {
        verificarObra(obra);
        if (datos.stockObjetivo().compareTo(datos.stockMinimo()) <= 0) {
            throw new ResponseStatusException(
                    BAD_REQUEST, "El objetivo debe superar al stock mínimo.");
        }
        String unidad = datos.unidad().strip();
        if (id != null) {
            Material anterior = material(obra, id, true);
            if (!unidad.equals(anterior.unidad())
                    && !db.sql("SELECT id FROM movimientos WHERE material_id=? LIMIT 1")
                            .param(id)
                            .query(Long.class)
                            .list()
                            .isEmpty()) {
                throw new ResponseStatusException(
                        CONFLICT, "La unidad ya está en uso en el kardex.");
            }
        }
        if (datos.categoriaId() != null)
            db.sql(
                            "select id from catalogos_obra where obra_id=? and id=? and"
                                    + " tipo='categorias' and activo")
                    .params(obra, datos.categoriaId())
                    .query(Long.class)
                    .optional()
                    .orElseThrow(
                            () -> new ResponseStatusException(NOT_FOUND, "Categoría inválida"));
        String sql =
                id == null
                        ? """
INSERT INTO materiales(obra_id,codigo,nombre,unidad,ubicacion,costo_unitario,stock_minimo,stock_objetivo)
VALUES(:obra,:codigo,:nombre,:unidad,:ubicacion,:precio,:minimo,:objetivo)
"""
                        : """
UPDATE materiales SET codigo=:codigo,nombre=:nombre,unidad=:unidad,ubicacion=:ubicacion,
    costo_unitario=:precio,stock_minimo=:minimo,stock_objetivo=:objetivo WHERE id=:id AND obra_id=:obra
""";
        var query =
                db.sql(sql)
                        .param("obra", obra)
                        .param("codigo", datos.codigo().strip().toUpperCase(Locale.ROOT))
                        .param("nombre", datos.nombre().strip())
                        .param("unidad", unidad)
                        .param("ubicacion", datos.ubicacion().strip())
                        .param("precio", datos.costoUnitario())
                        .param("minimo", datos.stockMinimo())
                        .param("objetivo", datos.stockObjetivo());
        if (id == null) {
            var key = new GeneratedKeyHolder();
            query.update(key, "id");
            id = Objects.requireNonNull(key.getKey()).longValue();
        } else {
            query.param("id", id).update();
        }
        db.sql("update materiales set descripcion=?,categoria_id=? where obra_id=? and id=?")
                .params(datos.descripcion(), datos.categoriaId(), obra, id)
                .update();
        return material(obra, id, false);
    }

    List<Movimiento> movimientos(long obra, InventarioController.Filtro f) {
        verificarObra(obra);
        var params = new java.util.HashMap<String, Object>();
        params.put("obra", obra);
        var sql = new StringBuilder(MOVIMIENTO);
        if (f.materialId() != null) {
            material(obra, f.materialId(), false);
            params.put("material_id", f.materialId());
        }
        if (f.tipo() != null) params.put("tipo", f.tipo().name());
        if (f.responsable() != null) params.put("registrado_por", f.responsable());
        if (f.partida() != null) params.put("partida", f.partida());
        if (f.zona() != null) params.put("zona", f.zona());
        for (String col : params.keySet())
            if (!col.equals("obra")) sql.append(" AND m." + col + "=:" + col);
        var lima = com.quiroz.obracontrolservice.Datos.LIMA;
        if (f.desde() != null) {
            sql.append(" AND m.fecha>=:desde");
            params.put("desde", f.desde().atStartOfDay(lima).toOffsetDateTime());
        }
        if (f.hasta() != null) {
            sql.append(" AND m.fecha<:fin");
            params.put("fin", f.hasta().plusDays(1).atStartOfDay(lima).toOffsetDateTime());
        }
        sql.append(" ORDER BY m.id DESC");
        if (f.pagina() != null || f.limite() != null) {
            long limite = Objects.requireNonNullElse(f.limite(), 50);
            sql.append(" LIMIT :limite OFFSET :salto");
            params.put("limite", limite);
            params.put("salto", limite * Objects.requireNonNullElse(f.pagina(), 0));
        }
        return db.sql(sql.toString()).params(params).query(Movimiento.class).list();
    }

    Movimiento movimiento(long obra, long id) {
        return db.sql(MOVIMIENTO + " AND m.id=:id")
                .param("obra", obra)
                .param("id", id)
                .query(Movimiento.class)
                .optional()
                .orElseThrow(
                        () ->
                                new ResponseStatusException(
                                        NOT_FOUND, "El movimiento no existe en esta obra."));
    }

    record Registro(Movimiento movimiento, boolean nuevo) {}

    @Transactional
    Registro registrar(long obra, MovimientoDatos datos, String usuario) {
        // El bloqueo serializa salidas, devoluciones y reintentos sobre un mismo material.
        Material mat = material(obra, datos.materialId(), true);
        BigDecimal cantidad = datos.cantidad();
        var tipo = datos.tipo();
        String partida = limpiar(datos.partida());
        String zona = limpiar(datos.zona());
        String nota = Objects.requireNonNullElse(limpiar(datos.observacion()), "");
        validarCampos(datos, partida, zona, nota);

        var existente =
                db.sql("SELECT * FROM movimientos WHERE material_id=? AND solicitud_id=?")
                        .params(mat.id(), datos.solicitudId())
                        .query(Movimiento.class)
                        .optional();
        if (existente.isPresent()) {
            Movimiento previo = existente.get();
            if (!usuario.equals(previo.registradoPor())
                    || previo.tipo() != tipo
                    || previo.cantidad().compareTo(cantidad) != 0
                    || !Objects.equals(previo.salidaId(), datos.salidaId())
                    || !previo.observacion().equals(nota)
                    || (tipo == SALIDA
                            && (!previo.partida().equals(partida) || !previo.zona().equals(zona)))
                    || (tipo == CONTEO
                            && previo.saldoAnterior().compareTo(datos.saldoEsperado()) != 0)) {
                throw new ResponseStatusException(
                        CONFLICT, "El identificador ya corresponde a otra operación.");
            }
            return new Registro(previo, false);
        }

        if (!mat.activo()) throw new ResponseStatusException(CONFLICT, "Material inactivo");
        BigDecimal precio = mat.costoUnitario();
        if (tipo == DEVOLUCION) {
            Movimiento salida = movimiento(obra, datos.salidaId());
            if (salida.tipo() != SALIDA || salida.materialId() != mat.id()) {
                throw new ResponseStatusException(
                        BAD_REQUEST, "Selecciona una salida de este material.");
            }
            BigDecimal devuelto =
                    db.sql("SELECT COALESCE(SUM(cantidad),0) FROM movimientos WHERE salida_id=?")
                            .param(salida.id())
                            .query(BigDecimal.class)
                            .single();
            if (cantidad.compareTo(salida.cantidad().subtract(devuelto)) > 0) {
                throw new ResponseStatusException(
                        CONFLICT, "La devolución supera la cantidad pendiente.");
            }
            partida = salida.partida();
            zona = salida.zona();
            precio = salida.costoUnitario();
        }
        if (tipo == CONTEO && mat.stockActual().compareTo(datos.saldoEsperado()) != 0) {
            throw new ResponseStatusException(
                    CONFLICT, "El saldo cambió. Revisa el conteo antes de confirmarlo.");
        }
        BigDecimal saldo =
                switch (tipo) {
                    case INGRESO, DEVOLUCION -> mat.stockActual().add(cantidad);
                    case SALIDA, MERMA -> mat.stockActual().subtract(cantidad);
                    case CONTEO -> cantidad;
                };
        if (saldo.signum() < 0) throw new ResponseStatusException(CONFLICT, "Stock insuficiente.");
        if (saldo.compareTo(new BigDecimal("1000000000000")) >= 0)
            throw new ResponseStatusException(
                    BAD_REQUEST, "El saldo supera la capacidad del inventario.");
        if (tipo == CONTEO && saldo.compareTo(mat.stockActual()) != 0 && nota.isEmpty())
            throw new ResponseStatusException(BAD_REQUEST, "Describe el motivo de la diferencia.");

        var key = new GeneratedKeyHolder();
        db.sql(
                        """
INSERT INTO movimientos(material_id,solicitud_id,tipo,cantidad,saldo_anterior,saldo_posterior,
    costo_unitario,partida,zona,observacion,salida_id,registrado_por)
VALUES(:material,:solicitud,:tipo,:cantidad,:anterior,:posterior,:precio,:partida,:zona,:nota,:origen,:usuario)
""")
                .param("material", mat.id())
                .param("solicitud", datos.solicitudId())
                .param("tipo", tipo.name())
                .param("cantidad", cantidad)
                .param("anterior", mat.stockActual())
                .param("posterior", saldo)
                .param("precio", precio)
                .param("partida", partida)
                .param("zona", zona)
                .param("nota", nota)
                .param("origen", datos.salidaId())
                .param("usuario", usuario)
                .update(key, "id");
        db.sql("UPDATE materiales SET stock_actual=? WHERE id=?").params(saldo, mat.id()).update();
        if (saldo.signum() == 0 && mat.stockActual().signum() > 0)
            avisos.emitir(obra, "Agotado: " + mat.nombre(), "ALMACENERO", null);
        else if (saldo.signum() > 0
                && saldo.compareTo(mat.stockMinimo()) <= 0
                && mat.stockActual().compareTo(mat.stockMinimo()) > 0)
            avisos.emitir(obra, "Stock bajo: " + mat.nombre(), "ALMACENERO", null);
        return new Registro(
                movimiento(obra, Objects.requireNonNull(key.getKey()).longValue()), true);
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static void validarCampos(
            MovimientoDatos datos, String partida, String zona, String nota) {
        var tipo = datos.tipo();
        if (tipo != CONTEO && datos.cantidad().signum() <= 0)
            throw new ResponseStatusException(BAD_REQUEST, "La cantidad debe ser positiva.");
        if (tipo == SALIDA && (partida == null || zona == null))
            throw new ResponseStatusException(BAD_REQUEST, "La salida requiere partida y zona.");
        if (tipo != SALIDA && (partida != null || zona != null))
            throw new ResponseStatusException(
                    BAD_REQUEST, "La partida y la zona se indican en la salida.");
        if ((tipo == DEVOLUCION) != (datos.salidaId() != null))
            throw new ResponseStatusException(
                    BAD_REQUEST, "Solo una devolución debe indicar salidaId.");
        if ((tipo == CONTEO) != (datos.saldoEsperado() != null))
            throw new ResponseStatusException(
                    BAD_REQUEST, "Solo un conteo debe indicar saldoEsperado.");
        if (tipo == MERMA && nota.isEmpty())
            throw new ResponseStatusException(BAD_REQUEST, "Describe el motivo de la merma.");
    }
}
