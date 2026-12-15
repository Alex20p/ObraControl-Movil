package com.quiroz.obras.ui.main

import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

private val peru = Locale.forLanguageTag("es-PE")
internal fun fechaCorta(raw:String):String {
    val fecha = runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.of("America/Lima")) }.getOrNull()
    if(fecha!=null) return fecha.format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm",peru))
    return runCatching { LocalDate.parse(raw.take(10)).format(DateTimeFormatter.ofPattern("d MMM yyyy",peru)) }.getOrDefault("")
}
internal fun cifra(raw:String, moneda:Boolean=false):String {
    val n=raw.toBigDecimalOrNull()?:return ""
    val fmt=DecimalFormat(if(moneda)"#,##0.00" else "#,##0.###",DecimalFormatSymbols(Locale.US))
    return (if(moneda)"S/ " else "")+fmt.format(n)
}
private val textos=mapOf(
    "PROPIETARIO" to "Dueño de obra",
    "EN_EJECUCION" to "En ejecución","EN_PROCESO" to "En curso","DEVOLUCION" to "Devolución",
    "VALORIZACION" to "Valorización","KARDEX" to "Historial de movimientos","xlsx" to "Excel","pdf" to "PDF",
    "true" to "Sí","false" to "No","direccion" to "Dirección","descripcion" to "Descripción",
    "codigo" to "Código","observacion" to "Observación","categoria" to "Categoría",
    "materialId" to "Material","avanceId" to "Avance relacionado","salidaId" to "Salida original",
    "categoriaId" to "Categoría","partidaId" to "Partida","ingenieroUid" to "Ingeniero responsable",
    "rolInvitado" to "Rol","peso" to "Peso en el proyecto (%)","porcentaje" to "Avance (%)",
    "fechaFinEstimada" to "Fin previsto","fechaInicio" to "Inicio","fechaFinReal" to "Fin real",
    "ubicacion" to "Ubicación","stockMinimo" to "Cantidad mínima","stockObjetivo" to "Cantidad objetivo",
    "costoUnitario" to "Precio por unidad (S/)","monto" to "Monto (S/)","saldoEsperado" to "Saldo antes del conteo",
    "informe" to "Reporte","zona" to "Zona","visible" to "Compartir con el propietario",
    "activo" to "Activo","saldo" to "Disponible","actualizado" to "Presupuesto actual","gastado" to "Gastado",
    "avanceFisico" to "Avance de obra","programado" to "Avance previsto","ejecutado" to "Avance",
    "avanceFinanciero" to "Presupuesto utilizado","valorizado" to "Valor del inventario","bajos" to "Por reponer",
    "solicitudesPendientes" to "Solicitudes pendientes","consultasPendientes" to "Consultas pendientes",
    "stockActual" to "Existencias","saldoPosterior" to "Saldo final","saldoAnterior" to "Saldo anterior",
    "alertas" to "Avisos pendientes","vence" to "Vencimiento","atendida" to "Entregado","leida" to "Leída",
    "planCompleto" to "Plan completo","pesoTotal" to "Peso asignado","desviacion" to "Diferencia",
    "codigoObra" to "Código de obra","ultimoAcceso" to "Último acceso","inicial" to "Presupuesto inicial"
)
internal fun etiquetaUi(k:String)=textos[k]?:k.replace('_',' ').replace(Regex("([a-z])([A-Z])"),"$1 $2")
    .lowercase(peru).replaceFirstChar{it.uppercase()}
internal fun textoSeguro(s:String):String = s.trim()
    .takeUnless {it.lowercase() in setOf("null","true","false","demo-chiclayo") || it.startsWith("{") || it.startsWith("[") }
    ?.replace(Regex("(?i)\\b[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\b|\\b[A-Za-z0-9_-]{28,}\\b"),"")?.trim().orEmpty()

