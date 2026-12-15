package com.quiroz.obras.data.remote

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

class AuthInterceptor(private val uid: String?, private val empresaId: Long?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val auth = FirebaseAuth.getInstance()
        val user = auth.currentUser ?: throw IOException("Inicia sesión")
        if (user.uid != uid) throw IOException("La cuenta ha cambiado")
        val request = paraEmpresa(chain.request(), empresaId).newBuilder()
        for (refresh in listOf(false,true)) {
            val token = runCatching { Tasks.await(user.getIdToken(refresh),15,TimeUnit.SECONDS).token }.getOrNull()
            if(token.isNullOrBlank() || auth.currentUser?.uid!=user.uid) throw IOException("Vuelve a iniciar sesión")
            val res=chain.proceed(request.header("Authorization","Bearer $token").build())
            if(res.code!=401||refresh)return res
            res.close()
        }
        throw IOException("Sesión vencida")
    }
}

internal fun paraEmpresa(original: okhttp3.Request, empresaId: Long?): okhttp3.Request {
    val builder = original.newBuilder().removeHeader("X-Empresa-Id")
    if (empresaId != null && empresaId > 0) {
        builder.header("X-Empresa-Id", empresaId.toString())
    } else if (!(original.method == "GET" && original.url.encodedPath.endsWith("/auth/me")) &&
        !(original.method == "POST" && original.url.encodedPath.endsWith("/auth/constructora"))) {
        throw IOException("Elige una constructora")
    }
    return builder.build()
}
