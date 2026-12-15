package com.quiroz.obras.ui.materiales

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.quiroz.obras.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quiroz.obras.ui.main.*
import com.quiroz.obras.data.cantidadValida

internal fun validarMaterial(paso:Int,v:Map<String,String>):String?{
    fun dato(k:String)=v[k].orEmpty().trim()
    return when(paso){
        0->when{
            dato("nombre").length !in 1..150->"Escribe un nombre de hasta 150 caracteres."
            dato("codigo").length !in 1..40->"Escribe un código de hasta 40 caracteres."
            else->null
        }
        1->when{
            dato("unidad").length !in 1..30->"Indica la unidad, por ejemplo, bolsas o kilos."
            dato("ubicacion").length !in 1..150->"Indica dónde guardarás el material."
            dato("costoUnitario").cantidadValida()==null ||
                !dato("costoUnitario").matches(Regex("[0-9]+([.,][0-9]{1,2})?"))->"Usa un precio desde cero con hasta dos decimales."
            else->null
        }
        else->{
            val min=dato("stockMinimo").cantidadValida()
            val meta=dato("stockObjetivo").cantidadValida()
            when{
                min==null||meta==null->"Escribe cantidades desde cero con hasta tres decimales."
                meta<=min->"La cantidad objetivo debe superar al mínimo."
                else->null
            }
        }
    }
}

@Composable internal fun AltaMaterial(valores:MutableMap<String,String>,categorias:Map<String,String>,
    ocupado:Boolean,error:String,cerrar:()->Unit,guardar:()->Unit,editar:Boolean=false,descripcion:Boolean=false){
    var paso by remember{mutableIntStateOf(0)}
    var aviso by remember{mutableStateOf<String?>(null)}
    val tono=Tono.Azul
    val color=tono.color()
    val campos=listOf(listOf("nombre","codigo","categoriaId?")+if(descripcion)listOf("descripcion?") else emptyList(),
        listOf("unidad","ubicacion","costoUnitario"),listOf("stockMinimo","stockObjetivo"))
    Dialog(onDismissRequest={if(!ocupado)cerrar()},properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnClickOutside=false)){
        Surface(Modifier.imePadding().padding(14.dp).widthIn(max=480.dp).fillMaxWidth(),shape=RoundedCornerShape(24.dp)){
            Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(editar)"Editar material" else "Nuevo material",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    IconButton(enabled=!ocupado,onClick=cerrar){Icon(Icons.Default.Close,"Cancelar")}
                }
                if(ocupado)LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress={(paso+1)/3f},modifier=Modifier.fillMaxWidth(),color=color)
                key(paso){
                    Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Surface(shape=RoundedCornerShape(16.dp),color=color.copy(alpha=.11f)){
                            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                                Marca(listOf(Icons.Default.Inventory2,Icons.Default.Sell,Icons.Default.Notifications)[paso],tono)
                                Column{
                                    Text("Paso "+(paso+1)+" de 3",style=MaterialTheme.typography.labelMedium,color=color)
                                    Text(listOf("Identifica el material","Precio y ubicación","Aviso de reposición")[paso],style=MaterialTheme.typography.titleMedium,color=color)
                                }
                            }
                        }
                        Nota(listOf("El código debe ser único en esta obra. Por ejemplo, CEM-01.",
                            "Indica cómo se mide y cuánto cuesta una unidad.",
                            "El mínimo indica cuándo reponer. El objetivo es la cantidad que quieres tener.")[paso])
                        campos[paso].forEach{k->
                            Campo(k,valores[k.removeSuffix("?")].orEmpty(),if(k=="categoriaId?")categorias else emptyMap(),
                                k in listOf("stockMinimo","stockObjetivo","costoUnitario")){
                                valores[k.removeSuffix("?")]=it;aviso=null
                            }
                        }
                        if(paso==2&&!editar)Nota("El material empezará en cero. Registra un ingreso para sumar existencias.")
                    }
                }
                val mensaje=aviso?:error.takeIf{paso==2}
                if(!mensaje.isNullOrBlank())Text(mensaje,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    OutlinedButton(enabled=!ocupado,onClick={if(paso==0)cerrar() else{paso--;aviso=null}}){Text(if(paso==0)"Cancelar" else "Atrás")}
                    Button(colors=coloresAccion(),enabled=!ocupado,modifier=Modifier.weight(1f),onClick={
                        aviso=validarMaterial(paso,valores)
                        if(aviso==null){if(paso<2)paso++ else guardar()}
                    }){Text(if(ocupado)"Espera…" else if(paso==2)"Guardar" else "Siguiente")}
                }
            }
        }
    }
}
