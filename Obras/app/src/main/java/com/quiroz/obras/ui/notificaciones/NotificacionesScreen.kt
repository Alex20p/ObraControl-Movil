package com.quiroz.obras.ui.notificaciones

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.NotificacionItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificacionesScreen(onNavigateTarget: (String) -> Unit) {
    var notifications by remember {
        mutableStateOf(
            listOf(
                NotificacionItem(
                    id = "NOT-001",
                    titulo = "Stock Crítico: Cemento Portland Tipo I",
                    mensaje = "El stock del material Cemento Portland Tipo I ha descendido a 12 bolsas (Mínimo: 20 bolsas).",
                    fecha = "2025-02-23 08:30",
                    leida = false,
                    tipo = "STOCK",
                    targetRoute = "materiales"
                ),
                NotificacionItem(
                    id = "NOT-002",
                    titulo = "Nueva Solicitud de Despacho",
                    mensaje = "El Ing. Residentes ha solicitado 40 varillas de Acero corrugado para el Bloque B.",
                    fecha = "2025-02-23 10:15",
                    leida = false,
                    tipo = "SOLICITUD",
                    targetRoute = "solicitudes"
                ),
                NotificacionItem(
                    id = "NOT-003",
                    titulo = "Avance de Obra Registrado",
                    mensaje = "Se ha actualizado el avance de la partida Asentado de muros al 65%.",
                    fecha = "2025-02-22 16:45",
                    leida = true,
                    tipo = "AVANCE",
                    targetRoute = "evidencias"
                )
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Centro de Notificaciones") },
                actions = {
                    TextButton(onClick = {
                        notifications = notifications.map { it.copy(leida = true) }
                    }) {
                        Text("Marcar leídas")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                notifications = notifications.map { if (it.id == item.id) it.copy(leida = true) else it }
                                item.targetRoute?.let { onNavigateTarget(it) }
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (!item.leida) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.tipo == "STOCK") Icons.Default.Warning else Icons.Default.Notifications,
                                contentDescription = null,
                                tint = if (item.tipo == "STOCK") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titulo,
                                    fontWeight = if (!item.leida) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.mensaje,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.fecha,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
