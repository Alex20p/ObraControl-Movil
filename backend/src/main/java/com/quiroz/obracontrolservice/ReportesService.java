package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ReportesService {
    private final Datos db;
    private final DashboardService dashboard;

    enum Informe {
        INVENTARIO,
        KARDEX,
        INGRESOS,
        SALIDAS,
        MERMAS,
        DEVOLUCIONES,
        SOLICITUDES,
        VALORIZACION,
        PRESUPUESTO,
        GASTOS,
        AVANCES,
        RESUMEN
    }

    enum Formato {
        pdf,
        xlsx
    }

    ResponseEntity<byte[]> generar(
            long obraId,
            Informe tipo,
            Formato formato,
            LocalDate desde,
            LocalDate hasta,
            Long materialId,
            String partida,
            Perfil p)
            throws IOException {
        if (!p.adminEmpresa()
                && (("ALMACENERO".equals(p.rol())
                                && Set.of(
                                                Informe.VALORIZACION,
                                                Informe.PRESUPUESTO,
                                                Informe.GASTOS,
                                                Informe.AVANCES)
                                        .contains(tipo))
                        || ("PROPIETARIO".equals(p.rol()) && tipo == Informe.SOLICITUDES)))
            throw new ResponseStatusException(FORBIDDEN);
        var obra = db.uno("select nombre from obras where id=?", obraId);
        List<Map<String, Object>> filas =
                switch (tipo) {
                    case INVENTARIO, VALORIZACION ->
                            db.filas(
                                    """
select id,codigo,nombre,stock_actual,unidad,stock_minimo,stock_actual*costo_unitario valor
from materiales where obra_id=? and activo order by nombre
""",
                                    obraId);
                    case PRESUPUESTO ->
                            db.filas(
                                    "select inicial,actualizado from presupuestos where obra_id=?",
                                    obraId);
                    case GASTOS ->
                            db.filas(
                                    """
select g.fecha,g.categoria,c.nombre partida,g.monto,g.comprobante from gastos g
left join catalogos_obra c on c.id=g.partida_id where g.obra_id=? order by g.fecha
""",
                                    obraId);
                    case AVANCES ->
                            db.filas(
                                    """
select a.fecha,c.nombre actividad,a.porcentaje,a.responsable,cat.nombre partida
from avances a join cronogramas c on c.id=a.actividad_id left join catalogos_obra cat on cat.id=c.partida_id
where c.obra_id=? order by a.id
""",
                                    obraId);
                    case SOLICITUDES ->
                            db.filas(
                                    """
select s.id,s.fecha,s.estado,s.partida,d.material_id,d.cantidad,d.atendida
from solicitudes_materiales s join detalles_solicitud d on s.id=d.pedido_id where s.obra_id=? order by s.id
""",
                                    obraId);
                    case RESUMEN -> resumen(dashboard.panel(obraId, p));
                    default ->
                            db.filas(
                                    """
select m.id,m.fecha,m.tipo,m.material_id,a.nombre,m.cantidad,a.unidad,m.saldo_anterior,m.saldo_posterior,
       m.partida,m.zona,m.registrado_por from movimientos m join materiales a on m.material_id=a.id
where a.obra_id=? order by m.id
""",
                                    obraId);
                };
        String filtro =
                switch (tipo) {
                    case INGRESOS -> "INGRESO";
                    case SALIDAS -> "SALIDA";
                    case MERMAS -> "MERMA";
                    case DEVOLUCIONES -> "DEVOLUCION";
                    default -> null;
                };
        filas =
                filas.stream()
                        .filter(
                                f -> {
                                    if (filtro != null && !filtro.equals(f.get("tipo")))
                                        return false;
                                    if (materialId != null
                                            && (f.containsKey("materialId")
                                                    || tipo == Informe.INVENTARIO
                                                    || tipo == Informe.VALORIZACION)
                                            && !materialId.equals(
                                                    f.getOrDefault("materialId", f.get("id"))))
                                        return false;
                                    if (partida != null
                                            && f.containsKey("partida")
                                            && !partida.equals(f.get("partida"))) return false;
                                    if (f.get("fecha") == null) return true;
                                    var fecha =
                                            switch (f.get("fecha")) {
                                                case Instant i ->
                                                        i.atZone(Datos.LIMA).toLocalDate();
                                                case OffsetDateTime t ->
                                                        t.atZoneSameInstant(Datos.LIMA)
                                                                .toLocalDate();
                                                default -> (LocalDate) f.get("fecha");
                                            };
                                    return (desde == null || !fecha.isBefore(desde))
                                            && (hasta == null || !fecha.isAfter(hasta));
                                })
                        .toList();
        if (tipo == Informe.INVENTARIO) filas.forEach(f -> f.remove("valor"));
        String titulo = "ObraControl | " + obra.get("nombre") + " | " + tipo;
        String autor = "Generado por " + p.getName() + " el " + LocalDate.now(Datos.LIMA);
        String total = "Registros: " + filas.size();
        if (tipo == Informe.GASTOS || tipo == Informe.VALORIZACION)
            total +=
                    " | Total PEN: "
                            + filas.stream()
                                    .map(
                                            f ->
                                                    (BigDecimal)
                                                            f.get(
                                                                    tipo == Informe.GASTOS
                                                                            ? "monto"
                                                                            : "valor"))
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean pdf = formato == Formato.pdf;
        return ResponseEntity.ok()
                .header(
                        "Content-Disposition",
                        "attachment; filename=" + tipo + "-" + obraId + "." + formato)
                .header(
                        "Content-Type",
                        pdf
                                ? "application/pdf"
                                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .body(pdf ? pdf(titulo, autor, total, filas) : excel(titulo, autor, total, filas));
    }

    private byte[] excel(String titulo, String autor, String total, List<Map<String, Object>> filas)
            throws IOException {
        try (var libro = new XSSFWorkbook();
                var salida = new ByteArrayOutputStream()) {
            var hoja = libro.createSheet("ObraControl");
            hoja.createRow(0).createCell(0).setCellValue(titulo);
            hoja.createRow(1).createCell(0).setCellValue(autor);
            int n = 2;
            if (!filas.isEmpty()) {
                var columnas = filas.getFirst().keySet();
                var cabecera = hoja.createRow(n++);
                int col = 0;
                for (var nombre : columnas) {
                    hoja.setColumnWidth(col, 6000);
                    cabecera.createCell(col++).setCellValue(nombre);
                }
                for (var fila : filas) {
                    var r = hoja.createRow(n++);
                    col = 0;
                    for (var k : columnas) {
                        var celda = r.createCell(col++);
                        if (fila.get(k) instanceof BigDecimal monto)
                            celda.setCellValue(monto.doubleValue());
                        else celda.setCellValue(valor(fila.get(k)));
                    }
                }
            }
            hoja.createRow(n).createCell(0).setCellValue(total);
            hoja.createFreezePane(0, 3);
            libro.write(salida);
            return salida.toByteArray();
        }
    }

    private List<Map<String, Object>> resumen(Map<String, Object> panel) {
        List<Map<String, Object>> filas = new ArrayList<>();
        panel.forEach(
                (campo, valor) -> {
                    if (valor instanceof Map<?, ?> grupo) {
                        grupo.forEach(
                                (k, v) -> {
                                    if (!(v instanceof Collection<?>))
                                        filas.add(indicador(campo + " / " + k, v));
                                });
                    } else if (!(valor instanceof Collection<?>))
                        filas.add(indicador(campo, valor));
                });
        return filas;
    }

    private Map<String, Object> indicador(String campo, Object valor) {
        var fila = new LinkedHashMap<String, Object>();
        fila.put("indicador", campo);
        fila.put("resultado", Objects.requireNonNullElse(valor, "Sin registro"));
        return fila;
    }

    private String valor(Object v) {
        if (v instanceof Instant t) return valor(t.atZone(Datos.LIMA).toOffsetDateTime());
        if (v instanceof OffsetDateTime t)
            return t.atZoneSameInstant(Datos.LIMA)
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        if (v instanceof BigDecimal n) return n.stripTrailingZeros().toPlainString();
        return Objects.toString(v, "-");
    }

    private byte[] pdf(String titulo, String autor, String total, List<Map<String, Object>> filas)
            throws IOException {
        var lineas = new ArrayList<String>();
        var campos =
                filas.isEmpty() ? List.<String>of() : new ArrayList<>(filas.getFirst().keySet());
        int ancho = campos.isEmpty() ? 40 : Math.min(60, 180 / campos.size() - 1);
        String patron = "%-" + ancho + "s ";
        StringBuilder cabecera = new StringBuilder();
        for (var k : campos)
            cabecera.append(patron.formatted(k.substring(0, Math.min(ancho, k.length()))));
        for (var fila : filas) {
            var valores = campos.stream().map(k -> valor(fila.get(k))).toList();
            int largo = valores.stream().mapToInt(String::length).max().orElse(1);
            for (int inicio = 0; inicio < largo; inicio += ancho) {
                var linea = new StringBuilder();
                for (String v : valores)
                    linea.append(
                            patron.formatted(
                                    v.substring(
                                            Math.min(inicio, v.length()),
                                            Math.min(inicio + ancho, v.length()))));
                lineas.add(linea.toString());
            }
            lineas.add("");
        }
        lineas.add(total);
        try (var doc = new PDDocument();
                var salida = new ByteArrayOutputStream()) {
            var fuente = new PDType1Font(Standard14Fonts.FontName.COURIER);
            var negrita = new PDType1Font(Standard14Fonts.FontName.COURIER_BOLD);
            for (int i = 0; i < lineas.size(); i += 44) {
                var pagina = new PDPage(new org.apache.pdfbox.pdmodel.common.PDRectangle(842, 595));
                doc.addPage(pagina);
                try (var c = new PDPageContentStream(doc, pagina)) {
                    c.beginText();
                    c.setLeading(11);
                    c.newLineAtOffset(32, 560);
                    var texto = new ArrayList<String>();
                    texto.add(titulo);
                    texto.add(autor + "   |   Página " + doc.getNumberOfPages());
                    texto.add("");
                    texto.add(cabecera.toString());
                    texto.add("-".repeat(cabecera.length()));
                    texto.addAll(lineas.subList(i, Math.min(i + 44, lineas.size())));
                    int n = 0;
                    for (String l : texto) {
                        c.setFont(n < 5 ? negrita : fuente, 7);
                        c.showText(l.replaceAll("[^ -~¡-ÿ]", "?"));
                        c.newLine();
                        n++;
                    }
                    c.endText();
                }
            }
            doc.save(salida);
            return salida.toByteArray();
        }
    }
}
