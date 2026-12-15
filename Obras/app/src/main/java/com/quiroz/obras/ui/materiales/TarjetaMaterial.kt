package com.quiroz.obras.ui.materiales

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.Material
import com.quiroz.obras.ui.main.*

@Composable internal fun TarjetaMaterial(mat:Material,categoria:String,admin:Boolean,contar:()->Unit,ajustar:()->Unit){
    val vacio=mat.stockActual<=0
    val bajo=mat.stockActual<=mat.stockMinimo
    val tono=when{vacio->Tono.Rosa;bajo->Tono.Ambar;else->Tono.Verde}
    val color=tono.color()
    var open by remember(mat.id){mutableStateOf(false)}
    Ficha{
        val c=MaterialTheme.colorScheme
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
            Marca(Icons.Default.Inventory2,Tono.Azul)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(mat.nombre,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                Nota(categoria)
            }
            Column(horizontalAlignment=Alignment.End){
                Text(cifra(mat.stockActual.toString()),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Nota(mat.unidadMedida)
            }
        }
        if(bajo){
            val faltan = mat.stockMinimo.toBigDecimal() - mat.stockActual.toBigDecimal()
            val unidad = if (faltan.compareTo(java.math.BigDecimal.ONE)==0)
                when(mat.unidadMedida.lowercase()){
                    "unidades" -> "unidad"
                    "bolsas","cajas","sacos","piezas","litros","metros" -> mat.unidadMedida.dropLast(1)
                    else -> mat.unidadMedida
                } else mat.unidadMedida
            val aviso = when {
                vacio -> "Sin existencias"
                faltan.signum()==0 -> "Queda la cantidad mínima"
                else -> (if(faltan.compareTo(java.math.BigDecimal.ONE)==0) "Falta " else "Faltan ") +
                    cifra(faltan.toPlainString())+" "+unidad+" para llegar al mínimo"
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Box(Modifier.size(8.dp).background(color,androidx.compose.foundation.shape.CircleShape))
                Text(aviso,color=color,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
            }
        }
        if(open){
            HorizontalDivider()
            Nota(juntos(mat.codigo,mat.ubicacion))
            if(mat.objetivo>0){
                Nota(juntos("Mínimo "+cifra(mat.stockMinimo.toString()),"Objetivo "+cifra(mat.objetivo.toString())))
                LinearProgressIndicator(progress={(mat.stockActual/mat.objetivo).toFloat().coerceIn(0f,1f)},
                    color=c.primary,trackColor=c.primaryContainer,modifier=Modifier.fillMaxWidth().height(5.dp))
            }else if(!bajo)Nota("Mínimo "+cifra(mat.stockMinimo.toString()))
            if(admin){
                Text("Precio por unidad  "+cifra(mat.costoUnitario.toString(),true),style=MaterialTheme.typography.bodyMedium)
                Accion("Contar existencias",Icons.Default.Calculate,Tono.Azul,Modifier.fillMaxWidth(),click=contar)
                Accion("Ajustar niveles",Icons.Default.Tune,Tono.Azul,Modifier.fillMaxWidth(),click=ajustar)
            }
        }
        TextButton(onClick={open=!open},modifier=Modifier.fillMaxWidth()){
            Text(if(open)"Ver menos" else "Ver detalles")
            Icon(if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)
        }
    }
}
