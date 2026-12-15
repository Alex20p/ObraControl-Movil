package com.quiroz.obras.ui.materiales

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quiroz.obras.data.Material
import com.quiroz.obras.data.Movimiento
import com.quiroz.obras.data.Partida
import com.quiroz.obras.data.Zona
import com.quiroz.obras.data.TipoMovimiento
import com.quiroz.obras.data.cantidadValida
import com.quiroz.obras.data.remote.MovimientoCreateDto
import com.quiroz.obras.ui.SharedViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovimientoMaterialScreen(
    onBack: () -> Unit,
    sharedViewModel: SharedViewModel = viewModel(factory = SharedViewModel.Factory)
) {
    val scope = rememberCoroutineScope()
    val materiales by sharedViewModel.repository.materiales.collectAsState()
    val partidas by sharedViewModel.repository.partidas.collectAsState()
    val zonas by sharedViewModel.repository.zonas.collectAsState()
    val movimientos by sharedViewModel.repository.movimientos.collectAsState()
    val selectedObraId by sharedViewModel.selectedObraId.collectAsState()

    val obraMateriales = materiales.filter { it.obraId == selectedObraId }
    val obraPartidas = partidas.filter { it.obraId == selectedObraId }
    val obraZonas = zonas.filter { it.obraId == selectedObraId }
    val salidas = movimientos.filter { it.obraId == selectedObraId && it.tipo == TipoMovimiento.SALIDA }

    var tipo by remember { mutableStateOf(TipoMovimiento.INGRESO) }
    var materialId by remember { mutableStateOf(obraMateriales.firstOrNull()?.id ?: "") }
    var cantidad by remember { mutableStateOf("") }
    var observacion by remember { mutableStateOf("") }
    var partidaId by remember { mutableStateOf(obraPartidas.firstOrNull()?.id ?: "") }
    var zonaId by remember { mutableStateOf(obraZonas.firstOrNull()?.id ?: "") }
    var salidaId by remember { mutableStateOf(salidas.firstOrNull()?.id ?: "") }

    var matExpanded by remember { mutableStateOf(false) }
    var tipoExpanded by remember { mutableStateOf(false) }
    var partidaExpanded by remember { mutableStateOf(false) }
    var zonaExpanded by remember { mutableStateOf(false) }
    var salidaExpanded by remember { mutableStateOf(false) }

    var errorMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val matSeleccionado = obraMateriales.find { it.id == materialId }
    
    // Generar UUID idempotente al inicializar la pantalla para esta operacion
    val idempotencyKey = remember { UUID.randomUUID().toString() }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0,0,0,0),
                title = { Text("Registrar Movimiento") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (obraMateriales.isEmpty()) {
                Text("No hay materiales registrados en esta obra.", color = MaterialTheme.colorScheme.error)
                return@Column
            }

            // Material
            Box {
                OutlinedButton(onClick = { matExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Material: ${matSeleccionado?.nombre ?: "Seleccionar"}")
                }
                DropdownMenu(expanded = matExpanded, onDismissRequest = { matExpanded = false }) {
                    obraMateriales.forEach { mat ->
                        DropdownMenuItem(
                            text = { Text("${mat.codigo} - ${mat.nombre}") },
                            onClick = { materialId = mat.id; matExpanded = false }
                        )
                    }
                }
            }

            matSeleccionado?.let {
                Text("Saldo disponible: ${it.stockActual} ${it.unidadMedida}", style = MaterialTheme.typography.labelMedium)
            }

            // Tipo
            Box {
                OutlinedButton(onClick = { tipoExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Tipo: ${tipo.name}")
                }
                DropdownMenu(expanded = tipoExpanded, onDismissRequest = { tipoExpanded = false }) {
                    listOf(TipoMovimiento.INGRESO, TipoMovimiento.SALIDA, TipoMovimiento.MERMA, TipoMovimiento.DEVOLUCION).forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.name) },
                            onClick = { tipo = t; tipoExpanded = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = cantidad,
                onValueChange = { cantidad = it },
                label = { Text("Cantidad") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (tipo == TipoMovimiento.SALIDA) {
                if (obraPartidas.isEmpty() || obraZonas.isEmpty()) {
                    Text("Debe registrar partidas y zonas en la obra para realizar salidas.", color = MaterialTheme.colorScheme.error)
                } else {
                    Box {
                        OutlinedButton(onClick = { partidaExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Partida: ${obraPartidas.find { it.id == partidaId }?.nombre ?: "Seleccionar"}")
                        }
                        DropdownMenu(expanded = partidaExpanded, onDismissRequest = { partidaExpanded = false }) {
                            obraPartidas.forEach { p ->
                                DropdownMenuItem(text = { Text(p.nombre) }, onClick = { partidaId = p.id; partidaExpanded = false })
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { zonaExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Zona: ${obraZonas.find { it.id == zonaId }?.nombre ?: "Seleccionar"}")
                        }
                        DropdownMenu(expanded = zonaExpanded, onDismissRequest = { zonaExpanded = false }) {
                            obraZonas.forEach { z ->
                                DropdownMenuItem(text = { Text(z.nombre) }, onClick = { zonaId = z.id; zonaExpanded = false })
                            }
                        }
                    }
                }
            }

            if (tipo == TipoMovimiento.DEVOLUCION) {
                val salidasMat = salidas.filter { it.materialId == materialId }
                if (salidasMat.isEmpty()) {
                    Text("No hay salidas previas de este material para devolver.", color = MaterialTheme.colorScheme.error)
                } else {
                    Box {
                        OutlinedButton(onClick = { salidaExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Salida Origen: ${salidasMat.find { it.id == salidaId }?.let { "${it.fechaHora} - ${it.cantidad}" } ?: "Seleccionar"}")
                        }
                        DropdownMenu(expanded = salidaExpanded, onDismissRequest = { salidaExpanded = false }) {
                            salidasMat.forEach { s ->
                                DropdownMenuItem(text = { Text("${s.fechaHora} | Cant: ${s.cantidad}") }, onClick = { salidaId = s.id; salidaExpanded = false })
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = observacion,
                onValueChange = { observacion = it },
                label = { Text("Observaciones" + if (tipo == TipoMovimiento.MERMA) " (Obligatorio)" else "") },
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg.isNotEmpty()) {
                Text(errorMsg, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val cant = cantidad.cantidadValida()
                    if (cant == null || cant <= 0) {
                        errorMsg = "Ingrese una cantidad válida mayor a cero."
                        return@Button
                    }
                    if (tipo == TipoMovimiento.MERMA && observacion.isBlank()) {
                        errorMsg = "La merma requiere una observación."
                        return@Button
                    }
                    if (tipo == TipoMovimiento.SALIDA && (partidaId.isBlank() || zonaId.isBlank())) {
                        errorMsg = "La salida requiere partida y zona."
                        return@Button
                    }
                    if (tipo == TipoMovimiento.DEVOLUCION && salidaId.isBlank()) {
                        errorMsg = "La devolución requiere seleccionar una salida."
                        return@Button
                    }

                    scope.launch {
                        isLoading = true
                        errorMsg = ""
                        val dto = MovimientoCreateDto(
                            solicitudId = idempotencyKey,
                            materialId = materialId.toLong(),
                            tipo = tipo.name,
                            cantidad = cant,
                            partida = if (tipo == TipoMovimiento.SALIDA) obraPartidas.find { it.id == partidaId }?.nombre else null,
                            zona = if (tipo == TipoMovimiento.SALIDA) obraZonas.find { it.id == zonaId }?.nombre else null,
                            observacion = observacion.ifBlank { null },
                            salidaId = if (tipo == TipoMovimiento.DEVOLUCION) salidaId.toLongOrNull() else null
                        )
                        val success = sharedViewModel.repository.createMovimiento(selectedObraId!!.toLong(), dto)
                        isLoading = false
                        if (success) {
                            onBack()
                        } else {
                            errorMsg = "Error al registrar el movimiento. Verifique los saldos."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min=40.dp),
                shape = RoundedCornerShape(8.dp),
                enabled = !isLoading
            ) {
                if (isLoading) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                else Text("Guardar Movimiento")
            }
        }
    }
}
