package com.quiroz.obras.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.quiroz.obras.ui.main.Plano
import com.quiroz.obras.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.quiroz.obras.ui.main.RegistroPendiente
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.repository.AuthRepository
import com.quiroz.obras.data.repository.AuthResult
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.google.android.gms.auth.api.signin.*
import com.google.firebase.auth.GoogleAuthProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onRecoverPassword: () -> Unit
) {
    var registro by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var apellido by rememberSaveable { mutableStateOf("") }
    var empresa by rememberSaveable { mutableStateOf("") }
    val datosListos = nombre.isNotBlank() && apellido.isNotBlank() && empresa.isNotBlank()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    var temporal by remember { mutableStateOf<String?>(null) }
    fun cambiarModo() {
        registro = !registro
        password = ""
        isPasswordVisible = false
        errorMessage = null
    }
    androidx.activity.compose.BackHandler(registro && !isLoading) { cambiarModo() }
    val scope = rememberCoroutineScope()
    val authRepository = remember { AuthRepository() }

    val context=androidx.compose.ui.platform.LocalContext.current
    val pendiente=remember(context) { RegistroPendiente(context) }
    fun guardar(uid: String) {
        if(registro && datosListos) pendiente.guardar(uid,nombre,apellido,empresa)
    }
    // Conservar el correo que originó el selector incluso si Android recrea la actividad.
    var correoSolicitado by rememberSaveable { mutableStateOf<String?>(null) }
    val launchGoogle=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){ result ->
        val esperado = correoSolicitado
        correoSolicitado = null
        isLoading = false
        if (esperado == null || esperado != email.trim()) {
            errorMessage = "Vuelve a elegir tu cuenta de Google."
            return@rememberLauncherForActivityResult
        }
        val cuenta = try {
            GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(com.google.android.gms.common.api.ApiException::class.java)
        } catch (e: com.google.android.gms.common.api.ApiException) {
            errorMessage = when (e.statusCode) {
                GoogleSignInStatusCodes.SIGN_IN_CANCELLED, 16 -> null
                7 -> "Revisa tu conexión y vuelve a intentar el acceso con Google."
                else -> "No se pudo acceder con Google. Inténtalo de nuevo o usa tu correo y contraseña."
            }
            return@rememberLauncherForActivityResult
        }
        val token = cuenta?.idToken
        errorMessage = errorCuentaGoogle(esperado, cuenta?.email)
        if (errorMessage != null) return@rememberLauncherForActivityResult
        if (token.isNullOrBlank()) {
            errorMessage = "Google no pudo confirmar tu identidad. Vuelve a intentarlo."
            return@rememberLauncherForActivityResult
        }
        isLoading = true
        scope.launch {
            val login=authRepository.loginWithCredential(GoogleAuthProvider.getCredential(token,null),::guardar)
            isLoading=false
            if(login is AuthResult.Error)errorMessage=login.message else onLoginSuccess()
        }
    }

    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    val forma = RoundedCornerShape(16.dp)
    temporal?.let { codigo ->
        ActualizarClave(email.trim(),codigo, { temporal=null }) { nueva ->
            temporal=null
            isLoading=true
            scope.launch {
                val result=authRepository.loginWithEmail(email,nueva)
                isLoading=false
                if(result is AuthResult.Success) onLoginSuccess()
                else errorMessage="Contraseña guardada. Entra con tu nueva contraseña."
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().background(c.background).imePadding()
        .verticalScroll(rememberScrollState()).padding(horizontal=20.dp, vertical=24.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Column(Modifier.widthIn(max=460.dp).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            if(registro) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.SpaceBetween) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Default.Apartment,null,tint=c.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("ObraControl",style=t.titleMedium,fontWeight=FontWeight.Bold)
                    }
                    TextButton(onClick=::cambiarModo, enabled=!isLoading) { Text("Ya tengo cuenta") }
                }
            } else Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(
                Brush.linearGradient(if(c.noche) listOf(Color(0xff152745),Color(0xff244b88))
                    else listOf(Color(0xff102e70),Color(0xff2467de))))) {
                Plano(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.40f).aspectRatio(1.05f))
                Column(Modifier.padding(20.dp).fillMaxWidth(.69f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Apartment,null,Modifier.size(30.dp),tint=Color.White)
                    Text("ObraControl",style=t.headlineSmall,color=Color.White,fontWeight=FontWeight.Bold)
                }
            }
            Surface(shape=RoundedCornerShape(24.dp),shadowElevation=2.dp,border=BorderStroke(1.dp,c.outlineVariant)) {
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(if(registro) "Crear cuenta" else "Iniciar sesión",style=t.headlineSmall,fontWeight=FontWeight.Bold)
                    Text(if(registro) "Serás administrador de tu constructora." else "Accede con tu correo o con Google.",style=t.bodyMedium,color=c.onSurfaceVariant)
                    if(isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (registro) {
                    OutlinedTextField(empresa,{ empresa=it.take(150) },Modifier.fillMaxWidth(),
                        shape=forma,label={Text("Nombre de la constructora")},singleLine=true,enabled=!isLoading)
                    OutlinedTextField(nombre,{ nombre=it.take(100) },Modifier.fillMaxWidth(),
                        shape=forma,label={Text("Nombres")},singleLine=true,enabled=!isLoading)
                    OutlinedTextField(apellido,{ apellido=it.take(100) },Modifier.fillMaxWidth(),
                        shape=forma,label={Text("Apellidos")},singleLine=true,enabled=!isLoading)
                }
                OutlinedTextField(
                    value = email, shape=forma, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),
                    onValueChange = { email = it; errorMessage = null },
                    label = { Text("Correo electrónico") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLoading
                )


                OutlinedTextField(
                    value = password, shape=forma, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                    onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    placeholder = { if(registro) Text("Mínimo 8 caracteres") },
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isPasswordVisible) "Ocultar contraseña" else "Mostrar contraseña"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLoading
                )

                errorMessage?.let { err ->
    
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }



                if (!registro) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween,
                        verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick=::cambiarModo, enabled=!isLoading,
                            contentPadding=PaddingValues(horizontal=2.dp)) {
                            Text("Crear cuenta",fontSize=13.sp,fontWeight=FontWeight.Bold)
                        }
                        TextButton(onClick=onRecoverPassword,enabled=!isLoading,
                            contentPadding=PaddingValues(horizontal=2.dp)) {
                            Text("¿Olvidaste tu contraseña?",fontSize=13.sp,
                                textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }

                Button(
                    onClick = {
                        if (registro && !datosListos) {
                            errorMessage = "Completa la constructora, tus nombres y apellidos."
                            return@Button
                        }
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = "Ingresa tu correo y contraseña."
                            return@Button
                        }
                        if (registro && !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                            errorMessage = "Escribe un correo válido."
                            return@Button
                        }
                        if (registro && password.length < 8) {
                            errorMessage = "Usa al menos 8 caracteres."
                            return@Button
                        }
                        if (!registro && esTemporal(password)) {
                            temporal=password.trim().uppercase()
                            password=""
                            isPasswordVisible=false
                            errorMessage=null
                            return@Button
                        }
                        scope.launch {
                            isLoading = true
                            errorMessage = null
                            when (val result = if(registro) authRepository.registrar(email,password,::guardar) else authRepository.loginWithEmail(email, password)) {
                                is AuthResult.Success -> {
                                    isLoading = false
                                    onLoginSuccess()
                                }
                                is AuthResult.Error -> {
                                    isLoading = false
                                    errorMessage = result.message
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = forma,colors=coloresAccion(),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if(registro) "Continuar" else "Entrar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    HorizontalDivider(Modifier.weight(1f))
                    Text("o",color=c.onSurfaceVariant)
                    HorizontalDivider(Modifier.weight(1f))
                }
                if (registro && password.isNotEmpty()) {
                    Text("Para guardar tu contraseña, toca Continuar. Google usa su propio acceso.",
                        style=t.bodySmall,color=c.onSurfaceVariant)
                }
                OutlinedButton(enabled=!isLoading,modifier=Modifier.fillMaxWidth(),
                    border=BorderStroke(1.dp,if(c.noche) Color(0xff8e918f) else Color(0xff747775)),
                    colors=ButtonDefaults.outlinedButtonColors(
                        containerColor=if(c.noche) Color(0xff131314) else Color.White,
                        contentColor=if(c.noche) Color(0xffe3e3e3) else Color(0xff1f1f1f)),
                    shape=forma,onClick={
                    if (registro && !datosListos) {
                        errorMessage = "Completa la constructora, tus nombres y apellidos."
                        return@OutlinedButton
                    }
                    val solicitado = email.trim()
                    if (solicitado.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(solicitado).matches()) {
                        errorMessage = "Corrige el correo o déjalo vacío para elegir una cuenta de Google."
                        return@OutlinedButton
                    }
                    errorMessage=null
                    isLoading=true
                    correoSolicitado = solicitado
                    val opciones = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(context.getString(com.quiroz.obras.R.string.default_web_client_id))
                        .requestEmail()
                    if (solicitado.isNotEmpty()) opciones.setAccountName(solicitado)
                    val google = GoogleSignIn.getClient(context, opciones.build())
                    google.signOut().addOnCompleteListener {
                        if (correoSolicitado == solicitado && scope.coroutineContext[kotlinx.coroutines.Job]?.isActive == true) {
                            launchGoogle.launch(google.signInIntent)
                        }
                    }
                }) {
                    androidx.compose.foundation.Image(
                        painter=androidx.compose.ui.res.painterResource(com.google.android.gms.base.R.drawable.googleg_standard_color_18),
                        contentDescription=null,modifier=Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Continuar con Google",style=t.labelLarge,fontWeight=FontWeight.Medium)
                }
                }
            }
        }
    }
}

internal fun esTemporal(valor:String) = Regex("OC(-[A-HJ-NP-Z2-9]{4}){4}").matches(valor.trim().uppercase())

@Composable
private fun ActualizarClave(correo:String,codigo:String,volver:()->Unit,continuar:(String)->Unit) {
    var nueva by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    androidx.activity.compose.BackHandler { if(!ocupado) volver() }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(16.dp)) {
        TextButton(enabled=!ocupado,onClick=volver){Text("Volver")}
        Surface(shape=RoundedCornerShape(22.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                Text("Crea tu contraseña",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Text("Para entrar con $correo, reemplaza la clave temporal por una contraseña personal de al menos 8 caracteres.")
                listOf("Nueva contraseña","Repite tu contraseña").forEachIndexed { i,titulo ->
                    OutlinedTextField(if(i==0)nueva else repetir,{ if(i==0)nueva=it.take(128) else repetir=it.take(128)
                        error="" },Modifier.fillMaxWidth(),label={Text(titulo)},singleLine=true,enabled=!ocupado,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                        visualTransformation=PasswordVisualTransformation(),shape=RoundedCornerShape(14.dp))
                }
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                Button(modifier=Modifier.fillMaxWidth(),enabled=!ocupado,onClick={
                    if(nueva.trim().length<8 || esTemporal(nueva)) error="Elige una contraseña personal de al menos 8 caracteres."
                    else if(nueva!=repetir) error="Las contraseñas no coinciden."
                    else {
                        ocupado=true
                        scope.launch {
                            try {
                                when(com.quiroz.obras.data.remote.ApiClient.activar(correo,codigo,nueva)){
                                    204 -> continuar(nueva)
                                    400 -> error="Revisa tu correo y la clave temporal. Si venció, pide otra al administrador."
                                    409 -> error="Ya tienes cuenta. Vuelve e inicia sesión con tu contraseña o Google."
                                    else -> error="El servicio no está disponible. Intenta de nuevo."
                                }
                            } catch(e:java.io.IOException){ error="Revisa tu conexión. Si ya guardaste la contraseña, intenta entrar con ella." }
                            finally { ocupado=false }
                        }
                    }
                }) { Text(if(ocupado)"Guardando…" else "Guardar y entrar") }
            }
        }
    }
}
