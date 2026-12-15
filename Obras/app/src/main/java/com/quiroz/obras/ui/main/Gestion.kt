package com.quiroz.obras.ui.main

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.tasks.await
import android.graphics.BitmapFactory
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.data.remote.GestionApi
import kotlinx.coroutines.*
import org.json.*
import java.util.UUID

private fun JSONArray.strings()=List(length()){getString(it)}
private fun JSONArray.objects()=List(length()){getJSONObject(it)}
@Composable
fun Gestion(profile:UserProfile, obra:String?, initial:String, refresh:()->Unit, logout:()->Unit, inventory:()->Unit, ledger:()->Unit, exit:()->Unit, nombreObra:String){
    val context=LocalContext.current
    val pendientes=LocalPendientes.current
    var conversacion by remember(obra,profile.uid,profile.empresaId){mutableStateOf<JSONObject?>(null)}
    fun nombreDe(id:Long)=profile.obrasAutorizadas.firstOrNull{it.id==id.toString()}?.nombre
        ?: if(obra==id.toString())nombreObra else "Otra obra"
    val scope=rememberCoroutineScope()
    val config=remember { JSONObject(context.assets.open("gestion.json").bufferedReader().use{it.readText()}) }
    val code=when(profile.role){
        UserRole.ADMINISTRADOR -> "I"
        UserRole.ALMACENERO -> "A"
        UserRole.PROPIETARIO -> "P"
    }
    val menu=remember(obra,code){config.getJSONArray("menu").objects().filter{it.getString("roles").contains(code)&&(obra!=null||it.getString("path").startsWith("/"))}}
    var todas by androidx.compose.runtime.saveable.rememberSaveable(obra,profile.empresaId){mutableStateOf(true)}
    var exito by remember { mutableStateOf("") }
    // Al volver del perfil recuperar solo secciones autorizadas del menú actual.
    val seccionGuardada = androidx.compose.runtime.saveable.Saver<JSONObject?, String>(
        save = { it?.raw("name") ?: "" },
        restore = { nombre -> menu.firstOrNull { it.raw("name") == nombre } }
    )
    var section by androidx.compose.runtime.saveable.rememberSaveable(stateSaver=seccionGuardada) {
        mutableStateOf(menu.firstOrNull{it.getString("name")==initial})
    }
    var anterior by androidx.compose.runtime.saveable.rememberSaveable(stateSaver=seccionGuardada) {
        mutableStateOf<JSONObject?>(null)
    }
    var action by remember { mutableStateOf<JSONObject?>(null) }
    var row by remember { mutableStateOf(JSONObject()) }
    var rows by remember { mutableStateOf(listOf<JSONObject>()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var uuid by remember { mutableStateOf("") }
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var nombres by remember{mutableStateOf(emptyMap<String,String>())}
    var refs by remember{mutableStateOf(emptyMap<String,List<JSONObject>>())}
    val adicionales=remember { mutableStateListOf<Long>() }
    val values=remember {mutableStateMapOf<String,String>()}
    fun url(p:String)=if(p.startsWith("/"))p.drop(1) else "obras/$obra/$p"
    fun options(k:String)=config.getJSONObject("options").optJSONArray(k)?.strings().orEmpty().filterNot{k=="informe"&&it in config.getJSONObject("restricted").getJSONArray(code).strings()}
    fun runTask(block:suspend ()->Unit){
        if(busy)return
        busy=true
        error=""
        scope.launch{
            try{block()}catch(e:CancellationException){throw e}
            catch(e:Exception){error=when{
                e is NumberFormatException -> "Revisa las cantidades y los importes."
                e is IllegalArgumentException && e.message?.startsWith("Completa")==true -> e.message.orEmpty()
                e.message=="Máximo 5 MB" -> "Elige una foto de hasta 5 MB."
                e is com.quiroz.obras.data.remote.Aviso -> textoSeguro(e.message.orEmpty())
                else -> "No pudimos completar la operación. Revisa tu conexión e inténtalo otra vez."
            }}
            finally{busy=false}
        }
    }
    suspend fun load(m:JSONObject){
        val path=m.getString("path")
        val lookups=buildMap<String,String>{
            if(path in listOf("dashboard","movimientos","solicitudes") && code!="P")put("m","materiales")
            if(path in listOf("dashboard","presupuesto/detalles","resumen-financiero","gastos")&&code!="A")put("p","partidas")
            if(path in listOf("avances","evidencias"))put("a","cronograma")
        }
        coroutineScope {
            val datos=async { GestionApi.rows(if(path=="consultas" && code=="I") "consultas" else url(path)) }
            val referencias=lookups.map{(prefix,p)->async{
                try{GestionApi.rows(url(p)).associate{prefix+it.raw("id") to it.dato("nombre")}}
                catch(e:java.io.IOException){emptyMap()}
            }}
            val nuevos=datos.await()
            nombres=referencias.awaitAll().flatMap{it.entries}.associate{it.toPair()}
            rows=nuevos
            if(path=="/notificaciones")pendientes(nuevos.count{!it.optBoolean("leida")})
        }
    }
    LaunchedEffect(section){rows=emptyList();section?.let{runTask{load(it)}}}
    var resumen by remember(profile.uid,profile.role,obra){mutableStateOf<JSONObject?>(null)}
    LaunchedEffect(section,obra,profile.uid,profile.role){
        if(section==null && obra!=null && menu.any{it.raw("path")=="dashboard"}){
            resumen=try{GestionApi.rows(url("dashboard")).firstOrNull()}
            catch(e:CancellationException){throw e}
            catch(_:Exception){null}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val file=bytes
        if(uri!=null&&file!=null)runTask{
            withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(file)}}
            bytes=null
            action=null
        }
    }
    var entrega by remember(profile.uid,obra) { mutableStateOf<Pair<String,String>?>(null) }
    entrega?.let { (correo,clave) ->
        AlertDialog(onDismissRequest={}, title={Text("Clave temporal")},
            properties=androidx.compose.ui.window.DialogProperties(securePolicy=androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
            text={ Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(correo)
                Text(clave,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                Text("Entrégala en privado. Se muestra una sola vez y vence en 24 horas. Al entrar con su correo y esta clave, la persona elegirá su contraseña.")
            } }, confirmButton={TextButton(onClick={entrega=null}){Text("Listo")}})
    }
    suspend fun emitir(ruta:String,correo:String,datos:JSONObject) {
        val respuesta=JSONObject(GestionApi.call("$ruta/temporal","POST",datos).decodeToString())
        val clave=respuesta.optString("temporal")
        if(clave.isNotBlank()){
            entrega=correo to clave
            exito="Acceso preparado para $correo."
        }else exito=when(respuesta.optString("estado")){
            "ASIGNADO" -> "Listo. $correo ya tiene acceso a la obra."
            "EXISTENTE" -> "Falta verificar el correo. Pídele que entre con Google o confirme su correo al iniciar sesión."
            else -> "Actualiza la lista para comprobar el acceso."
        }
    }
    fun submit(uri:Uri?=null)=runTask{
        val a=action?:return@runTask
        if(!permiteAccion(profile,obra,a,if(a.optBoolean("row"))row else null)){
            error="Esta acción no está disponible para tu cuenta."
            return@runTask
        }
        val verb=a.getString("verb")
        val raw=a.getString("path")
        var path=url(raw).replace("{id}",row.optString("id")).replace("{uid}",Uri.encode(row.optString("uid")))
        val data=JSONObject()
        for(field in a.getJSONArray("fields").strings()){
            val k=field.removeSuffix("?")
            val v=values[k].orEmpty().trim()
            if(v.isEmpty()&&field.endsWith("?"))continue
            require(v.isNotEmpty()){"Completa "+etiquetaUi(k)}
            when {
                k in config.getJSONArray("numbers").strings()->data.put(k,v.replace(',','.').toBigDecimal())
                k=="activo"||k=="visible"->data.put(k,v.toBoolean())
                else->data.put(k,v)
            }
        }
        if(raw=="invitaciones"){
            val telefono=data.optString("telefono")
            if(telefono.isNotBlank() && !telefono.matches(Regex("[+0-9 ()-]{6,24}"))){
                error="Revisa el número de teléfono."
                return@runTask
            }
            val correo=data.getString("correo").trim().lowercase()
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()){
                error="Escribe un correo válido.";return@runTask
            }
            val usuarios=GestionApi.rows("usuarios")
            val mensaje=comprobarAcceso(correo,data.getString("rolInvitado"),profile,usuarios)
            if(mensaje!=null){error=mensaje;return@runTask}
            val existente=usuarios.firstOrNull{it.raw("correo").equals(correo,true)}
            if(existente==null){
                if(rows.any{it.raw("correo").equals(correo,true) && runCatching{
                    java.time.OffsetDateTime.parse(it.raw("vence")).isAfter(java.time.OffsetDateTime.now())
                }.getOrDefault(false)}){
                    error="Este correo ya tiene una invitación para esta obra. Abre su tarjeta en Accesos pendientes."
                    return@runTask
                }
                data.put("correo",correo).put("obras",JSONArray(adicionales.toList()))
                emitir(path,correo,data)
            }else{
                val uid=Uri.encode(existente.getString("uid"))
                for (id in listOf(requireNotNull(obra).toLong()) + adicionales.toList()) {
                    GestionApi.call("obras/$id/asignaciones/$uid","PUT")
                }
                exito="$correo ya tiene acceso a las obras seleccionadas."
            }
        }else if(raw.endsWith("/reenviar")){
            emitir(path.removeSuffix("/reenviar"),row.raw("correo"),data)
        }else when(verb){
            "FILE"->{
                path+="/"+data.remove("informe")+"?"+data.keys().asSequence().joinToString("&"){it+"="+Uri.encode(data.getString(it))}
                bytes=GestionApi.call(path)
                save.launch("ObraControl-"+values["informe"]+"."+data.getString("formato"))
                return@runTask
            }
            "IMAGE"->{
                val file=GestionApi.call(path)
                preview=withContext(Dispatchers.Default){requireNotNull(BitmapFactory.decodeByteArray(file,0,file.size))}
            }
            "UPLOAD"->{
                val file=withContext(Dispatchers.IO){
                    requireNotNull(context.contentResolver.openInputStream(requireNotNull(uri))).use{input->
                        val out=java.io.ByteArrayOutputStream()
                        val buf=ByteArray(8192)
                        while(true){
                            val n=input.read(buf)
                            if(n<0)break
                            require(out.size()+n<=5242880){"Máximo 5 MB"}
                            out.write(buf,0,n)
                        }
                        out.toByteArray()
                    }
                }
                GestionApi.call(path,"POST",data,file)
            }
            else->{
                if(raw=="solicitudes")data.put("detalles",JSONArray().put(JSONObject().put("materialId",data.remove("materialId")).put("cantidad",data.remove("cantidad"))))
                if(a.has("tipo"))data.put("tipo",a.getString("tipo"))
                if(a.has("tipo")||raw.endsWith("/atender"))data.put("solicitudId",uuid)
                if(raw=="avances")data.put("actividadId",row.getLong("id"))
                if(raw.startsWith("consultas/")&&verb=="PATCH")data.put("estado","CERRADA")
                if(raw.endsWith("/activo"))path+="?activo="+data.remove("activo")
                GestionApi.call(path,verb,data)
            }
        }
        action=null
        if(raw.startsWith("/obras")) refresh()
        load(requireNotNull(section))
    }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){if(it!=null)submit(it)}
    @Composable fun buttons(x:JSONObject?=null){
        section?.getJSONArray("actions")?.objects()?.filter{
            permiteAccion(profile,obra,it,x)
        }?.forEach{a->
            val abrir:()->Unit={
                error=""
                exito=""
                row=x?:JSONObject()
                adicionales.clear()
                values.clear()
                uuid=UUID.randomUUID().toString()
                a.getJSONArray("fields").strings().forEach { field->
                    val k=field.removeSuffix("?")
                    values[k]=when{
                        k=="rolInvitado"->""
                        !row.isNull(k)&&(a.getString("verb")=="PUT"||k in listOf("activo","estado","rol"))->row.raw(k)
                        else->options(k).firstOrNull().orEmpty()
                    }
                }
                action=a
                refs=emptyMap()
                val needed=a.getJSONArray("fields").strings().map{it.removeSuffix("?")}.filter{it in referencias}
                if(needed.isNotEmpty())runTask{
                    for(k in needed)refs=refs+(k to GestionApi.rows(url(referencias.getValue(k))))
                }
            }
            when {
                a.raw("path")=="invitaciones" -> Accion("Agregar persona",Icons.Default.PersonAdd,Tono.Azul,
                    Modifier.fillMaxWidth(),fuerte=true,habilitado=!busy,click=abrir)
                a.raw("path").endsWith("/reenviar") && x!=null -> {
                    if(x.raw("envio")=="TEMPORAL") {
                        Accion("Generar otra clave",Icons.Default.Refresh,Tono.Azul,habilitado=!busy,click=abrir)
                    } else {
                        Accion("Activar acceso",Icons.Default.PersonAdd,Tono.Azul,fuerte=true,habilitado=!busy) {
                            exito=""
                            runTask {
                                emitir(url("invitaciones/"+x.getLong("id")),x.raw("correo"),JSONObject())
                                load(requireNotNull(section))
                            }
                        }
                    }
                }
                else -> Opcion(a.getString("label"),enabled=!busy,click=abrir)
            }
        }
    }
    fun cambiarSeccion(path: String) {
        if (busy) return
        val destino = menu.find { it.raw("path") == path } ?: return
        anterior = if (destino === anterior) null else section
        section = destino
        rows = emptyList()
        exito = ""
        error = ""
    }
    fun back(){
        if(busy)return
        error=""
        exito=""
        when{
            preview!=null->preview=null
            action!=null->action=null
            anterior!=null->{section=anterior;anterior=null;rows=emptyList()}
            else->if(initial.isNotEmpty())exit() else {section=null;rows=emptyList()}
        }
    }
    BackHandler(section!=null){back()}
    val grupoInicio = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val listaInicio = rememberLazyListState()
    val m=section
    val act=action
    conversacion?.let { origen ->
        val aviso=m?.raw("path")=="/notificaciones"
        val proyecto=origen.getLong("obraId")
        val consulta=if(aviso)requireNotNull(idConsulta(origen.raw("mensaje"))) else origen.getLong("id")
        var lecturaSolicitada by remember(origen){mutableStateOf(origen.optBoolean("leida"))}
        Conversacion(proyecto,consulta,origen.raw("nombreObra").ifBlank{nombreDe(proyecto)},profile.role,{conversacion=null},{ detalle ->
            if(!aviso){
                rows=rows.map{if(it.raw("id")==origen.raw("id"))detalle.put("nombreObra",origen.raw("nombreObra")) else it}
            }else if(!lecturaSolicitada){
                lecturaSolicitada=true
                scope.launch {
                    try {
                        GestionApi.call("notificaciones/"+origen.getLong("id")+"/leida","PATCH")
                        if(section===m){
                            rows=rows.map{if(it.raw("id")==origen.raw("id"))JSONObject(it.toString()).put("leida",true) else it}
                            pendientes(rows.count{!it.optBoolean("leida")})
                        }
                    }catch(e:CancellationException){throw e}
                    catch(_:java.io.IOException){if(section===m)error="No se pudo marcar el aviso como leído."}
                }
            }
        })
        return
    }
    if (m == null && initial.isNotEmpty()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            BarraGestion(true, false, exit, {})
            Nota("Esta sección no está disponible. Selecciona una obra para continuar.")
        }
        return
    }
    if(act!=null && act.raw("path").substringBefore("/{id}")=="materiales"){
        com.quiroz.obras.ui.materiales.AltaMaterial(values,
            opcionesDe("categoriaId",refs["categoriaId"].orEmpty(),"",nombres),
            busy,error,::back,{submit()},act.raw("verb")=="PUT",true)
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=16.dp)){
        if(m!=null)BarraGestion(!busy,act==null&&preview==null,{back()},{runTask{if(m.raw("path")=="/obras")refresh();load(m)}})

        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        key(m,act){
            LazyColumn(state = if (m == null) listaInicio else rememberLazyListState(),
                verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=10.dp,bottom=28.dp)){
                if(m==null){
                    item{Inicio(menu,profile.email,etiquetaUi(profile.role.name),obra!=null,{section=it},inventory,ledger,logout,profile.role,nombreObra,profile.name,resumen,grupoInicio)}
                }else if(preview!=null){
                    item{preview?.let{Image(it.asImageBitmap(),"Foto de la obra",Modifier.fillMaxWidth())}}
                }else if(act!=null && act.raw("path").substringBefore("/{id}")=="materiales"){
                    item{Nota(nombreObra)}
                }else if(act?.raw("path")=="invitaciones"){
                    item { FormularioInvitacion(profile,obra,nombreObra,values,adicionales,busy) { submit() } }
                }else if(act?.raw("verb") == "FILE" && act.raw("path") == "reportes"){
                    item {
                        FormularioReporte(values, options("informe").associateWith(::etiquetaUi),
                            options("formato").associateWith(::etiquetaUi),
                            opcionesDe("materialId", refs["materialId"].orEmpty(), "", nombres), busy) { submit() }
                    }
                }else if(act!=null){
                    val upload=act.getString("verb")=="UPLOAD"
                    val fields=act.getJSONArray("fields").strings().filterNot{it=="uidConfirmado?"}
                    item{
                        Text(act.getString("label"),style=MaterialTheme.typography.headlineSmall)
                        Nota(listOf("nombre","correo","asunto","descripcion","partida").firstNotNullOfOrNull{row.dato(it).takeIf(String::isNotBlank)}.orEmpty())
                        when(act.raw("path")){
                            "/usuarios/{uid}"->Nota("El cambio de rol retira las obras de esta constructora. Vuelve a asignarlas después. Los administradores ven todas las obras de la empresa.")
                            "/usuarios/{uid}/estado"->Nota("Se bloqueará su acceso solo a esta constructora.")
                            "asignaciones/{uid}"->Nota(nombreObra)
                            "invitaciones/{id}/reenviar"->Nota("La clave anterior dejará de funcionar. Entrega la nueva clave en privado.")
                            "/usuarios"->Nota("Solo para una cuenta que ya verificó su correo. Para alguien nuevo, usa Dar acceso al equipo en Inicio.")
                        }
                        if(upload)Nota("Describe lo que se ve y elige una foto de hasta 5 MB.")
                    }
                    items(fields){field->
                        val k=field.removeSuffix("?")
                        val choices=if(k in referencias)opcionesDe(k,refs[k].orEmpty(),values["materialId"].orEmpty(),nombres)
                            else options(k).associateWith(::etiquetaUi)
                        Campo(field,values[k].orEmpty(),choices,k in config.getJSONArray("numbers").strings()){v->
                            values[k]=v
                            if(k=="materialId"){
                                values.remove("salidaId")
                                values["saldoEsperado"]=refs[k]?.find{it.raw("id")==v}?.raw("stockActual").orEmpty()
                            }
                        }
                    }
                    item{
                        Button(colors=coloresAccion(),modifier=Modifier.fillMaxWidth(),enabled=!busy,onClick={
                            if(upload && values["descripcion"].isNullOrBlank())error="Describe la foto antes de continuar."
                            else if(upload)pick.launch("image/*") else submit()
                        }){Text(when{
                            act.raw("path").endsWith("/reenviar")->"Generar otra clave"
                            upload->"Elegir foto y subir"
                            fields.isEmpty()->"Confirmar"
                            act.getString("verb")=="FILE"->"Descargar reporte"
                            else->"Guardar"
                        })}
                    }
                }else{
                    val path=m.getString("path")
                    item{Text(if(path=="invitaciones")"Dar acceso al equipo" else m.getString("name"),style=MaterialTheme.typography.headlineSmall)}
                    if(exito.isNotBlank())item{Text(exito,color=Tono.Verde.color())}
                    if(path=="/usuarios"&&obra!=null)item{
                        Accion("Dar acceso al equipo", Icons.Default.PersonAdd, Tono.Azul,
                            Modifier.fillMaxWidth(), fuerte = true, habilitado = !busy) { cambiarSeccion("invitaciones") }
                    }
                    if(m.lista("actions").any{!it.getBoolean("row")&&it.getString("roles").contains(code)})
                        item{
                            if(path=="movimientos"){
                                var show by remember{mutableStateOf(initial=="Movimientos")}
                                Column{
                                    Button(colors=coloresAccion(),onClick={show=!show}){Text(if(show)"Cerrar opciones" else "Registrar movimiento")}
                                    if(show)buttons()
                                }
                            }else Column(verticalArrangement=Arrangement.spacedBy(4.dp)){buttons()}
                        }
                    if(path=="invitaciones")item{
                        Accion("Ver equipo",Icons.Default.Group,Tono.Azul,
                            Modifier.fillMaxWidth(),habilitado=!busy){ cambiarSeccion("/usuarios") }
                        if(!busy)Text(if(rows.isEmpty())"Sin accesos pendientes" else "Accesos pendientes",
                            modifier=Modifier.padding(top=12.dp),style=MaterialTheme.typography.titleMedium)
                    }
                    val bandeja=path=="consultas" && code=="I"
                    if(bandeja)item{
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            FilterChip(selected=todas,onClick={todas=true},label={Text("Todas las obras")})
                            FilterChip(selected=!todas,onClick={todas=false},label={Text("Esta obra")})
                        }
                    }
                    val visibles=if(bandeja&&!todas)rows.filter{it.raw("obraId")==obra} else rows
                    if(path!="invitaciones"&&visibles.isEmpty()&&!busy&&error.isBlank())item{
                        Nota(if(path=="consultas")"Aún no hay consultas." else "Todavía no hay registros.")
                    }
                    items(visibles){x->
                        val aviso=path=="/notificaciones" && idConsulta(x.raw("mensaje"))!=null
                        if((path=="consultas" || aviso) && code!="A" && x.optLong("obraId")>0 && x.optLong("id")>0){
                            TarjetaConsulta(x,aviso,x.raw("nombreObra").ifBlank{nombreDe(x.getLong("obraId"))}){
                                if(!busy){error="";conversacion=x}
                            }
                        }else if(path in listOf("dashboard","resumen-financiero","resumen-avance")){
                            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){Resumen(x,path,nombres)}
                        }else Registro(x,path,nombres){
                            if(m.optBoolean("detail")&&!x.has("detalles")&&!x.has("respuestas"))OutlinedButton(enabled=!busy,onClick={runTask{
                                val detail=GestionApi.rows(url(path)+"/"+x.getLong("id")).first()
                                val merged=JSONObject(x.toString())
                                detail.keys().forEach{merged.put(it,detail.get(it))}
                                rows=rows.map{if(it===x)merged else it}
                            }}){Text(if(path=="consultas")"Ver respuestas" else "Ver materiales")}
                            if(path in listOf("/usuarios","asignaciones")&&x.raw("uid")==profile.uid)Nota("Esta es tu cuenta. Tu rol y tu acceso están protegidos.")
                            buttons(x)
                        }
                    }
                }
            }
        }
    }
}


@Composable
internal fun BarraGestion(habilitada: Boolean, mostrarActualizar: Boolean, volver: () -> Unit, actualizar: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Accion("Volver", Icons.AutoMirrored.Filled.ArrowBack, Tono.Azul,
            habilitado = habilitada, click = volver, compacta = true)
        if (mostrarActualizar) {
            Accion("Actualizar", Icons.Default.Refresh, Tono.Azul,
                habilitado = habilitada, click = actualizar, compacta = true)
        }
    }
}
