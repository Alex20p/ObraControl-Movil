package com.quiroz.obras.ui.main

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.UserRole
import org.json.JSONObject

@Composable internal fun Portada(datos:JSONObject?,rol:UserRole,abrir:()->Unit){
    val noche=MaterialTheme.colorScheme.noche
    val fondo=if(noche)listOf(Color(0xff141e34),Color(0xff1b3263),Color(0xff265092))
        else listOf(Color(0xff102e70),Color(0xff1654c4),Color(0xff3487ed))
    val boton=if(noche)Color(0xff2363da) else Color.White
    val tinta=if(noche)Color.White else Color(0xff123f97)
    val progreso=datos?.optJSONObject("avance")?.optDouble("avanceFisico")?.takeIf{it.isFinite()&&it in 0.0..100.0}
    val pendientes=datos?.optInt("solicitudesPendientes",-1)?.takeIf{it>=0}
    val pedidos=rol==UserRole.ALMACENERO && pendientes!=null
    Surface(onClick=abrir,shape=RoundedCornerShape(22.dp),contentColor=Color.White){
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(fondo))){
            Plano(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.44f).aspectRatio(1.12f))
            Column(Modifier.fillMaxWidth(.62f).padding(start=18.dp,top=17.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                val medible=pedidos||progreso!=null
                Text(when{pedidos->"Solicitudes pendientes";progreso!=null->"Avance de la obra";else->"Resumen de la obra"},
                    style=if(medible)MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                if(medible){
                    Text(if(pedidos)pendientes.toString() else cifra(progreso.toString())+" %",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
                    if(!pedidos && progreso!=null)LinearProgressIndicator(progress={progreso.toFloat()/100f},color=Color.White,trackColor=Color.White.copy(.25f),modifier=Modifier.fillMaxWidth().height(5.dp))
                }else Text(when(rol){
                    UserRole.ADMINISTRADOR->"Avances, gastos y pendientes"
                    UserRole.ALMACENERO->"Existencias y pedidos"
                    UserRole.PROPIETARIO->"Progreso, gastos y fotos"
                },style=MaterialTheme.typography.bodyMedium,color=Color(0xffdbeaff))
                Spacer(Modifier.height(2.dp))
                Row(Modifier.background(boton,RoundedCornerShape(10.dp)).padding(horizontal=11.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(if(medible)"Ver resumen" else "Abrir panel",color=tinta,style=MaterialTheme.typography.labelLarge)
                    Icon(Icons.Default.ChevronRight,null,tint=tinta,modifier=Modifier.size(18.dp))
                }
            }
        }
    }
}

// Dibujo vectorial en coordenadas de 168 × 150.
@Composable internal fun Plano(modifier:Modifier){
    val noche=MaterialTheme.colorScheme.noche
    Canvas(modifier){
        scale(size.width/168f,pivot=Offset.Zero){
            val luz=if(noche)Color(0xff98caff) else Color(0xffc2edff)
            val azul=if(noche)Color(0xff101d39) else Color(0xff0c388c)
            fun trazo(x:Int,y:Int,a:Int,b:Int,c:Color=luz,w:Float=1f)=drawLine(c,Offset(x.toFloat(),y.toFloat()),Offset(a.toFloat(),b.toFloat()),w)
            fun caja(x:Int,y:Int,a:Int,b:Int,c:Color)=drawRect(c,Offset(x.toFloat(),y.toFloat()),Size(a.toFloat(),b.toFloat()))
            if(noche){
                drawCircle(Brush.radialGradient(listOf(Color(0x608ecaff),Color.Transparent),Offset(72f,52f),30f),30f,Offset(72f,52f))
                drawCircle(Color(0xffe3f0ff),10f,Offset(72f,52f))
                for(i in 0..24)drawCircle(luz.copy(.74f),if(i%4==0)1f else .55f,Offset(13f+(i*47)%151,4f+(i*31)%74))
            }else drawCircle(Color.White.copy(.09f),77f,Offset(115f,99f))
            if(!noche)for(i in 0..10){
                trazo(10+i*16,0,10+i*16,150,luz.copy(.12f),.6f)
                trazo(0,i*16,168,i*16,luz.copy(.12f),.6f)
            }
            for(i in 0..6)caja(i*27,90+i%3*11,23,60,luz.copy(.15f))
            // Grúa, tirantes, contrapeso y gancho
            for(x in listOf(102,109))trazo(x,30,x,144,luz,1.7f)
            for(y in 32..134 step 10){
                trazo(102,y,109,y+10);trazo(109,y,102,y+10)
            }
            trazo(24,24,149,24);trazo(24,31,149,31,luz,2f)
            for(x in 24..137 step 12){trazo(x,31,x+6,24);trazo(x+6,24,x+12,31)}
            trazo(34,24,105,5);trazo(105,5,146,24);trazo(105,5,105,24,luz,2f)
            caja(135,32,14,8,luz);caja(92,32,10,10,luz);caja(94,33,7,6,azul)
            trazo(42,31,42,54);trazo(46,31,46,54);caja(41,53,6,4,luz)
            trazo(44,57,31,65);trazo(44,57,57,65);caja(26,65,36,4,luz)
            fun torre(x:Int,y:Int,n:Int){
                val ancho=n*9+4
                caja(x,y,ancho,150-y,if(noche)Color(0xff3461a0) else Color(0xff609eec))
                caja(x+ancho,y,13,150-y,azul)
                for(j in y..148 step 13){
                    caja(x-2,j,ancho+3,2,luz)
                    caja(x+ancho+1,j,13,2,Color(0xff578de0))
                    for(k in 0 until n)caja(x+3+k*9,j+4,6,8,if(!noche)Color(0xff184fa8) else if((k*3+j+x)%7<2)Color(0xffffd995) else azul)
                }
                for(k in 0..n)trazo(x+1+k*9,y-7,x+1+k*9,y,luz)
            }
            torre(118,62,4);torre(50,84,4);torre(84,112,3);torre(16,123,3)
        }
    }
}
