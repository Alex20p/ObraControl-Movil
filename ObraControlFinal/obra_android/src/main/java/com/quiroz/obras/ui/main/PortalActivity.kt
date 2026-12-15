package com.quiroz.obras.ui.main

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quiroz.obras.data.*
import com.quiroz.obras.data.remote.*
import com.quiroz.obras.di.AppContainer
import com.quiroz.obras.ui.SharedViewModel
import com.quiroz.obras.ui.components.*
import com.quiroz.obras.ui.materiales.MaterialesScreen
import com.quiroz.obras.ui.navigation.Screen
import com.quiroz.obras.ui.theme.*
import kotlinx.coroutines.*
import org.json.*

object Portal {
    internal var perfil: UserProfile? = null
    internal fun activo() = perfil?.takeIf { it.uid == AppContainer.authRepository.currentUser?.uid }
    const val CODE = 2840
    fun abrir(host: Activity, destino:String, obra:String) {
        host.startActivityForResult(Intent(host,PortalActivity::class.java)
            .putExtra("destino",destino).putExtra("obra",obra),CODE)
    }
    // Only expose authorized reads to the two mobile front ends.
    fun leer(host:Activity, tipo:String, id:String, responder:(String)->Unit) {
        (host as ComponentActivity).lifecycleScope.launch {
            val json=try {
                val p=requireNotNull(activo())
                require(p.obrasAutorizadas.any{it.id==id})
                val path="obras/$id/"
                coroutineScope {
                    when(tipo){
                        "resumen" -> {
                            val avisos=async { runCatching{GestionApi.rows("notificaciones/pendientes").size}.getOrDefault(0) }
                            val panel=GestionApi.rows(path+"dashboard").first()
                            JSONObject().put("avance",panel.optJSONObject("avance")?.opt("avanceFisico"))
                                .put("pendientes",panel.opt("solicitudesPendientes")).put("avisos",avisos.await())
                        }
                        "historial" -> {
                            require(p.role!=UserRole.PROPIETARIO)
                            val materiales=async { JSONArray(GestionApi.call(path+"materiales").decodeToString()) }
                            JSONObject().put("filas",JSONArray(GestionApi.call(path+"movimientos").decodeToString()))
                                .put("materiales",materiales.await())
                        }
                        else -> error("Lectura inválida")
                    }
                }.also { require(activo()?.uid==p.uid && activo()?.empresaId==p.empresaId) }
            }catch(e:Exception){JSONObject().put("error",true)}
            responder(json.toString())
        }
    }
}

class PortalActivity:ComponentActivity(){
    private val obra get()=intent.getStringExtra("obra").orEmpty()
    private val destino get()=intent.getStringExtra("destino").orEmpty()
    private var actualizar=false
    private fun terminar(abrir:String=""){
        val p=Portal.activo()
        val opciones=getSharedPreferences("apariencia",MODE_PRIVATE)
        val json=JSONObject().put("abrir",if(actualizar && abrir.isEmpty()) "Actualizar" else abrir)
            .put("modo",opciones.getString("modo","CLARO"))
            .put("grande",opciones.getBoolean("grande",false))
            .put("contraste",opciones.getBoolean("contraste",false))
        if(p!=null){
            json.put("empresa",p.company).put("rol",p.role.name).put("nombre",p.name)
                .put("obras",JSONArray(p.obrasAutorizadas.map{
                    JSONObject().put("id",it.id).put("nombre",it.nombre).put("direccion",it.direccion)
                }))
        }
        setResult(RESULT_OK,Intent().putExtra("datos",json.toString()))
        finish()
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        enableEdgeToEdge()
        val ajustes=Apariencia(getSharedPreferences("apariencia",MODE_PRIVATE))
        val inicial=Portal.activo()
        if(inicial==null || destino=="Acceso" || destino=="Actualizar"){
            if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0 && estadoPermiso()){
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"),101)
            }
            if(AppContainer.authRepository.currentUser==null)lifecycleScope.launch(Dispatchers.IO){ApiClient.prepararAcceso()}
        }
        setContent{
            TemaPersonal(ajustes){oscuro->
                DisposableEffect(oscuro){
                    val bars=WindowCompat.getInsetsController(window,window.decorView)
                    bars.isAppearanceLightStatusBars=!oscuro
                    bars.isAppearanceLightNavigationBars=!oscuro
                    onDispose{}
                }
                if(inicial==null || destino=="Acceso" || destino=="Actualizar"){
                    MainContainer(alEntrar={ perfil ->
                        Portal.perfil=perfil
                        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                            runCatching {
                                val token=com.google.android.gms.tasks.Tasks.await(com.google.firebase.messaging.FirebaseMessaging.getInstance().token)
                                if(Portal.activo()?.uid==perfil.uid) GestionApi.bind(token)
                            }
                        }
                        terminar(if(inicial==null || inicial.empresaId!=perfil.empresaId || inicial.uid!=perfil.uid)"Elegir" else "")
                    })
                } else Detalle(inicial)
            }
        }
    }
    private fun estadoPermiso():Boolean {
        val settings=getSharedPreferences("apariencia",MODE_PRIVATE)
        if(settings.getBoolean("permisoPedido",false))return false
        settings.edit().putBoolean("permisoPedido",true).apply()
        return true
    }
    @Composable private fun Detalle(inicial:UserProfile){
        var perfil by remember{mutableStateOf(inicial)}
        val actual=perfil.obrasAutorizadas.find{it.id==obra}
        val vm:SharedViewModel=viewModel(factory=SharedViewModel.Factory)
        val scope=rememberCoroutineScope()
        var unread by remember{mutableIntStateOf(0)}
        var ficha by remember {mutableStateOf(destino=="Mi perfil")}
        val almacen=destino=="Materiales" && perfil.role!=UserRole.PROPIETARIO && actual!=null
        fun cargar(){if(almacen)vm.cargarAlmacen(obra,false)}
        fun volver(){if(ficha && destino!="Mi perfil")ficha=false else terminar()}
        fun salir(){
            scope.launch {
                withTimeoutOrNull(3000){GestionApi.unbind()}
                AppContainer.authRepository.logout()
                Portal.perfil=null
                ApiClient.seleccionar()
                AppContainer.getSessionManager(this@PortalActivity).clearSession()
                terminar("Acceso")
            }
        }
        LaunchedEffect(Unit){
            vm.iniciar(perfil)
            if(actual!=null)vm.selectObra(obra)
            cargar()
            runCatching{unread=GestionApi.rows("notificaciones/pendientes").size}
        }
        BackHandler{volver()}
        CompositionLocalProvider(LocalConstructora provides perfil,LocalPendientes provides {unread=it},
            LocalActualizarDatos provides {perfil=perfil.copy(telefono=it.telefono);Portal.perfil=perfil},
            LocalCambiarEmpresa provides {terminar("Actualizar")},
            LocalAbrirPerfil provides {ficha=true}){
            Scaffold(topBar={
                if(!ficha)AppTopBar(perfil.company,actual,unread,{terminar("Elegir")},{ficha=true},{terminar("Notificaciones")})
            },bottomBar={
                if(!ficha)RoleBottomBar(perfil.role,when(destino){
                    "Evidencias"->"evidencias"
                    "Reportes"->"reportes_perfil"
                    else->destino.lowercase()
                }){terminar(if(it==Screen.Evidencias)"Evidencias" else it.title)}
            }) { padding->
                Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)){
                    when{
                        ficha->PerfilPersonal(perfil.name,perfil.email,etiquetaUi(perfil.role.name),actual?.nombre.orEmpty(),::volver,::salir)
                        almacen->{
                            Box(Modifier.padding(horizontal=16.dp)){BarraGestion(true,true,::volver,::cargar)}
                            if(vm.cargandoAlmacen.collectAsState().value)LinearProgressIndicator(Modifier.fillMaxWidth())
                            if(vm.errorAlmacen.collectAsState().value)Text("No se pudo actualizar. Toca Actualizar.")
                            MaterialesScreen(perfil.role,{terminar("Movimientos")},{terminar("Kardex")},vm)
                        }
                        else->Gestion(perfil,actual?.id,destino,{actualizar=true},::salir,
                            {terminar("Materiales")},{terminar("Kardex")},::volver,actual?.nombre.orEmpty())
                    }
                }
            }
        }
    }
}