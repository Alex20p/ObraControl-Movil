package com.quiroz.obras.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.*
import com.google.firebase.auth.*
import com.quiroz.obras.R
import com.quiroz.obras.data.UserProfile
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
internal fun SeguridadCuenta(perfil: UserProfile) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val user = auth.currentUser?.takeIf { it.uid == perfil.uid } ?: return
    val correo = user.email?.takeIf { it.equals(perfil.email,true) } ?: return
    val scope = rememberCoroutineScope()
    var proveedores by remember(user.uid) { mutableStateOf(user.providerData.map { it.providerId }) }
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var crear by remember { mutableStateOf(false) }
    var clave by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }

    fun vincular(credencial: AuthCredential) {
        ocupado = true
        scope.launch {
            mensaje = try {
                check(auth.currentUser?.uid == perfil.uid)
                val resultado = user.linkWithCredential(credencial).await()
                check(resultado.user?.uid == perfil.uid)
                proveedores = user.providerData.map { it.providerId }
                clave = ""
                repetir = ""
                crear = false
                "Listo. Puedes entrar con los dos métodos."
            } catch (_: FirebaseAuthUserCollisionException) {
                "Ese acceso pertenece a otra cuenta. Usa el correo de tu perfil."
            } catch (_: FirebaseAuthWeakPasswordException) {
                "Prueba una contraseña más larga y difícil de adivinar."
            } catch (_: Exception) {
                "No pudimos vincular el acceso. Vuelve a iniciar sesión e inténtalo otra vez."
            }
            ocupado = false
        }
    }
    val google = remember {
        GoogleSignIn.getClient(context,GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(R.string.default_web_client_id)).requestEmail().build())
    }
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val cuenta = runCatching { GoogleSignIn.getSignedInAccountFromIntent(it.data).result }.getOrNull()
        val token = cuenta?.idToken
        if (token == null || !cuenta.email.equals(correo,true)) {
            mensaje = "Selecciona la cuenta de Google de $correo."
            ocupado = false
        } else vincular(GoogleAuthProvider.getCredential(token,null))
    }

    Text("Seguridad",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
    Ficha {
        if ("google.com" in proveedores) Nota("Google vinculado")
        else OutlinedButton(enabled=!ocupado,onClick={
            ocupado=true
            scope.launch {
                try {
                    google.signOut().await()
                    elegir.launch(google.signInIntent)
                } catch (_: Exception) {
                    ocupado=false
                    mensaje="Vuelve a elegir tu cuenta de Google."
                }
            }
        }) { Text("Vincular Google") }

        if ("password" in proveedores) {
            CambioClave(auth,perfil.uid,correo)
        } else if (!crear) {
            OutlinedButton(enabled=!ocupado,onClick={ crear=true; mensaje="" }) { Text("Crear contraseña") }
        } else {
            Nota("También podrás entrar con $correo y tu contraseña.")
            OutlinedTextField(clave,{clave=it},label={ Text("Nueva contraseña") },
                singleLine=true,visualTransformation=PasswordVisualTransformation(),enabled=!ocupado)
            OutlinedTextField(repetir,{repetir=it},label={ Text("Repetir contraseña") },
                singleLine=true,visualTransformation=PasswordVisualTransformation(),enabled=!ocupado)
            Button(enabled=!ocupado,onClick={
                when {
                    clave.length<8 -> mensaje="Usa al menos 8 caracteres."
                    clave!=repetir -> mensaje="Las contraseñas no coinciden."
                    else -> vincular(EmailAuthProvider.getCredential(correo,clave))
                }
            }) { Text("Guardar contraseña") }
            TextButton(enabled=!ocupado,onClick={crear=false; clave=""; repetir=""; mensaje=""}) { Text("Cancelar") }
        }
        if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (mensaje.isNotEmpty()) Nota(mensaje)
    }
}


internal suspend fun cambiarClave(auth:FirebaseAuth,uid:String,correo:String,actual:String,nueva:String) {
    val user=requireNotNull(auth.currentUser)
    check(user.uid==uid && correo.equals(user.email,true))
    require(nueva.length>=8 && nueva.isNotBlank() && nueva!=actual)
    user.reauthenticate(EmailAuthProvider.getCredential(correo,actual)).await()
    check(auth.currentUser?.uid==uid)
    user.updatePassword(nueva).await()
}

@Composable internal fun CambioClave(auth:FirebaseAuth,uid:String,correo:String) {
    val scope=rememberCoroutineScope()
    var abierto by remember(uid){mutableStateOf(false)}
    var ocupado by remember(uid){mutableStateOf(false)}
    var aviso by remember(uid){mutableStateOf("")}
    var actual by remember(uid){mutableStateOf("")}
    var nueva by remember(uid){mutableStateOf("")}
    var confirmar by remember(uid){mutableStateOf("")}
    fun cerrar(){
        actual=""
        nueva=""
        confirmar=""
        abierto=false
        aviso=""
    }
    if(!abierto){
        OutlinedButton(onClick={aviso="";abierto=true},modifier=Modifier.fillMaxWidth()){Text("Cambiar contraseña")}
        if(aviso.isNotBlank()) Nota(aviso)
        return
    }
    CampoClave("Contraseña actual",actual,!ocupado){actual=it;aviso=""}
    CampoClave("Nueva contraseña",nueva,!ocupado){nueva=it;aviso=""}
    Nota("Usa al menos 8 caracteres.")
    CampoClave("Repetir contraseña",confirmar,!ocupado){confirmar=it;aviso=""}
    if(aviso.isNotBlank()) Text(aviso,color=MaterialTheme.colorScheme.error)
    if(ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
    Button(enabled=!ocupado,modifier=Modifier.fillMaxWidth(),onClick={
        aviso=when{
            actual.isEmpty()->"Escribe tu contraseña actual."
            nueva.length<8 || nueva.isBlank()->"La nueva contraseña debe tener al menos 8 caracteres."
            actual==nueva->"Elige una contraseña diferente a la actual."
            nueva!=confirmar->"Las contraseñas no coinciden."
            else->""
        }
        if(aviso.isEmpty()){
            ocupado=true
            scope.launch{
                try{
                    cambiarClave(auth,uid,correo,actual,nueva)
                    cerrar()
                    aviso="Contraseña actualizada."
                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                catch(_:FirebaseAuthWeakPasswordException){aviso="Elige una contraseña más segura."}
                catch(_:FirebaseAuthInvalidCredentialsException){aviso="Revisa tu contraseña actual."}
                catch(_:com.google.firebase.FirebaseTooManyRequestsException){aviso="Espera unos minutos antes de volver a intentarlo."}
                catch(_:Exception){aviso="No pudimos confirmar el cambio. Revisa tu conexión y vuelve a iniciar sesión."}
                finally{ocupado=false}
            }
        }
    }){Text("Guardar contraseña")}
    TextButton(enabled=!ocupado,onClick={cerrar()}){Text("Cancelar")}
}

@Composable private fun CampoClave(titulo:String,valor:String,habilitado:Boolean,cambiar:(String)->Unit){
    OutlinedTextField(valor,cambiar,modifier=Modifier.fillMaxWidth(),label={Text(titulo)},
        singleLine=true,visualTransformation=PasswordVisualTransformation(),enabled=habilitado,
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(
            keyboardType=androidx.compose.ui.text.input.KeyboardType.Password))
}
