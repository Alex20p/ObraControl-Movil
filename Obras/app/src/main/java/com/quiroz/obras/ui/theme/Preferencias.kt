package com.quiroz.obras.ui.theme

import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

internal enum class Modo(val titulo:String) {
    CLARO("Claro"), OSCURO("Oscuro"), SISTEMA("Sistema")
}

internal data class Preferencias(
    val modo:Modo=Modo.CLARO,
    val textoGrande:Boolean=false,
    val contraste:Boolean=false
)

internal class Apariencia(private val archivo:SharedPreferences?=null) {
    var actual by mutableStateOf(Preferencias(
        Modo.values().find{it.name==archivo?.getString("modo",null)} ?: Modo.CLARO,
        archivo?.getBoolean("grande",false) ?: false,
        archivo?.getBoolean("contraste",false) ?: false
    ))
        private set

    fun guardar(p:Preferencias){
        actual=p
        archivo?.edit()?.putString("modo",p.modo.name)?.putBoolean("grande",p.textoGrande)
            ?.putBoolean("contraste",p.contraste)?.apply()
    }
}

internal val LocalApariencia=compositionLocalOf{Apariencia()}

@Composable internal fun TemaPersonal(ajustes:Apariencia, contenido:@Composable (Boolean)->Unit){
    val p=ajustes.actual
    val oscuro=when(p.modo){
        Modo.CLARO->false
        Modo.OSCURO->true
        Modo.SISTEMA->isSystemInDarkTheme()
    }
    val d=LocalDensity.current
    val escala=if(p.textoGrande)Density(d.density,d.fontScale*1.18f) else d
    CompositionLocalProvider(LocalApariencia provides ajustes,LocalDensity provides escala){
        ObrasTheme(darkTheme=oscuro,altoContraste=p.contraste){contenido(oscuro)}
    }
}
