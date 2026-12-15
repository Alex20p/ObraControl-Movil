package com.quiroz.obras.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.quiroz.obras.ui.main.LocalAbrirPerfil
import com.quiroz.obras.ui.main.PerfilPersonal
import com.quiroz.obras.ui.main.etiquetaUi
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.ui.SharedViewModel
import com.quiroz.obras.ui.consultas.ConsultasScreen
import com.quiroz.obras.ui.dashboard.DashboardScreen
import com.quiroz.obras.ui.evidencias.EvidenciasScreen
import com.quiroz.obras.ui.kardex.KardexScreen
import com.quiroz.obras.ui.main.BarraGestion
import com.quiroz.obras.ui.login.LoginScreen
import com.quiroz.obras.ui.login.RecoverPasswordScreen
import com.quiroz.obras.ui.materiales.MaterialesScreen
import com.quiroz.obras.ui.materiales.MovimientoMaterialScreen
import com.quiroz.obras.ui.notificaciones.NotificacionesScreen
import com.quiroz.obras.ui.obras.ObrasScreen
import com.quiroz.obras.ui.perfil.ReportesPerfilScreen
import com.quiroz.obras.ui.solicitudes.SolicitudesScreen

@Composable
fun AccessDeniedScreen(userRole: UserRole, onBackToDashboard: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Acceso Denegado por Permisos",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tu rol de '${userRole.name}' no posee permisos para acceder a esta sección de la aplicación.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onBackToDashboard) {
                    Text("Volver al Inicio")
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    inicio:Int = 0,
    navController: NavHostController,
    userProfile: UserProfile?,
    modifier: Modifier = Modifier,
    sharedViewModel: SharedViewModel = viewModel(factory = SharedViewModel.Factory),
    onLoginSuccess: () -> Unit = {},
    selectorObras: (@Composable () -> Unit)? = null,
    onLogout: () -> Unit = {}
) {
    val startDestination = when {
        userProfile == null -> Screen.Login.route
        selectorObras != null -> Screen.SelectorObra.route
        else -> Screen.Dashboard.route
    }

    val obra = sharedViewModel.selectedObraId.collectAsState().value
    val nombreObra=sharedViewModel.repository.obras.collectAsState().value.find{it.id==obra}?.nombre.orEmpty()
    CompositionLocalProvider(LocalAbrirPerfil provides {
        navController.navigate(Screen.Perfil.route) { launchSingleTop = true }
    }) {
    NavHost(navController,startDestination,modifier){
        composable(Screen.SelectorObra.route) { selectorObras?.invoke() }
        composable(Screen.Perfil.route) { entry ->
            if (userProfile != null) {
                PerfilPersonal(userProfile.name,userProfile.email,etiquetaUi(userProfile.role.name),nombreObra,
                    volver={ if(navController.currentBackStackEntry == entry) navController.popBackStack() },
                    salir=onLogout)
            }
        }
        composable(Screen.Login.route){LoginScreen(onLoginSuccess){navController.navigate(Screen.RecoverPassword.route)}}
        composable(Screen.RecoverPassword.route){RecoverPasswordScreen{navController.popBackStack()}}
        listOf(Screen.Materiales, Screen.Kardex).forEach { screen ->
            composable(screen.route) { entry ->
                val disponible = userProfile != null && obra != null && userProfile.role != UserRole.PROPIETARIO
                androidx.compose.runtime.LaunchedEffect(obra,disponible,screen){
                    if(disponible)sharedViewModel.cargarAlmacen(obra,screen==Screen.Kardex)
                }
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        BarraGestion(
                            habilitada = true,
                            mostrarActualizar = disponible,
                            volver = {
                                if (navController.currentBackStackEntry == entry) navController.popBackStack()
                            },
                            actualizar = { obra?.let{sharedViewModel.cargarAlmacen(it,screen==Screen.Kardex)} }
                        )
                    }
                    if(disponible && sharedViewModel.cargandoAlmacen.collectAsState().value)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(disponible && sharedViewModel.errorAlmacen.collectAsState().value)
                        Text("No se pudo actualizar todo el almacén. Toca Actualizar.",Modifier.padding(16.dp),
                            color=MaterialTheme.colorScheme.error)
                    when {
                        !disponible -> Text("Selecciona una obra para ver el almacén.", Modifier.padding(16.dp))
                        screen == Screen.Kardex -> KardexScreen(sharedViewModel = sharedViewModel)
                        else -> MaterialesScreen(
                            userRole = requireNotNull(userProfile).role,
                            onRegistrarMovimiento = { navController.navigate(Screen.MovimientoMaterial.route) { launchSingleTop = true } },
                            onVerKardex = { navController.navigate(Screen.Kardex.route) { launchSingleTop = true } },
                            sharedViewModel = sharedViewModel
                        )
                    }
                }
            }
        }
        mapOf(Screen.Dashboard to "",Screen.ReportesPerfil to "Reportes",Screen.Obras to "Obras",
            Screen.MovimientoMaterial to "Movimientos",Screen.Solicitudes to "Solicitudes",
            Screen.Consultas to "Consultas",Screen.Evidencias to "Evidencias",Screen.Notificaciones to "Notificaciones"
        ).forEach { (screen,title)->
            composable(screen.route){ entry ->
                if(userProfile!=null)androidx.compose.runtime.key(obra,userProfile.uid,if(screen==Screen.Dashboard)inicio else 0){
                    com.quiroz.obras.ui.main.Gestion(userProfile,obra,title,sharedViewModel::fetchObras,onLogout,
                        {navController.navigate(Screen.Materiales.route)},{navController.navigate(Screen.Kardex.route)},{if(navController.currentBackStackEntry == entry) navController.popBackStack()},nombreObra)
                }
            }
        }
    }
}
}
