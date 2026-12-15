package com.quiroz.obras.ui.login

internal fun errorCuentaGoogle(escrito: String, elegido: String?): String? {
    val esperado = escrito.trim()
    return when {
        elegido.isNullOrBlank() -> "Google no confirmó el correo de la cuenta. Inténtalo de nuevo."
        esperado.isNotEmpty() && !esperado.equals(elegido.trim(), ignoreCase = true) ->
            "El correo de Google no coincide. Elige $esperado o cambia el correo del formulario."
        else -> null
    }
}
