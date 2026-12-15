package com.quiroz.obras.ui.main

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

@Composable internal fun Accion(titulo:String,icono:ImageVector,tono:Tono,modifier:Modifier=Modifier,
    fuerte:Boolean=false,habilitado:Boolean=true,compacta:Boolean=false,click:()->Unit){
    val c=MaterialTheme.colorScheme
    val fondo=when {
        fuerte -> c.accion
        compacta -> c.primary.copy(alpha=if(c.noche) .15f else .08f)
        else -> c.surface
    }
    val tinta=when{tono==Tono.Rosa->c.error;fuerte->c.sobreAccion;c.noche->c.onSurface;else->c.primary}
    val contenido = if(habilitado) tinta else c.onSurface.copy(alpha=.48f)
    Surface(onClick=click, enabled=habilitado, modifier=modifier,
        border=if(fuerte || compacta)null else androidx.compose.foundation.BorderStroke(
            1.dp,if(tono==Tono.Rosa)c.error else c.primary.copy(alpha=.45f)),
        shape=RoundedCornerShape(10.dp),
        color=if(habilitado) fondo else c.onSurface.copy(alpha=.08f),
        contentColor=contenido) {
        Row(Modifier.heightIn(min=if(compacta) 32.dp else 38.dp)
            .padding(horizontal=if(compacta) 10.dp else 12.dp,vertical=5.dp),
            horizontalArrangement=Arrangement.Center,
            verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Icon(icono,null,Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text(titulo,style=MaterialTheme.typography.labelLarge,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
        }
    }
}

@Composable internal fun Opcion(t:String,enabled:Boolean,click:()->Unit){
    val (icono,tono)=when{
        listOf("Eliminar","Retirar","Rechazar","Revocar","Archivar","Cancelar","Cerrar","Merma").any{t.startsWith(it)}->Icons.Default.RemoveCircleOutline to Tono.Rosa
        t=="Salida"->Icons.Default.NorthEast to Tono.Ambar
        t=="Ingreso"->Icons.Default.SouthWest to Tono.Verde
        t=="Devolución"->Icons.Default.Replay to Tono.Azul
        t=="Conteo"->Icons.Default.Calculate to Tono.Violeta
        t.startsWith("Cambiar") -> Icons.Default.Tune to Tono.Ambar
        t.startsWith("Editar")-> Icons.Default.Edit to Tono.Azul
        t.startsWith("Ver")->Icons.Default.Visibility to Tono.Azul
        t.startsWith("Descargar")->Icons.Default.Download to Tono.Azul
        t.startsWith("Subir")-> Icons.Default.AddAPhoto to Tono.Verde
        t.startsWith("Asignar")||t.startsWith("Vincular")->Icons.Default.PersonAdd to Tono.Violeta
        t.startsWith("Marcar")||t.startsWith("Entregar")->Icons.Default.CheckCircle to Tono.Verde
        else->Icons.Default.AddCircleOutline to Tono.Verde
    }
    Accion(t,icono,tono,Modifier.wrapContentWidth(),habilitado=enabled,click=click)
}
