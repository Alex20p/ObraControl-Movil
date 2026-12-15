package com.quiroz.obras.data.remote

import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import java.io.IOException

class Aviso(message:String):IOException(message)

object GestionApi {
    suspend fun call(path:String, method:String="GET", data:JSONObject=JSONObject(), image:ByteArray?=null):ByteArray {
        currentCoroutineContext().ensureActive()
        val cliente = ApiClient.okHttpClient
        return withContext(Dispatchers.IO){
        val body = when {
            image!=null -> MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                val png=image.first().toInt() and 255 ==137
                val mime=if(png)"image/png" else "image/jpeg"
                addFormDataPart("archivo",if(png)"foto.png" else "foto.jpg",image.toRequestBody(mime.toMediaType()))
                data.keys().forEach { addFormDataPart(it,data.getString(it)) }
            }.build()
            method=="GET"||method=="DELETE" -> null
            data.length()==0 -> ByteArray(0).toRequestBody(null)
            else -> data.toString().toRequestBody("application/json".toMediaType())
        }
        val request=Request.Builder().url(ApiClient.baseUrl+path).method(method,body).header("Accept","*/*").build()
        cliente.newCall(request).execute().use { response ->
            val bytes=response.body?.bytes()?:ByteArray(0)
            if(!response.isSuccessful){
                val reason=runCatching { JSONObject(bytes.decodeToString()).getString("detail") }.getOrNull()
                throw Aviso(when{
                    response.code==503->"El servicio aún no está disponible. Inténtalo más tarde."
                    response.code==403->"No tienes acceso a esta opción."
                    response.code==401->"Vuelve a iniciar sesión."
                    reason?.contains("UID")==true->"Primero verifica el correo de la cuenta."
                    response.code in listOf(400,409)&&reason!=null&&!reason.contains("Id")->reason
                    else->"Revisa los datos y vuelve a intentarlo."
                })
            }
            bytes
        }
        }
    }
    suspend fun rows(path:String):List<JSONObject>{
        val json=JSONTokener(call(path).decodeToString()).nextValue()
        return when(json){
            is JSONArray->List(json.length()){json.getJSONObject(it)}
            is JSONObject->listOf(json)
            else->emptyList()
        }
    }
    private var device:Long?=null
    suspend fun bind(token:String){
        val id=JSONObject(call("dispositivos","POST",JSONObject().put("token",token)).decodeToString()).getLong("id")
        if(device!=id)unbind()
        device=id
    }
    suspend fun unbind(){
        val old=device?:return
        device=null
        runCatching{call("dispositivos/$old","DELETE")}
    }
}
