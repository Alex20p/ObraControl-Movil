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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import com.quiroz.obras.ui.theme.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import org.json.JSONObject
import com.quiroz.obras.data.remote.GestionApi

internal val referencias=mapOf("materialId" to "materiales","partidaId" to "partidas","avanceId" to "avances",
    "categoriaId" to "categorias","salidaId" to "movimientos","ingenieroUid" to "/usuarios")
internal fun opcionesDe(k:String,lista:List<JSONObject>,material:String,nombres:Map<String,String>):Map<String,String>{
    return lista.filter{when(k){
        "salidaId"->it.raw("tipo")=="SALIDA" && it.raw("materialId")==material
        "ingenieroUid"->it.raw("rol")=="ADMINISTRADOR" && it.optBoolean("activo",true)
        else->true
    }}.associate{x->
        val valor=x.raw(if(k=="ingenieroUid")"uid" else "id")
        valor to when(k){
            "ingenieroUid"->x.dato("correo")
            "salidaId"->juntos(x.dato("fecha"),x.dato("cantidad"),x.dato("partida"),x.dato("zona"))
            "avanceId"->juntos(nombres["a"+x.raw("actividadId")].orEmpty(),x.dato("porcentaje"),x.dato("descripcion"),x.dato("fecha"))
            "materialId"->juntos(x.dato("nombre"),x.dato("unidad"))
            else->x.dato("nombre")
        }
    }
}
@Composable internal fun Campo(field:String,v:String,opts:Map<String,String>,numero:Boolean,change:(String)->Unit){
    val k=field.removeSuffix("?")
    val opcional=field.endsWith("?")
    val titulo=etiquetaUi(k)+if(opcional)" (opcional)" else ""
    val c = MaterialTheme.colorScheme
    val context=LocalContext.current
    var expanded by remember{mutableStateOf(false)}
    val fecha=k in setOf("fecha","inicio","fin","fechaInicio","fechaFinReal","fechaFinEstimada","desde","hasta")
    when{
        k=="activo"||k=="visible"->Surface(shape=RoundedCornerShape(14.dp)){
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Column(Modifier.weight(1f)){
                    Text(titulo,style=MaterialTheme.typography.titleSmall)
                    Nota(if(k=="visible"){if(v.toBoolean())"El propietario verá la foto" else "Solo para uso interno"}
                        else if(v.toBoolean())"Habilitado" else "Deshabilitado")
                }
                Switch(checked=v.toBoolean(),onCheckedChange={change(it.toString())})
            }
        }
        fecha||opts.isNotEmpty()||k in referencias->Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(titulo, style = MaterialTheme.typography.labelLarge, color = c.onSurface, fontWeight = FontWeight.SemiBold)
            Box{
                OutlinedButton(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    border = BorderStroke(1.dp, if (expanded) c.primary else c.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.surface, contentColor = c.onSurface),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    onClick={
                    if(!fecha)expanded=true else{
                        val d=runCatching{LocalDate.parse(v)}.getOrDefault(LocalDate.now())
                        android.app.DatePickerDialog(context,{_,y,m,day->change(LocalDate.of(y,m+1,day).toString())},d.year,d.monthValue-1,d.dayOfMonth).apply{
                            if(opcional)setButton(android.content.DialogInterface.BUTTON_NEUTRAL,"Quitar"){_,_->change("")}
                        }.show()
                    }
                }){
                    Text(if(fecha)fechaCorta(v).ifBlank{"Elegir fecha"} else opts[v]?:when{
                        v.isNotBlank()->"Conservar selección"
                        opts.isEmpty()->"Sin opciones disponibles"
                        opcional->"Sin seleccionar"
                        else->"Seleccionar"
                    }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                        color = if(v.isBlank()) c.onSurfaceVariant else c.onSurface)
                    Spacer(Modifier.width(8.dp))
                    Icon(when {
                        fecha -> Icons.Default.DateRange
                        expanded -> Icons.Default.ExpandLess
                        else -> Icons.Default.ExpandMore
                    }, null, tint = c.primary, modifier = Modifier.size(22.dp))
                }
                DropdownMenu(expanded=expanded,onDismissRequest={expanded=false},modifier=Modifier.heightIn(max=340.dp)){
                    if(opcional)DropdownMenuItem(text={Text("Sin seleccionar")},onClick={change("");expanded=false})
                    opts.forEach { (id, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { change(id); expanded = false },
                            trailingIcon = { if (id == v) Icon(Icons.Default.Check, null, tint = c.primary) })
                    }
                    if(opts.isEmpty())DropdownMenuItem(text={Text("Sin opciones disponibles")},enabled=false,onClick={})
                }
            }
        }
        else->OutlinedTextField(value=v,onValueChange=change,label={Text(titulo)},modifier=Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = c.surface, focusedContainerColor = c.surface,
                unfocusedBorderColor = c.outline, unfocusedLabelColor = c.onSurfaceVariant),
            shape=RoundedCornerShape(12.dp),minLines=if(k in listOf("descripcion","mensaje"))3 else 1,
            keyboardOptions=KeyboardOptions(keyboardType=when{numero->KeyboardType.Decimal;k=="correo"->KeyboardType.Email;else->KeyboardType.Text}))
    }
}

@Composable
internal fun FormularioReporte(
    datos: MutableMap<String, String>,
    informes: Map<String, String>,
    formatos: Map<String, String>,
    materiales: Map<String, String>,
    ocupado: Boolean,
    descargar: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val filtros = listOf("desde", "hasta", "materialId", "partida")
    val activos = filtros.count { !datos[it].isNullOrBlank() }
    var abierto by remember { mutableStateOf(activos > 0) }
    val desde = datos["desde"].orEmpty()
    val hasta = datos["hasta"].orEmpty()
    val fechasInvalidas = desde.isNotEmpty() && hasta.isNotEmpty() && desde > hasta
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Preparar reporte", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Campo("informe", datos["informe"].orEmpty(), informes, false) { datos["informe"] = it }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Formato", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                formatos.forEach { (id, nombre) ->
                    val elegido = datos["formato"] == id
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (elegido) c.accion else c.surface,
                        contentColor = if (elegido) c.sobreAccion else c.onSurface,
                        border = if (elegido) null else BorderStroke(1.dp, c.outline)
                    ) {
                        Row(
                            Modifier.selectable(elegido, enabled = !ocupado, role = Role.RadioButton) { datos["formato"] = id }
                                .heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(if (elegido) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                null, Modifier.size(20.dp))
                            Text(nombre, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Surface(shape = RoundedCornerShape(16.dp), color = c.surface, border = BorderStroke(1.dp, c.outlineVariant)) {
            Column {
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button,
                    onClickLabel = if (abierto) "Ocultar filtros" else "Mostrar filtros") { abierto = !abierto }
                    .heightIn(min = 64.dp).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Tune, null, tint = c.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Filtros opcionales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(when {
                            fechasInvalidas -> "Revisa las fechas"
                            activos == 0 -> "Fechas, material y partida"
                            activos == 1 -> "1 filtro aplicado"
                            else -> "$activos filtros aplicados"
                        }, style = MaterialTheme.typography.bodySmall, color = if (fechasInvalidas) c.error else c.onSurfaceVariant)
                    }
                    Icon(if (abierto) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = c.primary)
                }
                androidx.compose.animation.AnimatedVisibility(abierto) {
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HorizontalDivider()
                        for (k in filtros) {
                            Campo("$k?", datos[k].orEmpty(), if (k == "materialId") materiales else emptyMap(), false) {
                                datos[k] = it
                            }
                        }
                        if (fechasInvalidas) Text("La fecha final debe ser igual o posterior a la inicial.", color = c.error)
                        if (activos > 0) Accion("Limpiar filtros", Icons.Default.Clear, Tono.Azul,
                            Modifier.fillMaxWidth(), habilitado = !ocupado) { filtros.forEach { datos[it] = "" } }
                    }
                }
            }
        }
        Accion("Descargar reporte", Icons.Default.Download, Tono.Azul, Modifier.fillMaxWidth(),
            fuerte = true, habilitado = !ocupado && !fechasInvalidas && datos["informe"] in informes.keys &&
                datos["formato"] in formatos.keys, click = descargar)
    }
}
