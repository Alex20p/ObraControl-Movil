package com.quiroz.obras.ui.main

import androidx.compose.runtime.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONObject
import com.quiroz.obras.data.UserRole

internal enum class Tono(val claro:Long,val oscuro:Long){
    Azul(0xFF155891,0xFF91C9FF), Verde(0xFF006A57,0xFF6DE4C1),
    Ambar(0xFF914900,0xFFFFC17C), Violeta(0xFF6241A5,0xFFCDB4FF),
    Rosa(0xFF9A3659,0xFFFFADCB);
    @Composable fun color()=Color(if(MaterialTheme.colorScheme.surface.luminance()<0.45f)oscuro else claro)
}

@Composable internal fun Marca(icon:ImageVector,tono:Tono){
    val tinta=tono.color()
    Box(Modifier.size(42.dp).background(tinta.copy(alpha=.13f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){
        Icon(icon,null,tint=tinta)
    }
}
private data class Grupo(val nombre:String,val icon:ImageVector,val rutas:List<String>)
private val grupos=listOf(
    Grupo("Obra y avances",Icons.Default.Apartment,listOf("Obras","Cronograma","Avance físico","Historial de avances","Evidencias","Consultas")),
    Grupo("Almacén",Icons.Default.Inventory2,listOf("Movimientos","Solicitudes","Fichas de materiales")),
    Grupo("Presupuesto y gastos",Icons.Default.Payments,listOf("Presupuesto","Distribución por partida","Gastos","Reportes")),
    Grupo("Equipo y permisos",Icons.Default.Group,listOf("Dar acceso al equipo","Usuarios","Equipo asignado","Auditoría")),
    Grupo("Organización",Icons.Default.Folder,listOf("Partidas","Zonas","Categorías","Proveedores","Notificaciones"))
)

@Composable internal fun Inicio(menu:List<JSONObject>,correo:String,rol:String,almacen:Boolean,
    ir:(JSONObject)->Unit,inventario:()->Unit,historial:()->Unit,salir:()->Unit,
    perfil:UserRole=UserRole.ADMINISTRADOR,obra:String="",nombre:String="",resumen:JSONObject?=null,
    grupoInicio: MutableState<String> = rememberSaveable { mutableStateOf("") }){
    var grupo by grupoInicio
    val c=MaterialTheme.colorScheme
    val panel=menu.find{it.raw("name")=="Panel de obra"}
    Column(verticalArrangement=Arrangement.spacedBy(14.dp)){
        Column {
            Text("Inicio",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            Nota(rol)
        }
        if(panel!=null){
            Portada(resumen,perfil){ir(panel)}
        } else if (perfil == UserRole.ADMINISTRADOR) {
            menu.find { it.raw("name") == "Obras" }?.let { destino ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("Empieza con tu primera obra", style=MaterialTheme.typography.titleLarge,
                            fontWeight=FontWeight.Bold)
                        Text("En Obras, toca Crear obra. Después podrás dar acceso a tu equipo.")
                        Button({ ir(destino) }, Modifier.fillMaxWidth()) {
                            Text("Ir a Obras")
                        }
                    }
                }
            }
        } else Nota("Pide al administrador que te asigne una obra.")
        val rapidos=when(perfil){
            UserRole.ADMINISTRADOR->listOf("Consultas","Solicitudes","Gastos","Dar acceso al equipo")
            UserRole.ALMACENERO->listOf("Movimientos","Solicitudes")
            UserRole.PROPIETARIO->listOf("Avance físico","Consultas")
        }.mapNotNull{t->menu.find{it.raw("name")==t}}
        if(panel!=null && rapidos.isNotEmpty()){
            Text("Accesos rápidos",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                rapidos.chunked(2).forEach { par ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        par.forEach{op->
                            val t=op.raw("name")
                            Surface(onClick={ir(op)},modifier=Modifier.weight(1f).fillMaxHeight(),
                                shape=RoundedCornerShape(16.dp),border=BorderStroke(1.dp,c.outlineVariant)){
                                Row(Modifier.heightIn(min=62.dp).padding(horizontal=10.dp,vertical=8.dp),
                                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    Box(Modifier.size(34.dp).background(c.primaryContainer,CircleShape),contentAlignment=Alignment.Center){
                                        Icon(iconoSeccion(t),null,Modifier.size(20.dp),tint=c.primary)
                                    }
                                    Text(if(t=="Dar acceso al equipo")"Dar acceso" else t,
                                        style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Text("Secciones",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        val porNombre = menu.associateBy { it.raw("name") }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            grupos.forEach { g ->
                val inventarioVisible = g.nombre == "Almacén" && almacen && perfil != UserRole.PROPIETARIO
                val destinos = g.rutas.mapNotNull(porNombre::get)
                if (destinos.isEmpty() && !inventarioVisible) return@forEach
                val abierto = grupo == g.nombre
                val titulo = if (g.nombre == "Presupuesto y gastos" && perfil == UserRole.ALMACENERO)
                    "Informes" else g.nombre
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.surface,
                    border = BorderStroke(1.dp, if (abierto) c.primary.copy(alpha = .55f) else c.outlineVariant)
                ) {
                    Column {
                        FilaInicio(titulo, g.icon, abierto) { grupo = if (abierto) "" else g.nombre }
                        AnimatedVisibility(visible = abierto) {
                            Column {
                                if (inventarioVisible) {
                                    EnlaceSeccion("Inventario", inventario)
                                    EnlaceSeccion("Historial de movimientos", historial)
                                }
                                destinos.forEach { op -> EnlaceSeccion(op.raw("name")) { ir(op) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaInicio(titulo: String, icono: ImageVector, abierto: Boolean, click: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(if (abierto) c.primaryContainer else c.surface)
            .semantics { stateDescription = if (abierto) "Expandido" else "Contraído" }
            .clickable(role = Role.Button, onClickLabel = if (abierto) "Contraer" else "Expandir", onClick = click)
            .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(29.dp).background(if (abierto) c.accion else c.primaryContainer, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = if (abierto) c.sobreAccion else c.primary, modifier = Modifier.size(20.dp))
        }
        Text(titulo, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (abierto) c.onPrimaryContainer else c.onSurface, fontWeight = FontWeight.SemiBold)
        Icon(if (abierto) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null,
            tint = if (abierto) c.onPrimaryContainer else c.onSurfaceVariant)
    }
}

@Composable
private fun EnlaceSeccion(titulo: String, abrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    HorizontalDivider(Modifier.padding(start = 60.dp, end = 16.dp), color = c.outlineVariant.copy(alpha = .65f))
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Abrir", onClick = abrir)
            .heightIn(min = 48.dp).padding(start = 22.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(iconoSeccion(titulo), null, Modifier.size(22.dp), tint = c.primary)
        Text(titulo, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        Icon(Icons.Default.ChevronRight, null, Modifier.size(20.dp), tint = c.onSurfaceVariant)
    }
}

private fun iconoSeccion(titulo: String): ImageVector = when (titulo) {
    "Obras" -> Icons.Default.Business
    "Cronograma" -> Icons.Default.CalendarMonth
    "Avance físico" -> Icons.Default.Insights
    "Historial de avances" -> Icons.Default.History
    "Evidencias" -> Icons.Default.PhotoCamera
    "Consultas" -> Icons.Default.QuestionAnswer
    "Inventario" -> Icons.Default.Inventory2
    "Historial de movimientos" -> Icons.Default.ManageSearch
    "Movimientos" -> Icons.Default.SwapVert
    "Solicitudes" -> Icons.Default.Assignment
    "Fichas de materiales" -> Icons.Default.Inventory
    "Presupuesto" -> Icons.Default.AccountBalanceWallet
    "Distribución por partida" -> Icons.Default.PieChart
    "Gastos" -> Icons.Default.Payments
    "Reportes" -> Icons.Default.BarChart
    "Dar acceso al equipo" -> Icons.Default.PersonAdd
    "Usuarios" -> Icons.Default.ManageAccounts
    "Equipo asignado" -> Icons.Default.Groups
    "Auditoría" -> Icons.Default.FactCheck
    "Partidas" -> Icons.Default.ListAlt
    "Zonas" -> Icons.Default.LocationOn
    "Categorías" -> Icons.Default.Category
    "Proveedores" -> Icons.Default.LocalShipping
    "Notificaciones" -> Icons.Default.Notifications
    else -> Icons.Default.Folder
}
