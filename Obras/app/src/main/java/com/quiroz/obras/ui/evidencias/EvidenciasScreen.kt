package com.quiroz.obras.ui.evidencias

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.AvanceEvidencia
import com.quiroz.obras.data.UserRole

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenciasScreen(userRole: UserRole) {
    var evidenciasList by remember {
        mutableStateOf(
            listOf(
                AvanceEvidencia(
                    id = "EV-101",
                    obraId = "obra_1",
                    partidaNombre = "Asentado de muros",
                    zonaNombre = "Bloque A · primer piso",
                    avancePorcentaje = 65.0,
                    descripcion = "Conclusión del levantamiento de muros de ladrillo King Kong en el sector norte.",
                    fechaRegistro = "2025-02-22 16:45",
                    registradoPor = "Ing. Residentes ObraControl"
                ),
                AvanceEvidencia(
                    id = "EV-102",
                    obraId = "obra_1",
                    partidaNombre = "Vaciado de columnas",
                    zonaNombre = "Bloque A · primer piso",
                    avancePorcentaje = 40.0,
                    descripcion = "Encofrado y armado de acero de refuerzo para columnas C-1 y C-2.",
                    fechaRegistro = "2025-02-21 11:30",
                    registradoPor = "Ing. Residentes ObraControl"
                )
            )
        )
    }

    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (userRole == UserRole.ADMINISTRADOR) {
                ExtendedFloatingActionButton(
                    onClick = { showDialog = true },
                    icon = { Icon(Icons.Default.AddAPhoto, contentDescription = null) },
                    text = { Text("Registrar Evidencia") }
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
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Galería y Seguimiento de Avances",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Evidencias fotográficas del progreso físico ponderado de la obra.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(evidenciasList, key = { it.id }) { evidencia ->
                    EvidenciaCard(evidencia = evidencia)
                }
            }
        }

        if (showDialog) {
            NuevoAvanceDialog(
                onDismiss = { showDialog = false },
                onSave = { nuevaEvidencia ->
                    evidenciasList = listOf(nuevaEvidencia) + evidenciasList
                    showDialog = false
                }
            )
        }
    }
}

@Composable
fun EvidenciaCard(evidencia: AvanceEvidencia) {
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
                    text = evidencia.partidaNombre,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${evidencia.avancePorcentaje.toInt()}% Avance",
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Zona: ${evidencia.zonaNombre}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Photo Gallery Placeholder Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Fotografía de Avance Adjunta",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = evidencia.descripcion,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Registrado por: ${evidencia.registradoPor} · ${evidencia.fechaRegistro}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NuevoAvanceDialog(
    onDismiss: () -> Unit,
    onSave: (AvanceEvidencia) -> Unit
) {
    var descripcion by remember { mutableStateOf("") }
    var porcentajeText by remember { mutableStateOf("50") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Avance con Evidencia") },
        text = {
            Column {
                OutlinedTextField(
                    value = porcentajeText,
                    onValueChange = { porcentajeText = it },
                    label = { Text("Porcentaje de Avance (%)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Observaciones del Avance") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    TextButton(onClick = { /* Capturar con Cámara */ }) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cámara")
                    }
                    TextButton(onClick = { /* Seleccionar Galería */ }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galería")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pct = porcentajeText.toDoubleOrNull() ?: 0.0
                    onSave(
                        AvanceEvidencia(
                            id = "EV-${System.currentTimeMillis() % 1000}",
                            obraId = "obra_1",
                            partidaNombre = "Asentado de muros",
                            zonaNombre = "Bloque A · primer piso",
                            avancePorcentaje = pct,
                            descripcion = descripcion.ifBlank { "Avance de obra registrado" },
                            fechaRegistro = "2025-02-23 12:00",
                            registradoPor = "Ing. Residente"
                        )
                    )
                }
            ) {
                Text("Guardar Evidencia")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
