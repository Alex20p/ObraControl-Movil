package com.quiroz.obras.ui.main

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONObject

internal fun JSONObject.raw(k:String)=if(isNull(k)) "" else optString(k)
internal fun JSONObject.lista(k:String)=optJSONArray(k)?.let{a->List(a.length()){a.optJSONObject(it)}.filterNotNull()}.orEmpty()
internal fun JSONObject.dato(k:String):String {
    val v=raw(k)
    if(v.isBlank())return ""
    return when(k){
        "fecha","inicio","fin","fechaInicio","fechaFinEstimada","fechaFinReal","vence","creadoEn"->fechaCorta(v)
        "estado","tipo","rol","prioridad","accion","categoria","entidad"->if(v.matches(Regex("[A-Z_]+")))etiquetaUi(v) else textoSeguro(v)
        "activo","visible","leida","planCompleto"->etiquetaUi(v)
        "monto","inicial","actualizado","gastado","saldo","valorizado","costoUnitario","total"->cifra(v,true)
        "avanceFisico","programado","ejecutado","porcentaje","peso","avanceFinanciero","pesoTotal","desviacion"->cifra(v)+" %"
        else->if(opt(k) is Number)cifra(v) else textoSeguro(v)
    }
}
internal fun juntos(vararg s:String)=s.filter{it.isNotBlank()}.joinToString(" · ")
@Composable internal fun Ficha(contenido:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface,
        border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
        shadowElevation=2.dp){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=contenido)
    }
}
@Composable internal fun Nota(s:String){
    if(s.isNotBlank())Text(s,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun Linea(nombre:String,valor:String){
    if(valor.isBlank())return
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Text(nombre,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Bold,
            textAlign=androidx.compose.ui.text.style.TextAlign.End,color=MaterialTheme.colorScheme.onSurface)
    }
}
@Composable private fun Metricas(x:JSONObject,campos:String){
    campos.split(" ").forEach{k->Linea(etiquetaUi(k),x.dato(k))}
}
@Composable private fun TituloResumen(texto:String,modifier:Modifier=Modifier){
    Text(texto,modifier,style=MaterialTheme.typography.titleMedium,
        fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
}
@Composable internal fun Resumen(x:JSONObject,path:String,nombres:Map<String,String>){
    val grupos:List<Triple<String,JSONObject?,String>> = when(path){
        "dashboard" -> listOf(
            Triple("Por atender",x,"solicitudesPendientes consultasPendientes alertas"),
            Triple("Avance",x.optJSONObject("avance"),"avanceFisico programado"),
            Triple("Dinero de la obra",x.optJSONObject("finanzas"),"actualizado gastado saldo"),
            Triple("Almacén",x.optJSONObject("inventario"),"materiales disponibles bajos agotados valorizado"))
        "resumen-financiero"->listOf(Triple("Presupuesto de obra",x,"inicial actualizado gastado saldo avanceFinanciero"))
        else->listOf(Triple("Progreso de la obra",x,"avanceFisico programado desviacion pesoTotal planCompleto"))
    }
    grupos.forEach{(titulo,datos,keys)->
        if(datos!=null&&keys.split(" ").any{!datos.isNull(it)})Ficha{
            TituloResumen(titulo)
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            datos.optDouble("avanceFisico").takeIf{it.isFinite()}?.let{
                LinearProgressIndicator(progress={it.toFloat().coerceIn(0f,100f)/100},modifier=Modifier.fillMaxWidth())
            }
            Metricas(datos,keys)
        }
    }
    val fin=x.optJSONObject("finanzas")?:x
    listOf("porCategoria" to "Gastos por categoría","porPartida" to "Gastos por partida","actividades" to "Actividades",
        "movimientosHoy" to "Movimientos de hoy","ultimosMovimientos" to "Últimos movimientos","evidencias" to "Fotos recientes").forEach{(k,t)->
        val list=(if(k.startsWith("por"))fin else x).lista(k)
        if(list.isNotEmpty()){
            var open by remember(x,k){mutableStateOf(false)}
            Surface(onClick={open=!open},shape=RoundedCornerShape(18.dp),shadowElevation=2.dp,
                border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        TituloResumen(t,Modifier.weight(1f))
                        Icon(if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(open)"Ocultar" else "Ver",tint=MaterialTheme.colorScheme.primary)
                    }
                    if(open) HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                    if(open)list.forEach{r->
                        when(k){
                            "porCategoria"->Linea(r.dato("categoria"),r.dato("total"))
                            "porPartida"->Linea(nombres["p"+r.raw("partidaId")]?:"Sin partida",r.dato("total"))
                            "actividades"->Linea(r.dato("nombre"),r.dato("ejecutado"))
                            "movimientosHoy"->Linea(r.dato("tipo"),r.dato("operaciones"))
                            "evidencias"->Linea(r.dato("descripcion"),r.dato("fecha"))
                            else->{
                                Linea(nombres["m"+r.raw("materialId")]?:r.dato("fecha"),juntos(r.dato("tipo"),r.dato("cantidad")))
                                Nota(juntos(r.dato("fecha"),r.dato("observacion")))
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable internal fun Registro(x:JSONObject,path:String,nombres:Map<String,String>,acciones:@Composable ()->Unit){
    var open by remember(x.raw("id"),x.raw("uid"),path){mutableStateOf(false)}
    val material=nombres["m"+x.raw("materialId")].orEmpty()
    val partida=nombres["p"+x.raw("partidaId")].orEmpty()
    val title=when(path){
        "movimientos"->juntos(x.dato("tipo"),x.dato("cantidad"),material)
        "solicitudes"->juntos(x.dato("partida"),x.dato("zona"))
        "avances"->juntos(nombres["a"+x.raw("actividadId")]?:"Avance",x.dato("porcentaje"))
        "gastos"->juntos(x.dato("categoria"),x.dato("monto"))
        "presupuesto/detalles"->juntos(partida.ifBlank{"Partida"},x.dato("monto"))
        "/auditoria"->{
            val accion=when(x.raw("accion")){
                "POST"->"Registro"
                "PUT","PATCH"->"Actualización"
                "DELETE"->"Retiro"
                else->"Cambio"
            }
            val seccion=x.raw("entidad").split("/").lastOrNull{it in setOf("obras","usuarios","materiales","movimientos","consultas","solicitudes","evidencias","avances","cronograma","partidas","zonas","proveedores","categorias","gastos","presupuesto","dispositivos","notificaciones","asignaciones","invitaciones")}
            juntos(accion,seccion?.let{etiquetaUi(it)}.orEmpty())
        }
        else->listOf("nombre","correo","titulo","asunto","descripcion","mensaje","tipo").firstNotNullOfOrNull{x.dato(it).takeIf(String::isNotBlank)}.orEmpty()
    }
    val status=listOf(x.dato("estado"),when{
        x.has("activo") -> if(x.optBoolean("activo"))"Activo" else "Inactivo"
        x.has("leida")->if(x.optBoolean("leida"))"Leída" else "Sin leer"
        else->""
    }).firstOrNull{it.isNotBlank()}.orEmpty()
    Ficha{
        if(status.isNotEmpty())Text(status,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
        if (x.has("correo") && x.dato("nombre").isNotBlank()) {
            Text((x.dato("nombre")+" "+x.dato("apellido")).trim(),style=MaterialTheme.typography.titleMedium)
            Nota(x.dato("correo"))
        } else Text(title.ifBlank{"Detalle"},style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
        Nota(juntos(x.dato("direccion"),x.dato("rol"),x.dato("fecha"),x.dato("prioridad"),x.dato("ejecutado")))
        if(path=="invitaciones"){
            HorizontalDivider()
            if(x.raw("envio")=="TEMPORAL") {
                Nota("Clave temporal generada")
                Linea("Vence",x.dato("vence"))
            }
            acciones()
            return@Ficha
        }
        if(path.startsWith("materiales"))Nota(juntos(x.dato("stockActual")+" "+x.dato("unidad"),x.dato("ubicacion")))
        if(path=="evidencias"&&x.has("visible"))Nota(if(x.optBoolean("visible"))"Visible para el propietario" else "Uso interno")
        if(open){
            HorizontalDivider()
            listOf("descripcion","mensaje","observacion").forEach{key->x.dato(key).takeIf{it!=title}?.let{Nota(it)}}
            if(x.has("telefono")) Linea("Teléfono",x.dato("telefono"))
            Linea("Partida",partida.takeUnless{path=="presupuesto/detalles"}.orEmpty())
            Metricas(x,"codigo ubicacion fechaInicio fechaFinEstimada fechaFinReal inicio fin peso vence proveedor comprobante saldoAnterior saldoPosterior costoUnitario stockMinimo stockObjetivo")
            if(path=="movimientos")Nota(juntos(x.dato("partida"),x.dato("zona")))
            if(path=="cronograma")Nota(x.dato("responsable"))
            x.lista("detalles").forEach{d->
                Text(nombres["m"+d.raw("materialId")]?:"Material",style=MaterialTheme.typography.titleSmall)
                Metricas(d,"cantidad atendida pendiente")
            }
            x.lista("respuestas").forEach{d->Nota(d.dato("mensaje"));Nota(d.dato("fecha"))}
            acciones()
        }
        Accion(if(open)"Ver menos" else "Ver más",if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            Tono.Azul,compacta=true){open=!open}
    }
}
