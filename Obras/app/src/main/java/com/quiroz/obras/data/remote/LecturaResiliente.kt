package com.quiroz.obras.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.*
import java.util.concurrent.TimeUnit

/** Reintenta únicamente lecturas. El tiempo total lo limita callTimeout. */
internal class LecturaResiliente(
    private val esperas:LongArray=longArrayOf(600,1500,3000,5000,8000,10000,12000,15000,18000,20000,20000,20000,20000,20000)
):Interceptor {
    override fun intercept(chain:Interceptor.Chain):Response {
        val request=chain.request()
        if(request.method!="GET")return chain.proceed(request)
        val lectura=chain.withReadTimeout(55,TimeUnit.SECONDS)
        var erroresRed=0
        for(i in esperas.indices) {
            try {
                val respuesta=lectura.proceed(request)
                val arrancando=respuesta.code in setOf(502,503,504) ||
                    (respuesta.isSuccessful && respuesta.header("Content-Type").orEmpty().startsWith("text/html",true))
                if(!arrancando || respuesta.header("Retry-After")!=null)return respuesta
                respuesta.close()
            }catch(e:IOException){
                if(chain.call().isCanceled() || e !is SocketException && e !is SocketTimeoutException &&
                    e !is UnknownHostException && e !is java.io.EOFException)throw e
                if(++erroresRed>3)throw e
            }
            var restante=esperas[i]
            while(restante>0){
                if(chain.call().isCanceled())throw InterruptedIOException("Consulta cancelada")
                val paso=minOf(restante,200L)
                try { Thread.sleep(paso) } catch(e:InterruptedException){
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("Consulta interrumpida")
                }
                restante-=paso
            }
        }
        return lectura.proceed(request)
    }
}
