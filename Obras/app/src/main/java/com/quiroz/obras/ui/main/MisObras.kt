package com.quiroz.obras.ui.main

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.Obra
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.ui.theme.*

@Composable internal fun MisObras(perfil:UserProfile,obras:List<Obra>,modifier:Modifier=Modifier,
    elegir:(String)->Unit,actualizar:()->Unit,salir:()->Unit,volver:(()->Unit)?=null){
    val c=MaterialTheme.colorScheme
    val t=MaterialTheme.typography
    if (volver != null) androidx.activity.compose.BackHandler { volver() }
    Column(modifier.fillMaxSize()) {
        com.quiroz.obras.ui.components.CabeceraMisObras(volver, LocalAbrirPerfil.current)
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item { ConstructoraActual() }
            if (obras.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("Elige una obra",Modifier.weight(1f),style=t.titleMedium,fontWeight=FontWeight.Bold)
                    Accion("Actualizar",Icons.Default.Refresh,Tono.Azul,compacta=true,click=actualizar)
                }
            }
            items(obras,key={it.id}) { obra -> FilaObra(obra,false) { elegir(obra.id) } }
            if(obras.isEmpty()) item {
                Ficha{
                    Marca(Icons.Default.Apartment,Tono.Azul)
                    if(perfil.role==UserRole.ADMINISTRADOR){
                        Text("No hay obras para mostrar",style=t.titleMedium,fontWeight=FontWeight.Bold)
                        Nota("Actualiza la lista para consultar las obras de tu constructora.")
                    }else{
                        Text("Aún no tienes obras asignadas",style=t.titleMedium,fontWeight=FontWeight.Bold)
                        Text(perfil.email,color=c.primary)
                        Nota("Pide al administrador que te asigne una obra. Después toca Actualizar.")
                    }
                    OutlinedButton(onClick=salir){Text("Cambiar cuenta")}
                }
            }
            if (obras.isEmpty()) item {
                Accion("Actualizar",Icons.Default.Refresh,Tono.Azul,compacta=true,click=actualizar)
            }
        }
    }
}

@Composable
private fun FilaObra(obra: Obra, actual: Boolean, abrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    Surface(onClick=abrir, shape=RoundedCornerShape(14.dp),
        color=if(actual) c.primaryContainer else c.surface,
        border=BorderStroke(1.dp,if(actual) c.primary else c.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Apartment,null,Modifier.size(23.dp),tint=c.primary)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                if(actual) Text("Obra actual",style=t.labelMedium,color=c.primary,fontWeight=FontWeight.Bold)
                Text(obra.nombre,style=t.titleMedium,fontWeight=FontWeight.SemiBold)
                if(obra.direccion.isNotBlank()) Text(obra.direccion,style=t.bodyMedium,
                    color=if(actual) c.onPrimaryContainer else c.onSurfaceVariant)
            }
            Icon(if(actual) Icons.Default.CheckCircle else Icons.Default.ChevronRight,
                null,Modifier.size(20.dp),tint=c.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CambiarObra(obras: List<Obra>, actual: String, elegir: (String)->Unit,
                         actualizar: ()->Unit, cerrar: ()->Unit) {
    ModalBottomSheet(onDismissRequest=cerrar,containerColor=MaterialTheme.colorScheme.background,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("Cambiar obra",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,
                fontWeight=FontWeight.Bold)
            IconButton(onClick=cerrar) { Icon(Icons.Default.Close,"Cerrar") }
        }
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(obras.sortedByDescending { it.id == actual }, key={it.id}) { obra ->
                FilaObra(obra,obra.id==actual) {
                    cerrar()
                    if (obra.id != actual) elegir(obra.id)
                }
            }
            item {
                Accion("Actualizar",Icons.Default.Refresh,Tono.Azul,compacta=true,click={
                    cerrar()
                    actualizar()
                })
            }
        }
    }
}

@Composable internal fun ElegirRol(actual:String,elegir:(String)->Unit){
    val c=MaterialTheme.colorScheme
    Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("¿Qué rol tendrá en la constructora?",fontWeight=FontWeight.SemiBold)
        listOf(UserRole.PROPIETARIO,UserRole.ALMACENERO).forEach{rol->
            val elegido=actual==rol.name
            Surface(Modifier.fillMaxWidth().selectable(elegido,role=Role.RadioButton){elegir(rol.name)},
                shape=RoundedCornerShape(14.dp),color=if(elegido)c.primaryContainer else c.surface,
                border=BorderStroke(1.dp,if(elegido)c.primary else c.outlineVariant)){
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    RadioButton(selected=elegido,onClick=null)
                    Column{
                        Text(etiquetaUi(rol.name),fontWeight=FontWeight.Bold)
                        Nota(if(rol==UserRole.PROPIETARIO)"Consulta avances, fotos y gastos." else "Registra entradas y salidas de materiales.")
                    }
                }
            }
        }
    }
}
