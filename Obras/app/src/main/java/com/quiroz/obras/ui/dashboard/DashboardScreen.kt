package com.quiroz.obras.ui.dashboard

import androidx.compose.runtime.Composable
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.ui.SharedViewModel
import com.quiroz.obras.ui.navigation.Screen

@Composable
fun DashboardScreen(
    userProfile: UserProfile,
    sharedViewModel: SharedViewModel,
    onNavigate: (Screen) -> Unit
) {
    when (userProfile.role) {
        UserRole.ADMINISTRADOR -> AdminDashboardView(
            userProfile = userProfile,
            sharedViewModel = sharedViewModel,
            onNavigate = onNavigate
        )
        UserRole.ALMACENERO -> AlmaceneroDashboardView(
            userProfile = userProfile,
            sharedViewModel = sharedViewModel,
            onNavigate = onNavigate
        )
        UserRole.PROPIETARIO -> PropietarioDashboardView(
            userProfile = userProfile,
            sharedViewModel = sharedViewModel,
            onNavigate = onNavigate
        )
    }
}
