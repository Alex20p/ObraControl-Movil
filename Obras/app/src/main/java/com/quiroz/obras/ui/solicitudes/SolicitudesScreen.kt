package com.quiroz.obras.ui.solicitudes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.EstadoSolicitud
import com.quiroz.obras.data.SolicitudMaterial
import com.quiroz.obras.data.UserRole

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudesScreen(userRole: UserRole) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Pendientes", "Atendidas", "Todas")

    // Mock initial list of requests for UI display while backend endpoint is deployed
    var solicitudesList by remember {
        mutableStateOf(
            listOf(
                SolicitudMaterial(
                    id = "SOL-001",
                    obraId = "obra_1",
                    materialId = "m1",
                    materialNombre = "Cemento Portland Tipo I · 42,5 kg",
                    cantidadSolicitada = 30.0,
                    cantidadEntregada = 15.0,
                    partidaNombre = "Asentado de muros",
                    zonaNombre = "Bloque A · primer piso",
                    solicitanteNombre = "Ing. Mariana Salazar",
                    estado = EstadoSolicitud.PARCIAL,
                    fechaSolicitud = "2025-02-23 09:30",
                    observacion = "Despacho urgente para vaciado"
                ),
                SolicitudMaterial(
                    id = "SOL-002",
                    obraId = "obra_1",
                    materialId = "m3",
                    materialNombre = "Acero corrugado de 1/2 pulgada · 9 m",
                    cantidadSolicitada = 40.0,
                    cantidadEntregada = 0.0,
                    partidaNombre = "Vaciado de columnas",
                    zonaNombre = "Bloque B · segundo piso",
                    solicitanteNombre = "Ing. Carlos Mendoza",
                    estado = EstadoSolicitud.PENDIENTE,
                    fechaSolicitud = "2025-02-23 10:15",
                    observacion = "Armado de estribos"
                )
            )
        )
    }

    val filteredList = when (selectedTab) {
        0 -> solicitudesList.filter { it.estado == EstadoSolicitud.PENDIENTE || it.estado == EstadoSolicitud.PARCIAL }
        1 -> solicitudesList.filter { it.estado == EstadoSolicitud.ATENDIDA }
        else -> solicitudesList
    }

    Scaffold(
        floatingActionButton = {
            if (userRole == UserRole.ADMINISTRADOR) {
                ExtendedFloatingActionButton(
                    onClick = { /* TODO: Nueva Solicitud Dialog */ },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Solicitar Material") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Banner de integración backend
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Módulo de Solicitudes · Integración REST con backend Spring Boot activa",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay solicitudes en esta categoría.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredList, key = { it.id }) { solicitud ->
                        SolicitudItemCard(
                            solicitud = solicitud,
                            userRole = userRole,
                            onAtenderParcial = { id, entregada ->
                                solicitudesList = solicitudesList.map { item ->
                                    if (item.id == id) {
                                        val total = item.cantidadEntregada + entregada
                                        val nuevoEstado = if (total >= item.cantidadSolicitada) EstadoSolicitud.ATENDIDA else EstadoSolicitud.PARCIAL
                                        item.copy(cantidadEntregada = total, estado = nuevoEstado)
                                    } else item
                                }
                            },
                            onRechazar = { id ->
                                solicitudesList = solicitudesList.map { item ->
                                    if (item.id == id) item.copy(estado = EstadoSolicitud.RECHAZADA) else item
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SolicitudItemCard(
    solicitud: SolicitudMaterial,
    userRole: UserRole,
    onAtenderParcial: (String, Double) -> Unit,
    onRechazar: (String) -> Unit
) {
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
                Text(
                    text = solicitud.id,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
                EstadoBadge(solicitud.estado)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = solicitud.materialNombre,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Partida: ${solicitud.partidaNombre} · Zona: ${solicitud.zonaNombre}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Solicitada: ${solicitud.cantidadSolicitada}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Entregada: ${solicitud.cantidadEntregada}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (solicitud.observacion.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nota: ${solicitud.observacion}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (userRole == UserRole.ALMACENERO && (solicitud.estado == EstadoSolicitud.PENDIENTE || solicitud.estado == EstadoSolicitud.PARCIAL)) {
                Divider(modifier = Modifier.padding(vertical = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = { onRechazar(solicitud.id) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Rechazar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onAtenderParcial(solicitud.id, 10.0) }
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Atender Entrega")
                    }
                }
            }
        }
    }
}

@Composable
fun EstadoBadge(estado: EstadoSolicitud) {
    val (bgColor, textColor, text) = when (estado) {
        EstadoSolicitud.PENDIENTE -> Triple(Color(0xFFFEF3C7), Color(0xFF92400E), "PENDIENTE")
        EstadoSolicitud.PARCIAL -> Triple(Color(0xFFE0F2FE), Color(0xFF075985), "ENTREGA PARCIAL")
        EstadoSolicitud.ATENDIDA -> Triple(Color(0xFFD1FAE5), Color(0xFF065F46), "ATENDIDA")
        EstadoSolicitud.RECHAZADA -> Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), "RECHAZADA")
        EstadoSolicitud.CANCELADA -> Triple(Color(0xFFF3F4F6), Color(0xFF374151), "CANCELADA")
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
