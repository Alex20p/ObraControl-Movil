package com.quiroz.obras.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.quiroz.obras.data.repository.ObraRepository
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.data.local.SessionManager
import com.quiroz.obras.data.repository.AuthRepository
import com.quiroz.obras.data.repository.AuthResult
import com.quiroz.obras.ui.components.AppTopBar
import com.quiroz.obras.ui.components.RoleBottomBar
import com.quiroz.obras.ui.navigation.AppNavigation
import com.quiroz.obras.ui.navigation.Screen
import com.quiroz.obras.ui.SharedViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.tasks.await
import com.quiroz.obras.di.AppContainer
import com.quiroz.obras.data.remote.ApiClient
import com.quiroz.obras.data.Empresa

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContainer(inicial: Pair<String, kotlinx.coroutines.Deferred<AuthResult<UserProfile>>>? = null, alEntrar: ((UserProfile) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pendiente = remember(context) { RegistroPendiente(context) }
    val authRepository = AppContainer.authRepository
    val sessionManager = AppContainer.getSessionManager(context)

    var firebaseUser by remember { mutableStateOf(authRepository.currentUser) }
    var userProfile by remember { mutableStateOf<UserProfile?>(null) }
    var isLoadingSession by remember { mutableStateOf(firebaseUser != null) }
    var sessionError by remember { mutableStateOf<String?>(null) }

    var elegir by remember {mutableStateOf(false)}
    var listo by remember {mutableStateOf(false)}
    var opciones by remember { mutableStateOf(emptyList<Empresa>()) }
    val owner = remember(ApiClient.okHttpClient) {
        object : androidx.lifecycle.ViewModelStoreOwner {
            override val viewModelStore = androidx.lifecycle.ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    val sharedViewModel: SharedViewModel = viewModel(viewModelStoreOwner=owner, factory=SharedViewModel.Factory)
    val obras by key(owner) { sharedViewModel.repository.obras.collectAsState() }
    val selectedObraId by key(owner) { sharedViewModel.selectedObraId.collectAsState() }
    val selectedObra = obras.find { it.id == selectedObraId }
    val selector=userProfile!=null && ((elegir && obras.isNotEmpty()) || (selectedObra==null && (obras.isNotEmpty() || userProfile?.role!=UserRole.ADMINISTRADOR)))
    val navController=key(userProfile?.uid,userProfile?.empresaId,userProfile?.role,selectedObraId,selector){rememberNavController()}

    fun salir(){
        scope.launch {
            kotlinx.coroutines.withTimeoutOrNull(3000){com.quiroz.obras.data.remote.GestionApi.unbind()}
            sharedViewModel.salirDeObra()
            authRepository.logout()
            sessionManager.clearSession()
            userProfile=null
        }
    }

    var carga by remember{mutableStateOf<kotlinx.coroutines.Job?>(null)}
    fun loadProfile(empresaId: Long? = null, primera: kotlinx.coroutines.Deferred<AuthResult<UserProfile>>? = null) {
        sharedViewModel.salirDeObra()
        ApiClient.seleccionar()
        opciones = emptyList()
        carga?.cancel()
        listo=false
        userProfile=null
        val uid=authRepository.currentUser?.uid
        if (authRepository.currentUser != null) {
            carga=scope.launch {
                isLoadingSession = true
                sessionError = null
                val result = primera?.await() ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    authRepository.fetchUserProfileFromBackend(empresaId)
                }
                if(!isActive || uid!=authRepository.currentUser?.uid)return@launch
                when (result) {
                    is AuthResult.Success -> {
                        pendiente.borrar()
                        val perfil = result.data
                        if (empresaId == null && perfil.empresas.size > 1) {
                            opciones = perfil.empresas
                        } else {
                            ApiClient.seleccionar(perfil.uid, perfil.empresaId)
                            elegir = perfil.obrasAutorizadas.isNotEmpty()
                            userProfile = perfil
                            scope.launch { sessionManager.clearSession() }
                        }
                    }
                    is AuthResult.Error -> {
                        userProfile = null
                        sessionError = result.message
                    }
                }
                isLoadingSession = false
            }
        } else {
            userProfile = null
            sessionError = null
            isLoadingSession = false
        }
    }

    // La selección previa solo sirve para volver si sigue autorizada tras la recarga.
    var obraAnterior by remember(firebaseUser?.uid) { mutableStateOf<Pair<Long, String>?>(null) }
    var empresaAnterior by remember(firebaseUser?.uid) { mutableStateOf<Long?>(null) }
    var mostrarObras by remember(userProfile?.uid,userProfile?.empresaId,selectedObraId) { mutableStateOf(false) }
    fun actualizarObras() {
        val empresa = userProfile?.empresaId ?: return
        selectedObraId?.let { obraAnterior = empresa to it }
        loadProfile(empresa)
    }
    fun entrarEnObra(id: String) {
        obraAnterior = null
        sharedViewModel.selectObra(id)
        elegir = false
    }

    // Listen to Firebase auth state changes
    DisposableEffect(Unit) {
        val primera = inicial?.takeIf { it.first == firebaseUser?.uid }?.second
        if (firebaseUser != null) loadProfile(primera = primera)
        val listener = FirebaseAuth.AuthStateListener { auth ->
            if (firebaseUser?.uid == auth.currentUser?.uid) return@AuthStateListener
            primera?.cancel()
            elegir = false
            firebaseUser = auth.currentUser
            loadProfile()
        }
        FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose {
            FirebaseAuth.getInstance().removeAuthStateListener(listener)
        }
    }

    var unread by remember(userProfile?.uid,userProfile?.empresaId){mutableIntStateOf(0)}
    LaunchedEffect(userProfile?.uid,userProfile?.empresaId,userProfile?.role,userProfile?.obrasAutorizadas,sharedViewModel){
        val perfil=userProfile
        if(perfil!=null){
            sharedViewModel.iniciar(perfil)
            if(perfil.obrasAutorizadas.isEmpty() && perfil.role==UserRole.ADMINISTRADOR)elegir=false
            listo=true
            runCatching {
                val token=com.google.firebase.messaging.FirebaseMessaging.getInstance().token.await()
                com.quiroz.obras.data.remote.GestionApi.bind(token)
            }
        }
    }
    // Actualizar la campana solo con una sesión activa y la app en primer plano.
    val ciclo=androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(ciclo,userProfile?.uid,userProfile?.empresaId,listo){
        if(userProfile==null || !listo)return@LaunchedEffect
        ciclo.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(isActive){
                try {
                    val cantidad=com.quiroz.obras.data.remote.GestionApi.rows("notificaciones/pendientes").size
                    if(isActive)unread=cantidad
                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                catch(_:Exception){ /* Conservar el contador hasta la próxima lectura. */ }
                kotlinx.coroutines.delay(8 * 60_000L)
            }
        }
    }
    var inicio by remember { mutableIntStateOf(0) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isAuthScreen = currentRoute == Screen.Login.route || currentRoute == Screen.RecoverPassword.route

    CompositionLocalProvider(LocalConstructora provides userProfile,
        LocalPendientes provides { unread=it },
        LocalActualizarDatos provides { datos ->
            userProfile = userProfile?.copy(telefono=datos.telefono)
        },
        LocalCambiarEmpresa provides {
            empresaAnterior = userProfile?.empresaId
            loadProfile()
        }) {
    if (mostrarObras && !selector && userProfile != null && listo) {
        selectedObraId?.let { id ->
            CambiarObra(obras,id,::entrarEnObra,::actualizarObras) { mostrarObras=false }
        }
    }
    Scaffold(
        topBar = {
            if (!isAuthScreen && currentRoute != Screen.Perfil.route && userProfile != null && listo && !selector) {
                AppTopBar(
                    empresa = userProfile!!.company,
                    selectedObra = selectedObra,
                    unreadNotificationsCount = unread,
                    cambiar = { mostrarObras=true },
                    onProfileClick = {
                        navController.navigate(Screen.Perfil.route) { launchSingleTop = true }
                    },
                    onNotificationsClick = {
                        navController.navigate(Screen.Notificaciones.route) { launchSingleTop = true }
                    }
                )
            }
        },
        bottomBar = {
            if (!isAuthScreen && currentRoute != Screen.Perfil.route && userProfile != null && listo && !selector) {
                val activeProfile = userProfile!!
                RoleBottomBar(
                    role = activeProfile.role,
                    currentRoute = currentRoute,
                    onNavigate = { screen ->
                        if(screen==Screen.Dashboard) inicio++
                        navController.navigate(screen.route) {
                            // Una pestaña abre su raíz, incluso si antes se dejó en el historial.
                            popUpTo(navController.graph.startDestinationId)
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        when {
            isLoadingSession || (userProfile!=null && !listo) -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        var demora by remember(carga) { mutableStateOf(false) }
                        LaunchedEffect(carga) { kotlinx.coroutines.delay(4000); demora = true }
                        LinearProgressIndicator(Modifier.width(180.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (demora) "El servidor está tardando en responder.\nSeguimos conectando…" else "Preparando tu cuenta…",
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            sessionError?.startsWith("Solicita") == true && firebaseUser != null -> {
                val usuario = requireNotNull(firebaseUser)
                key(usuario.uid) {
                    AltaConstructora(usuario.email.orEmpty(), Modifier.padding(innerPadding),
                        datos = pendiente.leer(usuario.uid),
                        salir = { pendiente.borrar(); authRepository.logout() }, actualizar = { loadProfile() },
                        crear = { datos ->
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                ApiClient.Conexion(usuario.uid, null).api.crearConstructora(datos).code()
                            }
                        })
                }
            }
            sessionError != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if(sessionError=="Verifica tu correo")"Verifica tu correo" else "No pudimos conectar",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if(sessionError=="Verifica tu correo") "Toca Enviar verificación. Abre el enlace que llegará a "+firebaseUser?.email.orEmpty()+" y vuelve aquí para continuar." else "Revisa tu conexión o vuelve a iniciar sesión.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (sessionError=="Verifica tu correo") {
                                var aviso by remember { mutableStateOf("") }
                                Button(enabled=aviso.isEmpty(),onClick={
                                    aviso="Enviando…"
                                    scope.launch {
                                        aviso=try {
                                            requireNotNull(firebaseUser).sendEmailVerification().await()
                                            "Revisa tu bandeja de entrada."
                                        } catch (_: Exception) { "No se pudo enviar. Vuelve a intentarlo en unos minutos." }
                                    }
                                }) { Text("Enviar verificación") }
                                if(aviso.isNotEmpty()) Text(aviso)
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pendiente.borrar()
                                        authRepository.logout()
                                        scope.launch { sessionManager.clearSession() }
                                        sessionError = null

                                    }
                                ) {
                                    Text("Cambiar cuenta")
                                }
                                Button(
                                    onClick = { loadProfile() }
                                ) {
                                    Text(if(sessionError=="Verifica tu correo") "Ya verifiqué mi correo" else "Reintentar")
                                }
                            }
                        }
                    }
                }
            }
            opciones.isNotEmpty() -> {
                val previa = empresaAnterior?.takeIf { id -> opciones.any { it.id == id } }
                fun seleccionar(id: Long) {
                    if (id != empresaAnterior) obraAnterior = null
                    empresaAnterior = null
                    loadProfile(id)
                }
                SelectorConRegreso(Modifier.padding(innerPadding), previa, ::seleccionar) {
                    Constructoras(opciones, seleccionar = ::seleccionar, salir = ::salir)
                }
            }
            else -> {
                val perfil = userProfile
                val previa = obraAnterior?.takeIf { (empresa, id) ->
                    empresa == perfil?.empresaId && obras.any { it.id == id }
                }?.second
                if (alEntrar != null && perfil != null && listo) {
                    LaunchedEffect(perfil) { alEntrar(perfil) }
                } else AppNavigation(
                    selectorObras = if (selector && perfil != null) {
                        {
                            MisObras(perfil, obras, elegir = ::entrarEnObra,
                                actualizar = { loadProfile(perfil.empresaId) }, salir = ::salir,
                                volver = previa?.let { id -> { entrarEnObra(id) } })
                        }
                    } else null,
                    inicio = inicio,
                    navController = navController,
                    userProfile = userProfile,
                    modifier = Modifier.padding(innerPadding).then(
                        if(currentRoute == Screen.RecoverPassword.route || currentRoute == Screen.Perfil.route) Modifier.consumeWindowInsets(innerPadding) else Modifier
                    ),
                    sharedViewModel = sharedViewModel,
                    onLoginSuccess = {},
                    onLogout = ::salir
                )
            }
        }
    }
}
}

@Composable
private fun <T : Any> SelectorConRegreso(
    modifier: Modifier, anterior: T?, elegir: (T) -> Unit, contenido: @Composable () -> Unit
) {
    Column(modifier.fillMaxSize()) {
        if (anterior != null) {
            androidx.activity.compose.BackHandler { elegir(anterior) }
            Box(Modifier.padding(horizontal = 16.dp)) {
                BarraGestion(true, false, { elegir(anterior) }, {})
            }
        }
        contenido()
    }
}
