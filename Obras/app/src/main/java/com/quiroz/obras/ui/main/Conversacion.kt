package com.quiroz.obras.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.data.remote.GestionApi
import com.quiroz.obras.ui.theme.coloresAccion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

internal val LocalPendientes = staticCompositionLocalOf<(Int)->Unit> { {} }

// Los avisos antiguos solo contienen el mensaje y la obra de origen.
private val avisoConsulta = Regex("""(Nueva consulta|Consulta respondida) ([1-9][0-9]*)""")
internal fun idConsulta(mensaje:String):Long? =
    avisoConsulta.matchEntire(mensaje.trim())?.groupValues?.get(2)?.toLongOrNull()

@Composable
internal fun TarjetaConsulta(x:JSONObject, aviso:Boolean, nombre:String, abrir:()->Unit) {
    val respuesta=aviso && x.raw("mensaje").startsWith("Consulta respondida")
    val c=MaterialTheme.colorScheme
    val t=MaterialTheme.typography
    Ficha {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(aviso) if(x.optBoolean("leida")) "Leída" else "Sin leer" else x.dato("estado"),
                Modifier.weight(1f),style=t.labelLarge,color=c.primary)
            Text(x.dato("fecha"),style=t.bodySmall,color=c.onSurfaceVariant)
        }
        Text(if(aviso) if(respuesta)"Consulta respondida" else "Nueva consulta" else x.raw("asunto"),
            style=t.titleMedium,fontWeight=FontWeight.Bold)
        Nota(nombre)
        if(!aviso) Text(x.raw("mensaje"),maxLines=3,
            overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=t.bodyMedium)
        Accion(if(respuesta)"Ver respuesta" else "Abrir consulta",Icons.Default.QuestionAnswer,
            Tono.Azul,fuerte=true,click=abrir)
    }
}

@Composable
internal fun Conversacion(obra:Long,id:Long,nombre:String,rol:UserRole,volver:()->Unit,
    actualizado:(JSONObject)->Unit,
    solicitar:suspend (String,String,JSONObject)->JSONObject={ ruta,verbo,datos ->
        JSONObject(GestionApi.call(ruta,verbo,datos).decodeToString())
    }) {
    val ruta="obras/$obra/consultas/$id"
    val scope=rememberCoroutineScope()
    val lista=rememberLazyListState()
    var hilo by remember(ruta){ mutableStateOf<JSONObject?>(null) }
    var texto by rememberSaveable(ruta){ mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val admin=rol==UserRole.ADMINISTRADOR
    fun ejecutar(verbo:String="GET"){
        if(ocupado)return
        ocupado=true
        error=""
        scope.launch {
            try {
                val nuevo=when(verbo){
                    "POST" -> solicitar("$ruta/respuestas",verbo,JSONObject().put("mensaje",texto.trim()))
                    "PATCH" -> solicitar("$ruta/estado",verbo,JSONObject().put("estado","CERRADA"))
                    else -> solicitar(ruta,"GET",JSONObject())
                }
                require(nuevo.getLong("id")==id && nuevo.getLong("obraId")==obra)
                hilo=nuevo
                actualizado(nuevo)
                if(verbo=="POST"){
                    texto=""
                    lista.requestScrollToItem(nuevo.lista("respuestas").size)
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                error=when(verbo){
                    "POST"->"No pudimos confirmar el envío. Actualiza antes de volver a enviar."
                    "PATCH"->"No se pudo cerrar la consulta. Actualiza e inténtalo otra vez."
                    else->"No pudimos abrir la consulta. Revisa tu conexión y tu acceso a la obra."
                }
            }finally{ocupado=false}
        }
    }
    LaunchedEffect(ruta){ ejecutar() }
    BackHandler { if(!ocupado)volver() }
    if(confirmar) AlertDialog(onDismissRequest={confirmar=false},
        title={Text("¿Cerrar la consulta?")},text={Text("Podrás leer los mensajes, pero ya no se podrán agregar respuestas.")},
        dismissButton={TextButton(onClick={confirmar=false}){Text("Cancelar")}},
        confirmButton={TextButton(onClick={confirmar=false; ejecutar("PATCH")}){Text("Cerrar consulta")}})
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=16.dp)){
        BarraGestion(!ocupado,true,volver){ ejecutar() }
        if(ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        val consulta=hilo ?: return@Column
        val cerrada=consulta.raw("estado")=="CERRADA"
        val respuestas=consulta.lista("respuestas")
        LazyColumn(state=lista,modifier=Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),
            contentPadding=PaddingValues(vertical=12.dp)){
            item {
                Nota(nombre)
                Text(consulta.raw("asunto"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Ficha {
                    Text(if(admin)"Dueño de obra" else "Tu consulta",fontWeight=FontWeight.Bold)
                    Text(consulta.raw("mensaje"))
                    Nota(consulta.dato("fecha"))
                }
            }
            items(respuestas){ r ->
                Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.primaryContainer,
                    modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("Administración",fontWeight=FontWeight.Bold)
                        Text(r.raw("mensaje"))
                        Text(r.dato("fecha"),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                if(cerrada) Nota("Consulta cerrada")
                else {
                    if(!admin && respuestas.isEmpty())Nota("Aún no hay respuesta.")
                    TextButton(enabled=!ocupado,onClick={confirmar=true}){Text("Cerrar consulta")}
                }
            }
        }
        if(admin && !cerrada){
            OutlinedTextField(value=texto,onValueChange={texto=it.take(2000)},enabled=!ocupado,
                label={Text("Escribe tu respuesta")},maxLines=4,modifier=Modifier.fillMaxWidth())
            Button(onClick={ejecutar("POST")},enabled=texto.isNotBlank()&&!ocupado,
                modifier=Modifier.fillMaxWidth().padding(vertical=8.dp),colors=coloresAccion()){Text("Enviar respuesta")}
        }
    }
}
