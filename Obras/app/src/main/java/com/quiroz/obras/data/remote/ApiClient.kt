package com.quiroz.obras.data.remote

import com.quiroz.obras.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    val baseUrl = BuildConfig.API_BASE_URL.trimEnd('/') + "/"

    // Solo se comparte el transporte, nunca las credenciales ni las cancelaciones.
    private val transporte = OkHttpClient.Builder()
        .callTimeout(220, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(210, TimeUnit.SECONDS)
        .writeTimeout(18, TimeUnit.SECONDS)
        .build()
    internal suspend fun activar(correo:String, temporal:String, nueva:String):Int =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val payload=org.json.JSONObject().put("correo",correo).put("temporal",temporal).put("nueva",nueva)
            val request=okhttp3.Request.Builder().url(baseUrl+"auth/activar")
                .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
            transporte.newCall(request).execute().use { it.code }
        }
    private val gson by lazy { GsonConverterFactory.create() }
    private val preparado = java.util.concurrent.atomic.AtomicBoolean()

    // Una consulta pública por proceso mientras se escribe el correo.
    internal fun prepararAcceso() {
        if (!preparado.compareAndSet(false, true)) return
        try {
            val url = baseUrl.removeSuffix("api/") + "actuator/health"
            val request = okhttp3.Request.Builder().url(url).build()
            transporte.newCall(request).execute().use { }
        } catch (_: java.io.IOException) {
            // El inicio de sesión hace su propia consulta aunque falle esta.
        }
    }

    class Conexion(uid: String?, empresaId: Long?) {
        val http = transporte.newBuilder()
            .dispatcher(okhttp3.Dispatcher())
            .addInterceptor(LecturaResiliente())
            .addInterceptor(AuthInterceptor(uid, empresaId))
            .build()

        val api: ApiService by lazy {
            Retrofit.Builder().baseUrl(baseUrl).client(http)
                .addConverterFactory(gson)
                .build().create(ApiService::class.java)
        }
    }

    @Volatile private var actual = Conexion(null, null)
    val service get() = actual.api
    val okHttpClient get() = actual.http

    fun seleccionar(uid: String? = null, empresaId: Long? = null) {
        val anterior = actual
        actual = Conexion(uid, empresaId)
        anterior.http.dispatcher.cancelAll()
    }
}
