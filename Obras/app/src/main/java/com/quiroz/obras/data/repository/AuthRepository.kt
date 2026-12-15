package com.quiroz.obras.data.repository

import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.data.remote.ApiClient
import kotlinx.coroutines.tasks.await

sealed class AuthResult<out T> {
    data class Success<out T>(val data: T) : AuthResult<T>()
    data class Error(val message: String) : AuthResult<Nothing>()
}

class AuthRepository {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    val currentUser: FirebaseUser? get() = auth.currentUser

    suspend fun registrar(email: String, pass: String, guardar: (String) -> Unit): AuthResult<FirebaseUser> = try {
        val result = auth.createUserWithEmailAndPassword(email.trim(), pass)
            .addOnSuccessListener { it.user?.uid?.let(guardar) }.await()
        AuthResult.Success(requireNotNull(result.user))
    } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
        AuthResult.Error("Este correo ya tiene cuenta. Inicia sesión o recupera tu contraseña.")
    } catch (e: com.google.firebase.auth.FirebaseAuthWeakPasswordException) {
        AuthResult.Error("Usa una contraseña más segura, con letras y números.")
    } catch (e: Exception) {
        AuthResult.Error("No se pudo crear la cuenta. Revisa el correo y tu conexión.")
    }

    suspend fun loginWithEmail(email: String, pass: String): AuthResult<FirebaseUser> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user ?: return AuthResult.Error("Vuelve a iniciar sesión.")
            AuthResult.Success(user)
        } catch (e: Exception) {
            AuthResult.Error("No pudimos iniciar sesión. Revisa tu correo, contraseña y conexión.")
        }
    }

    suspend fun loginWithCredential(credential: AuthCredential, guardar: (String) -> Unit = {}): AuthResult<FirebaseUser> {
        return try {
            val result = auth.signInWithCredential(credential)
                .addOnSuccessListener { it.user?.uid?.let(guardar) }.await()
            val user = result.user ?: return AuthResult.Error("Vuelve a elegir tu cuenta de Google.")
            AuthResult.Success(user)
        } catch (e: Exception) {
            AuthResult.Error("No pudimos acceder con Google. Inténtalo otra vez.")
        }
    }

    suspend fun sendPasswordReset(email: String): AuthResult<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            AuthResult.Success(Unit)
        } catch (e: Exception) {
            AuthResult.Error("No se pudo enviar el correo de recuperación.")
        }
    }

    suspend fun fetchUserProfileFromBackend(empresaId: Long? = null): AuthResult<UserProfile> {
        val firebaseUser = auth.currentUser
            ?: return AuthResult.Error("No hay sesión activa en Firebase. Inicia sesión.")

        return try {
            val api = ApiClient.Conexion(firebaseUser.uid, empresaId).api
            var response = api.me()
            if (response.code() == 403 && !firebaseUser.isEmailVerified &&
                !firebaseUser.email.orEmpty().endsWith("@obracontrol.com",true)) {
                firebaseUser.reload().await()
                if (firebaseUser.isEmailVerified && currentUser?.uid == firebaseUser.uid) {
                    firebaseUser.getIdToken(true).await()
                    response = api.me()
                }
            }
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!

                // Rechazar UID vacío o diferente al usuario autenticado en Firebase
                if (dto.uid.isBlank()) {
                    return AuthResult.Error("Falla de autenticación: El backend devolvió un UID vacío en GET /api/auth/me.")
                }
                if (dto.uid != firebaseUser.uid) {
                    return AuthResult.Error("Falla de seguridad: El UID retornado por el servidor ('${dto.uid}') no coincide con el usuario autenticado en Firebase ('${firebaseUser.uid}').")
                }

                val roleEnum = runCatching {
                    UserRole.valueOf(dto.rol.trim().uppercase())
                }.getOrElse {
                    return AuthResult.Error("El backend devolvió un rol no reconocido: '${dto.rol}'")
                }

                val empresas = dto.empresas.map {
                    com.quiroz.obras.data.Empresa(it.id, it.nombre.trim(), UserRole.valueOf(it.rol))
                }
                val activa = empresas.singleOrNull { it.id == dto.empresaId }
                if (activa == null || activa.id <= 0 || activa.rol != roleEnum ||
                    (empresaId != null && empresaId != activa.id)) {
                    return AuthResult.Error("Actualiza tus accesos para continuar.")
                }
                val profile = UserProfile(
                    uid = firebaseUser.uid,
                    email = dto.correo.ifBlank { firebaseUser.email ?: "" },
                    nombres = dto.contacto?.nombre.orEmpty(),
                    apellido = dto.contacto?.apellido.orEmpty(),
                    telefono = dto.contacto?.telefono.orEmpty(),
                    name = listOfNotNull(dto.contacto?.nombre,dto.contacto?.apellido).joinToString(" ").trim()
                        .ifBlank { firebaseUser.displayName ?: dto.correo.substringBefore("@") },
                    role = roleEnum,
                    company = activa.nombre,
                    empresaId = activa.id,
                    empresas = empresas,
                    photoUrl = firebaseUser.photoUrl?.toString(),
                    assignedObraIds = dto.obras.map { it.id.toString() },
                    obrasAutorizadas = dto.obras.map { com.quiroz.obras.data.Obra(it.id.toString(),it.nombre,it.direccion.orEmpty()) }
                )
                AuthResult.Success(profile)
            } else {
                val errorMsg = if (response.code()==403 && !firebaseUser.isEmailVerified &&
                    !firebaseUser.email.orEmpty().endsWith("@obracontrol.com",true)) "Verifica tu correo"
                else if(response.code()==403)"Solicita al administrador acceso para este correo." else if(response.code() in 500..599) "El servidor está tardando en iniciar. Vuelve a intentarlo." else "No se pudo abrir tu cuenta. Intenta de nuevo."
                AuthResult.Error(errorMsg)
            }
        } catch (e: Exception) {
            AuthResult.Error("No pudimos conectar. Revisa tu conexión a internet y toca Reintentar.")
        }
    }

    fun logout() {
        auth.signOut()
    }
}
