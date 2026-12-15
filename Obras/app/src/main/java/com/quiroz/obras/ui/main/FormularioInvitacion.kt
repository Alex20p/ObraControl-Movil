package com.quiroz.obras.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.ui.theme.*

@Composable
internal fun FormularioInvitacion(perfil: UserProfile, obra: String?, nombreObra: String,
    valores: MutableMap<String,String>, adicionales: MutableList<Long>, ocupado: Boolean, enviar: () -> Unit) {
    val c=MaterialTheme.colorScheme
    val t=MaterialTheme.typography
    val otras=perfil.obrasAutorizadas.filter { it.id!=obra }
    val listo=listOf("nombre","apellido","correo","rolInvitado").all { !valores[it].isNullOrBlank() }
    Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Agregar al equipo",style=t.headlineSmall,fontWeight=FontWeight.Bold)
        Surface(color=c.primaryContainer,shape=RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Apartment,null)
                Column {
                    Text(perfil.company,style=t.labelLarge)
                    Text(nombreObra,style=t.titleMedium,fontWeight=FontWeight.Bold)
                }
            }
        }
        Ficha {
            Text("Datos de la persona",style=t.titleMedium,fontWeight=FontWeight.Bold)
            listOf("nombre" to "Nombre","apellido" to "Apellido","correo" to "Correo personal",
                "telefono" to "Teléfono (opcional)").forEach { (k,titulo) ->
                OutlinedTextField(value=valores[k].orEmpty(),onValueChange={valores[k]=it},
                    modifier=Modifier.fillMaxWidth(),label={Text(titulo)},enabled=!ocupado,
                    singleLine=true,shape=RoundedCornerShape(14.dp),keyboardOptions=KeyboardOptions(
                        keyboardType=when(k) {
                            "correo" -> KeyboardType.Email
                            "telefono" -> KeyboardType.Phone
                            else -> KeyboardType.Text
                        }))
            }
        }
        ElegirRol(valores["rolInvitado"].orEmpty()){ if(!ocupado) valores["rolInvitado"]=it }
        if(otras.isNotEmpty()) Ficha {
            Text("Otras obras (opcional)",style=t.titleMedium,fontWeight=FontWeight.SemiBold)
            otras.forEach { otra ->
                val id=otra.id.toLong()
                Row(Modifier.fillMaxWidth().toggleable(id in adicionales,enabled=!ocupado) {
                    if(it) adicionales.add(id) else adicionales.remove(id)
                }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(id in adicionales,null)
                    Spacer(Modifier.width(12.dp))
                    Text(otra.nombre)
                }
            }
        }
        Nota("Si ya está en el equipo, conservará su rol y se le asignarán las obras seleccionadas.")
        Button(colors=coloresAccion(),modifier=Modifier.fillMaxWidth(),
            enabled=listo&&!ocupado,onClick=enviar) {
            Icon(Icons.Default.PersonAdd,null)
            Spacer(Modifier.width(10.dp))
            Text("Dar acceso")
        }
    }
}
