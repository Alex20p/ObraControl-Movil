package com.quiroz.obras.ui.components

import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.ui.navigation.Screen

@Composable
fun RoleBottomBar(
    role: UserRole,
    currentRoute: String?,
    onNavigate: (Screen) -> Unit
) {
    val items = when (role) {
        UserRole.ADMINISTRADOR -> listOf(
            Screen.Dashboard,
            Screen.Obras,
            Screen.Materiales,
            Screen.Evidencias,
            Screen.ReportesPerfil
        )
        UserRole.ALMACENERO -> listOf(
            Screen.Dashboard,
            Screen.Materiales,
            Screen.Solicitudes,
            Screen.Kardex,
            Screen.ReportesPerfil
        )
        UserRole.PROPIETARIO -> listOf(
            Screen.Dashboard,
            Screen.Evidencias,
            Screen.Consultas,
            Screen.ReportesPerfil
        )
    }

    Column {
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        items.forEach { screen ->
            val selected = currentRoute == screen.route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(screen) },
                icon = {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,letterSpacing=0.sp
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.sobreAccion,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.accion
                )
            )
        }
    }
}

}
