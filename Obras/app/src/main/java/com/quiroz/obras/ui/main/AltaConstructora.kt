package com.quiroz.obras.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// Conserva únicamente los datos del alta durante la verificación del correo.
internal class RegistroPendiente(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("alta_pendiente", android.content.Context.MODE_PRIVATE)
    fun guardar(uid: String, nombre: String, apellido: String, empresa: String) {
        prefs.edit().clear().putString("uid",uid).putString("nombre",nombre.trim())
            .putString("apellido",apellido.trim()).putString("constructora",empresa.trim()).apply()
    }
    fun leer(uid: String): Map<String,String> =
        if (uid != prefs.getString("uid",null)) emptyMap()
        else listOf("nombre","apellido","constructora").associateWith { prefs.getString(it,"").orEmpty() }
    fun borrar() { prefs.edit().clear().apply() }
}

@Composable
internal fun AltaConstructora(
    correo: String, modifier: Modifier = Modifier, datos: Map<String,String> = emptyMap(), salir: () -> Unit,
    actualizar: () -> Unit, crear: suspend (Map<String,String>) -> Int
) {
    var nombre by rememberSaveable { mutableStateOf(datos["nombre"].orEmpty()) }
    var apellido by rememberSaveable { mutableStateOf(datos["apellido"].orEmpty()) }
    var empresa by rememberSaveable { mutableStateOf(datos["constructora"].orEmpty()) }
    var revisar by rememberSaveable { mutableStateOf(datos.isNotEmpty()) }
    var aviso by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(if(revisar) "Confirma tus datos" else "Configura tu cuenta", style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text(correo, color=MaterialTheme.colorScheme.primary)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (revisar) {
                    Text(empresa,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text(nombre.trim()+" "+apellido.trim())
                    Text("Administrador",color=MaterialTheme.colorScheme.primary)
                    HorizontalDivider()
                    Text("Al confirmar, tu nombre, apellidos y constructora quedarán fijos.")
                    TextButton({ revisar=false },enabled=!enviando) { Text("Corregir datos") }
                } else {
                Text("Crea tu constructora",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text("Serás administrador de esta nueva empresa. Podrás crear obras y dar acceso a tu equipo.")
                OutlinedTextField(nombre,{ nombre=it.take(100) },Modifier.fillMaxWidth(),
                    label={ Text("Nombres") },singleLine=true,enabled=!enviando)
                OutlinedTextField(apellido,{ apellido=it.take(100) },Modifier.fillMaxWidth(),
                    label={ Text("Apellidos") },singleLine=true,enabled=!enviando)
                OutlinedTextField(empresa,{ empresa=it.take(150) },Modifier.fillMaxWidth(),
                    label={ Text("Nombre de la constructora") },singleLine=true,enabled=!enviando)
                }
                if (aviso.isNotBlank()) Text(aviso,color=MaterialTheme.colorScheme.error)
                if (enviando) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(onClick={
                    if (!revisar) { revisar=true; return@Button }
                    enviando=true
                    aviso=""
                    scope.launch {
                        try {
                            val codigo=crear(mapOf("nombre" to nombre.trim(),"apellido" to apellido.trim(),
                                "constructora" to empresa.trim()))
                            when(codigo) {
                                201 -> actualizar()
                                409 -> aviso="Esta cuenta ya está registrada. Toca Actualizar acceso para consultar tus permisos."
                                401,403 -> aviso="Confirma tu correo y vuelve a iniciar sesión."
                                else -> aviso="No se pudo registrar la empresa. Revisa los datos e intenta nuevamente."
                            }
                        } catch (_: java.io.IOException) {
                            aviso="Revisa tu conexión y toca Actualizar acceso antes de volver a intentar."
                        } finally { enviando=false }
                    }
                },Modifier.fillMaxWidth(),
                    enabled=!enviando && listOf(nombre,apellido,empresa).all { it.isNotBlank() }) {
                    Text(if(revisar) "Crear constructora" else "Revisar datos")
                }
            }
        }
        Text("¿Ya formas parte de un equipo?",fontWeight=FontWeight.Bold)
        Text("Si te dieron acceso con este correo, actualiza para ver tus obras. No necesitas crear otra empresa.")
        OutlinedButton(actualizar,Modifier.fillMaxWidth(),enabled=!enviando) { Text("Actualizar acceso") }
        TextButton(salir,Modifier.fillMaxWidth(),enabled=!enviando) { Text("Cambiar cuenta") }
    }
}
