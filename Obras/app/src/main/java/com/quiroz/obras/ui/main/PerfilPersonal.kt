package com.quiroz.obras.ui.main

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.quiroz.obras.data.remote.GestionApi
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.activity.compose.BackHandler
import com.quiroz.obras.ui.theme.*

internal val LocalAbrirPerfil = staticCompositionLocalOf<() -> Unit> { {} }

@Composable internal fun PerfilPersonal(nombre:String,correo:String,rol:String,obra:String,
    volver:()->Unit,salir:()->Unit){
    val ajustes=LocalApariencia.current
    val p=ajustes.actual
    val c=MaterialTheme.colorScheme
    val perfilActual=LocalConstructora.current
    val actualizar=LocalActualizarDatos.current
    val scope=rememberCoroutineScope()
    var editando by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var guardado by remember { mutableStateOf(false) }
    val persona=perfilActual?.name ?: nombre
    val cerrar:()->Unit = { if(!guardando){ if(editando) editando=false else volver() } }
    val t=MaterialTheme.typography
    var confirmar by remember { mutableStateOf(false) }
    BackHandler(enabled=editando) { cerrar() }
    if(confirmar) AlertDialog(
        onDismissRequest={confirmar=false},
        title={Text("¿Cerrar sesión?")},
        confirmButton={Button(onClick={confirmar=false;salir()}){Text("Cerrar sesión")}},
        dismissButton={TextButton(onClick={confirmar=false}){Text("Cancelar")}}
    )
    Surface(Modifier.fillMaxSize().testTag("perfil"),color=c.background){
        Column(Modifier.safeDrawingPadding().widthIn(max=560.dp).padding(horizontal=18.dp)){
            Row(Modifier.fillMaxWidth().heightIn(min=62.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=cerrar,enabled=!guardando){
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"Volver",tint=c.primary)
                }
                Text(if(editando)"Editar teléfono" else "Mi perfil",Modifier.weight(1f),style=t.headlineSmall,fontWeight=FontWeight.Bold)
            }
            if(editando){
                val nombreReal=persona.takeUnless { it==correo.substringBefore("@") }.orEmpty().trim()
                val inicial=DatosPersonales(
                    perfilActual?.nombres?.ifBlank { null } ?: nombreReal.substringBefore(" "),
                    perfilActual?.apellido?.ifBlank { null } ?: nombreReal.substringAfter(" ",""),
                    perfilActual?.telefono.orEmpty())
                EditorPersonal(inicial,correo,guardando,error,cerrar){ datos ->
                    guardando=true
                    error=""
                    scope.launch {
                        try {
                            GestionApi.call("auth/me","PUT",JSONObject().put("telefono",if(datos.telefono.isBlank()) JSONObject.NULL else datos.telefono))
                            actualizar(datos)
                            editando=false
                            guardado=true
                        } catch (e:kotlinx.coroutines.CancellationException){throw e}
                        catch (_:Exception){error="No se guardaron los cambios. Revisa tu conexión e inténtalo de nuevo."}
                        finally {guardando=false}
                    }
                }
            } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom=24.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)){
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(5.dp)){
                    val iniciales=persona.trim().split(" ").filter{it.isNotBlank()}.take(2).joinToString(""){it.take(1).uppercase()}
                    Box(Modifier.size(72.dp).background(c.primaryContainer,CircleShape),contentAlignment=Alignment.Center){
                        if(iniciales.isEmpty()) Icon(Icons.Default.Person,null,tint=c.primary)
                        else Text(iniciales,style=t.headlineSmall,color=c.primary,fontWeight=FontWeight.Bold)
                    }
                    Text(persona.ifBlank{rol},style=t.titleLarge,fontWeight=FontWeight.Bold)
                    Text(correo,color=c.onSurfaceVariant,style=t.bodyMedium)
                    if(!perfilActual?.telefono.isNullOrBlank()) Text(perfilActual!!.telefono,style=t.bodyMedium)
                    Text(rol,style=t.labelLarge,color=c.primary)
                    OutlinedButton(onClick={editando=true;error="";guardado=false},border=BorderStroke(1.dp,c.primary)){
                        Icon(Icons.Default.Edit,null,Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Editar teléfono",color=c.primary)
                    }
                    if(guardado) Text("Cambios guardados",color=c.primary)
                }
                HorizontalDivider(color=c.outlineVariant)
                ConstructoraActual()
                LocalConstructora.current?.let { perfil ->
                    SeguridadCuenta(perfil)
                }
                Text("Apariencia",style=t.titleMedium,fontWeight=FontWeight.Bold)
                val amplio=LocalDensity.current.fontScale>1.25f
                if(amplio){
                    Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Modo.values().forEach{m->OpcionTema(m,Modifier.fillMaxWidth(),true)}
                    }
                }else{
                    Row(Modifier.selectableGroup(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
                        Modo.values().forEach{m->OpcionTema(m,Modifier.weight(1f),false)}
                    }
                }
                if(p.modo==Modo.SISTEMA)Nota("Se ajusta al modo claro u oscuro de tu teléfono.")
                Text("Accesibilidad",style=t.titleMedium,fontWeight=FontWeight.Bold)
                Surface(shape=RoundedCornerShape(18.dp),border=BorderStroke(1.dp,c.outlineVariant)){
                    Column{
                        Ajuste(Icons.Default.FormatSize,"Texto grande","Aumenta el tamaño de las letras.",p.textoGrande){
                            ajustes.guardar(p.copy(textoGrande=it))
                        }
                        HorizontalDivider()
                        Ajuste(Icons.Default.Contrast,"Mayor contraste","Resalta textos y bordes.",p.contraste){
                            ajustes.guardar(p.copy(contraste=it))
                        }
                    }
                }
                Button(colors=coloresAccion(),onClick=volver,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Text("Listo")}
                TextButton(onClick={confirmar=true},modifier=Modifier.fillMaxWidth()){
                    Icon(Icons.Default.Logout,null,tint=c.error)
                    Spacer(Modifier.width(8.dp))
                    Text("Cerrar sesión",color=c.error)
                }
            }
        }
    }
}

@Composable private fun OpcionTema(m:Modo,modifier:Modifier,horizontal:Boolean){
    val ajustes=LocalApariencia.current
    val activo=ajustes.actual.modo==m
    val c=MaterialTheme.colorScheme
    val icono=when(m){
        Modo.CLARO->Icons.Default.LightMode
        Modo.OSCURO->Icons.Default.DarkMode
        Modo.SISTEMA->Icons.Default.SettingsBrightness
    }
    val tinta=if(activo)c.primary else c.onSurface
    Surface(modifier.selectable(activo,role=Role.RadioButton){ajustes.guardar(ajustes.actual.copy(modo=m))},
        shape=RoundedCornerShape(16.dp),color=if(activo)c.primaryContainer else c.surface,
        border=BorderStroke(if(activo)2.dp else 1.dp,if(activo)c.primary else c.outlineVariant)){
        if(horizontal){
            Row(Modifier.heightIn(min=52.dp).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Icon(icono,null,tint=tinta)
                Text(m.titulo,Modifier.weight(1f),color=tinta)
                if(activo)Icon(Icons.Default.Check,null,tint=tinta)
            }
        }else{
            Box{
                Column(Modifier.fillMaxWidth().padding(vertical=14.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
                    Icon(icono,null,tint=tinta)
                    Text(m.titulo,color=tinta,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold)
                }
                if(activo)Icon(Icons.Default.CheckCircle,null,Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp),tint=tinta)
            }
        }
    }
}

@Composable private fun Ajuste(icono:ImageVector,titulo:String,detalle:String,valor:Boolean,cambiar:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().toggleable(valor,role=Role.Switch,onValueChange=cambiar).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Icon(icono,null,tint=MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)){
            Text(titulo,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold)
            Text(detalle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val c=MaterialTheme.colorScheme
        Switch(checked=valor,onCheckedChange=null,colors=if(c.noche)SwitchDefaults.colors(
            checkedTrackColor=c.accion,checkedThumbColor=c.sobreAccion,
            uncheckedTrackColor=c.surfaceContainerHighest,uncheckedBorderColor=c.outlineVariant,uncheckedThumbColor=c.onSurfaceVariant
        ) else SwitchDefaults.colors())
    }
}


internal data class DatosPersonales(val nombre:String,val apellido:String,val telefono:String){
    val completo get() = "$nombre $apellido".trim()
}
internal val LocalActualizarDatos=compositionLocalOf<(DatosPersonales)->Unit> { {} }

@Composable internal fun EditorPersonal(inicial:DatosPersonales,correo:String,ocupado:Boolean,error:String,
    cancelar:()->Unit,guardar:(DatosPersonales)->Unit){
    var tel by remember { mutableStateOf(inicial.telefono) }
    val valido=tel.isBlank() || tel.trim().matches(Regex("[+]?(?:[0-9][ ()-]*){6,15}"))
    val forma=RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)){
        Nota(correo)
        Text(inicial.completo,fontWeight=FontWeight.Bold)
        OutlinedTextField(tel,{if(it.length<=24)tel=it},Modifier.fillMaxWidth(),enabled=!ocupado,
            label={Text("Teléfono (opcional)")},singleLine=true,shape=forma,isError=!valido,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone))
        if(!valido)Text("Ingresa entre 6 y 15 dígitos.",color=MaterialTheme.colorScheme.error)
        Nota("Estos cambios se aplican solo a tu perfil en esta constructora.")
        if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
        if(ocupado)LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick={guardar(inicial.copy(telefono=tel.trim()))},
            enabled=!ocupado&&tel.trim()!=inicial.telefono&&valido,
            modifier=Modifier.fillMaxWidth(),shape=forma,colors=coloresAccion()){Text("Guardar cambios")}
        TextButton(onClick=cancelar,enabled=!ocupado,modifier=Modifier.fillMaxWidth()){Text("Cancelar")}
    }
}
