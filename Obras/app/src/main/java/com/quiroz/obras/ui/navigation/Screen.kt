package com.quiroz.obras.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector = Icons.Default.Dashboard) {
    object Splash : Screen("splash", "Cargando", Icons.Default.Apartment)
    object Login : Screen("login", "Iniciar Sesión", Icons.Default.Lock)
    object RecoverPassword : Screen("recover_password", "Recuperar Clave", Icons.Default.Key)

    // Dashboards / Main tabs
    object Perfil : Screen("perfil", "Mi perfil", Icons.Default.Person)
    object SelectorObra : Screen("mis_obras", "Mis obras", Icons.Default.Apartment)
    object Dashboard : Screen("dashboard", "Inicio", Icons.Default.Dashboard)
    object Obras : Screen("obras", "Obras", Icons.Default.Apartment)
    object Materiales : Screen("materiales", "Materiales", Icons.Default.Inventory2)
    object MovimientoMaterial : Screen("movimiento_material", "Reg. Movimiento", Icons.Default.SwapVert)
    object Kardex : Screen("kardex", "Kardex", Icons.AutoMirrored.Filled.ReceiptLong)
    object Solicitudes : Screen("solicitudes", "Solicitudes", Icons.AutoMirrored.Filled.Assignment)
    object Evidencias : Screen("evidencias", "Fotos", Icons.Default.PhotoCamera)
    object Consultas : Screen("consultas", "Consultas", Icons.Default.QuestionAnswer)
    object Notificaciones : Screen("notificaciones", "Notificaciones", Icons.Default.Notifications)
    object ReportesPerfil : Screen("reportes_perfil", "Reportes", Icons.Default.BarChart)
}
