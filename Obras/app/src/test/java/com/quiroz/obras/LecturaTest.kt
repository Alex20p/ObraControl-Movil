package com.quiroz.obras

import com.quiroz.obras.data.remote.LecturaResiliente
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.net.SocketTimeoutException

class LecturaTest {
    private fun secuencia(metodo:String,vararg codigos:Int):Pair<Int,Int>{
        var llamadas=0
        val http=OkHttpClient.Builder().addInterceptor(LecturaResiliente(longArrayOf(1,1)))
            .addInterceptor { chain ->
                val valor=codigos[llamadas++]
                if(valor == -1)throw SocketTimeoutException()
                Response.Builder().protocol(Protocol.HTTP_1_1).code(if(valor==0)200 else valor)
                    .message("test").request(chain.request())
                    .header("Content-Type",if(valor==0)"text/html; charset=utf-8" else "application/json")
                    .body("{}".toResponseBody()).build()
            }.build()
        val request=Request.Builder().url("https://example.invalid/api/obras")
            .method(metodo,if(metodo=="GET")null else "{}".toRequestBody()).build()
        val final=http.newCall(request).execute().use{it.code}
        return final to llamadas
    }
    @Test fun normal(){ assertEquals(200 to 1,secuencia("GET",200)) }
    @Test fun iniciando(){ assertEquals(200 to 3,secuencia("GET",503,0,200)) }
    @Test fun redLenta(){ assertEquals(200 to 3,secuencia("GET",-1,504,200)) }
    @Test fun limite(){ assertEquals(502 to 3,secuencia("GET",502,502,502)) }
    @Test fun respetaPermisos(){ for(n in listOf(401,403,404,429)) assertEquals(n to 1,secuencia("GET",n)) }
    @Test fun noRepiteCambios(){
        for(verbo in listOf("POST","PATCH","DELETE","PUT"))assertEquals(503 to 1,secuencia(verbo,503))
    }
}
