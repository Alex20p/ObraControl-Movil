package com.quiroz.obras.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xff89b7ff),
    onPrimary = Color(0xff071933),
    primaryContainer = Color(0xff203451),
    onPrimaryContainer = Color(0xffe2eeff),
    secondary = Color(0xffaabfdd),
    onSecondary = Color(0xff101b2a),
    secondaryContainer = Color(0xff272e3b),
    onSecondaryContainer = Color(0xffe7edf8),
    tertiary = Color(0xff9fd7cf),
    onTertiary = Color(0xff082623),
    error = Color(0xffff999d),
    onError = Color(0xff530717),
    errorContainer = Color(0xff3b2229),
    onErrorContainer = Color(0xffffdadc),
    background = Color(0xff0c0e12),
    onBackground = Color(0xfff5f6fa),
    surface = Color(0xff191c22),
    onSurface = Color(0xfff5f6fa),
    surfaceVariant = Color(0xff292e36),
    onSurfaceVariant = Color(0xffb6bdcb),
    surfaceContainerLowest = Color(0xff08090b),
    surfaceContainerLow = Color(0xff13161b),
    surfaceContainer = Color(0xff191c22),
    surfaceContainerHigh = Color(0xff22262e),
    surfaceContainerHighest = Color(0xff303640),
    outlineVariant = Color(0xff444D60),
    outline = Color(0xff88909f)
)

internal val ColorScheme.noche:Boolean get()=background.luminance()<.4f
internal val ColorScheme.accion:Color get()=if(noche && background!=Color.Black)Color(0xff2363da) else primary
internal val ColorScheme.sobreAccion:Color get()=if(noche && background!=Color.Black)Color.White else onPrimary

@Composable internal fun coloresAccion():ButtonColors{
    val c=MaterialTheme.colorScheme
    return ButtonDefaults.buttonColors(containerColor=c.accion,contentColor=c.sobreAccion)
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1856BE),
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFE8F0FF),
    onPrimaryContainer = DarkBlue,
    secondary = Color(0xFF345D94),
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE8F0FF),
    onSecondaryContainer = Color(0xFF183966),
    tertiary = Color(0xFF476181),
    onTertiary = PureWhite,
    error = CriticalAlertRed,
    onError = PureWhite,
    background = LightBackground,
    onBackground = Color(0xFF0F172A),
    surface = PureWhite,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color(0xFFC6D3E4),
    surfaceContainerHigh = PureWhite,
    surfaceContainer = PureWhite,
    outline = Color(0xFF8290A4)
)

@Composable
fun ObrasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    altoContraste: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val accesible=when{
        !altoContraste->colorScheme
        darkTheme->colorScheme.copy(
            background=Color.Black,surface=Color(0xff101827),onBackground=Color.White,
            onSurface=Color.White,onSurfaceVariant=Color.White,primary=Color(0xffd4e7ff),
            onPrimary=Color.Black,outline=Color.White,outlineVariant=Color(0xff9eb6d6),
            error=Color(0xffffc1ba))
        else->colorScheme.copy(
            background=Color(0xffeef3fb),onBackground=Color.Black,onSurface=Color.Black,
            onSurfaceVariant=Color(0xff111827),primary=Color(0xff00327e),
            outline=Color.Black,outlineVariant=Color(0xff566985),error=Color(0xff971616))
    }
    MaterialTheme(
        colorScheme = accesible,
        typography = Typography,
        content = content
    )
}
