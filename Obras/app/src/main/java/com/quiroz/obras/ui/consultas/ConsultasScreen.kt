package com.quiroz.obras.ui.consultas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.ConsultaPropietario
import com.quiroz.obras.data.UserRole

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsultasScreen(userRole: UserRole) {
    var consultas by remember {
        mutableStateOf(
            listOf(
                ConsultaPropietario(
                    id = "CONS-01",
                    obraId = "obra_1",
                    propietarioNombre = "Sr. Roberto Silva",
                    asunto = "Consulta sobre entrega de la partida de acabados",
                    mensaje = "Estimado Ingeniero, desearía saber si el vaciado del primer piso se mantiene para la fecha programada.",
                    respuestaIngeniero = "Estimado Sr. Silva, confirmamos que la fecha se mantiene conforme al cronograma.",
                    fecha = "2025-02-22 14:00",
                    atendida = true
                )
            )
        )
    }

    var nuevoAsunto by remember { mutableStateOf("") }
    var nuevoMensaje by remember { mutableStateOf("") }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Consultas y Observaciones al Ingeniero",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Canal directo de comunicación entre el Propietario y el Ingeniero Residente.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (userRole == UserRole.PROPIETARIO) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Enviar Nueva Consulta", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nuevoAsunto,
                            onValueChange = { nuevoAsunto = it },
                            label = { Text("Asunto") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nuevoMensaje,
                            onValueChange = { nuevoMensaje = it },
                            label = { Text("Detalle de la consulta u observación") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (nuevoAsunto.isNotBlank() && nuevoMensaje.isNotBlank()) {
                                    consultas = listOf(
                                        ConsultaPropietario(
                                            id = "CONS-${System.currentTimeMillis() % 1000}",
                                            obraId = "obra_1",
                                            propietarioNombre = "Propietario",
                                            asunto = nuevoAsunto,
                                            mensaje = nuevoMensaje,
                                            fecha = "2025-02-23 12:30",
                                            atendida = false
                                        )
                                    ) + consultas
                                    nuevoAsunto = ""
                                    nuevoMensaje = ""
                                }
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Enviar Consulta")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(consultas, key = { it.id }) { consulta ->
                    ConsultaItemCard(consulta = consulta)
                }
            }
        }
    }
}

@Composable
fun ConsultaItemCard(consulta: ConsultaPropietario) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(consulta.asunto, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(consulta.fecha, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(consulta.mensaje, fontSize = 13.sp)

            consulta.respuestaIngeniero?.let { resp ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Respuesta del Ingeniero Residente:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = resp,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}
