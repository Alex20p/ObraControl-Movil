package com.quiroz.obras

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import com.quiroz.obras.di.AppContainer
import com.quiroz.obras.data.remote.ApiClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.quiroz.obras.ui.main.MainContainer
import com.quiroz.obras.ui.theme.Apariencia
import com.quiroz.obras.ui.theme.TemaPersonal
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Solapar la consulta con la creación de la primera pantalla.
        val auth = AppContainer.authRepository
        val inicial = auth.currentUser?.uid?.let { uid ->
            uid to lifecycleScope.async(Dispatchers.IO) { auth.fetchUserProfileFromBackend() }
        }
        if (inicial == null) lifecycleScope.launch(Dispatchers.IO) { ApiClient.prepararAcceso() }
        val permissions=mutableListOf<String>()
        if(android.os.Build.VERSION.SDK_INT>=37 && BuildConfig.API_BASE_URL.startsWith("http://10.0.2.2"))
            permissions.add("android.permission.ACCESS_LOCAL_NETWORK")
        if(android.os.Build.VERSION.SDK_INT>=33)permissions.add("android.permission.POST_NOTIFICATIONS")
        val missing=permissions.filter {checkSelfPermission(it)!=android.content.pm.PackageManager.PERMISSION_GRANTED}
        if(missing.isNotEmpty())requestPermissions(missing.toTypedArray(),101)
        enableEdgeToEdge()
        val ajustes=Apariencia(getSharedPreferences("apariencia",MODE_PRIVATE))
        setContent {
            TemaPersonal(ajustes) { oscuro ->
                DisposableEffect(oscuro){
                    val barras=WindowCompat.getInsetsController(window,window.decorView)
                    barras.isAppearanceLightStatusBars=!oscuro
                    barras.isAppearanceLightNavigationBars=!oscuro
                    onDispose{}
                }
                MainContainer(inicial)
            }
        }
    }
}
