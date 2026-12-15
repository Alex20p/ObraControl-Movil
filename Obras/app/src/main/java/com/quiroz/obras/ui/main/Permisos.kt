package com.quiroz.obras.ui.main

import org.json.JSONObject
import com.quiroz.obras.data.*

internal fun permiteAccion(perfil:UserProfile,obra:String?,accion:JSONObject,fila:JSONObject?):Boolean{
    val rol=when(perfil.role){
        UserRole.ADMINISTRADOR->"I"
        UserRole.ALMACENERO->"A"
        UserRole.PROPIETARIO->"P"
    }
    val ruta=accion.raw("path")
    if(!accion.raw("roles").contains(rol)||accion.optBoolean("row")!=(fila!=null))return false
    if(obra==null&&!ruta.startsWith("/"))return false
    if(fila==null)return true
    if(ruta.startsWith("/usuarios/")||ruta.startsWith("asignaciones/")){
        if(perfil.role!=UserRole.ADMINISTRADOR||fila.raw("uid").isBlank()||
            fila.raw("uid")==perfil.uid||fila.raw("correo").equals(perfil.email,true))return false
        if(ruta.startsWith("asignaciones/")&&(fila.raw("rol")=="ADMINISTRADOR"||
            (accion.raw("verb")=="PUT"&&!fila.optBoolean("activo",true))))return false
    }
    if(ruta.startsWith("solicitudes/")){
        if(fila.raw("estado") !in listOf("PENDIENTE","PARCIAL"))return false
        if(ruta.endsWith("rechazar")&&fila.raw("estado")!="PENDIENTE")return false
    }
    if(ruta.startsWith("consultas/")&&fila.raw("estado")=="CERRADA")return false
    if(ruta.startsWith("/notificaciones/")&&fila.optBoolean("leida"))return false
    return true
}

internal fun comprobarAcceso(correo:String,rol:String,perfil:UserProfile,usuarios:List<JSONObject>):String?{
    if(correo.equals(perfil.email,true))return "Ya tienes acceso como administrador."
    val cuenta=usuarios.firstOrNull{it.raw("correo").equals(correo,true)}?:return null
    return when{
        !cuenta.optBoolean("activo")->"Cuenta desactivada. Revisa su acceso en Usuarios."
        cuenta.raw("rol")=="ADMINISTRADOR"->"Esta persona ya tiene acceso a todas las obras."
        cuenta.raw("rol")!=rol->"Esta persona ya tiene otro rol. Revisa su cuenta en Usuarios antes de cambiarlo."
        else->null
    }
}
