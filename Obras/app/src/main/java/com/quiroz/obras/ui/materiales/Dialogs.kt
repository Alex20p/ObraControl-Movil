package com.quiroz.obras.ui.materiales

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.Material
import com.quiroz.obras.data.cantidadValida
import com.quiroz.obras.data.remote.MaterialCreateDto
import com.quiroz.obras.data.remote.MovimientoCreateDto
import com.quiroz.obras.ui.SharedViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ConteoDialog(material: Material, sharedViewModel: SharedViewModel, onDismiss: () -> Unit) {
    var fisico by remember { mutableStateOf("") }
    var motivo by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conteo Físico") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saldo esperado: ${material.stockActual} ${material.unidadMedida}")
                OutlinedTextField(value = fisico, onValueChange = { fisico = it }, label = { Text("Cantidad física real") })
                OutlinedTextField(value = motivo, onValueChange = { motivo = it }, label = { Text("Motivo de diferencia (si aplica)") })
                if (errorMsg.isNotEmpty()) Text(errorMsg, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val cantidadFisica = fisico.cantidadValida()
                if (cantidadFisica == null) {
                    errorMsg = "Ingresa una cantidad física válida."
                    return@Button
                }
                val diff = kotlin.math.abs(cantidadFisica - material.stockActual)
                if (diff > 0 && motivo.isBlank()) {
                    errorMsg = "Indica el motivo de la diferencia."
                    return@Button
                }
                scope.launch {
                    val success = sharedViewModel.repository.createMovimiento(
                        obraId = material.obraId.toLong(),
                        dto = MovimientoCreateDto(
                            solicitudId = UUID.randomUUID().toString(),
                            materialId = material.id.toLong(),
                            tipo = "CONTEO",
                            cantidad = cantidadFisica, // el endpoint espera cantidad fisica en CONTEO
                            saldoEsperado = material.stockActual,
                            observacion = motivo.ifBlank { "Saldo verificado en almacén" }
                        )
                    )
                    if (success) onDismiss() else errorMsg = "Error al registrar conteo."
                }
            }) { Text("Confirmar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun NivelesDialog(material: Material, sharedViewModel: SharedViewModel, onDismiss: () -> Unit) {
    var minimo by remember { mutableStateOf(material.stockMinimo.toString()) }
    var objetivo by remember { mutableStateOf(material.objetivo.toString()) }
    var errorMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustar Niveles de Stock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = minimo, onValueChange = { minimo = it }, label = { Text("Stock Mínimo") })
                OutlinedTextField(value = objetivo, onValueChange = { objetivo = it }, label = { Text("Stock Objetivo") })
                if (errorMsg.isNotEmpty()) Text(errorMsg, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val min = minimo.cantidadValida()
                val obj = objetivo.cantidadValida()
                if (min == null || obj == null) {
                    errorMsg = "Ingresa cantidades válidas."
                    return@Button
                }
                if (obj <= min) {
                    errorMsg = "El objetivo debe ser mayor al mínimo."
                    return@Button
                }
                scope.launch {
                    // Update material through PUT endpoint
                    val success = sharedViewModel.repository.updateMaterial(
                        obraId = material.obraId.toLong(),
                        id = material.id.toLong(),
                        dto = MaterialCreateDto(
                            codigo = material.codigo,
                            nombre = material.nombre,
                            unidad = material.unidadMedida,
                            ubicacion = material.ubicacion,
                            costoUnitario = material.costoUnitario,
                            stockMinimo = min,
                            stockObjetivo = obj
                        )
                    )
                    if (success) onDismiss() else errorMsg = "Error al actualizar niveles."
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
