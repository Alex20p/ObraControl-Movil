package com.quiroz.obras.ui.kardex

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import com.quiroz.obras.ui.main.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quiroz.obras.data.TipoMovimiento
import com.quiroz.obras.data.etiqueta
import com.quiroz.obras.data.medida
import com.quiroz.obras.ui.SharedViewModel

@Composable
fun KardexScreen(
    sharedViewModel: SharedViewModel = viewModel(factory = SharedViewModel.Factory)
) {
    val movimientos by sharedViewModel.repository.movimientos.collectAsState()
    val materiales by sharedViewModel.repository.materiales.collectAsState()
    val selectedObraId by sharedViewModel.selectedObraId.collectAsState()

    val obraMovimientos = movimientos.filter { it.obraId == selectedObraId }
    val obraMateriales = materiales.filter { it.obraId == selectedObraId }

    var selectedMaterialId by remember(selectedObraId) { mutableStateOf<String?>(null) }
    var selectedTipo by remember { mutableStateOf<TipoMovimiento?>(null) }
    
    var matExpanded by remember { mutableStateOf(false) }
    var tipoExpanded by remember { mutableStateOf(false) }

    val filtered = obraMovimientos.filter {
        (selectedMaterialId == null || it.materialId == selectedMaterialId) &&
        (selectedTipo == null || it.tipo == selectedTipo)
    }.sortedByDescending { it.id.toLongOrNull() ?: 0L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Historial de movimientos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = { matExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(obraMateriales.find { it.id == selectedMaterialId }?.nombre ?: "Todos los materiales")
                    }
                    DropdownMenu(expanded = matExpanded, onDismissRequest = { matExpanded = false }) {
                        DropdownMenuItem(text = { Text("Todos los materiales") }, onClick = { selectedMaterialId = null; matExpanded = false })
                        obraMateriales.forEach { mat ->
                            DropdownMenuItem(text = { Text(mat.nombre) }, onClick = { selectedMaterialId = mat.id; matExpanded = false })
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = { tipoExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedTipo?.etiqueta ?: "Todos los tipos")
                    }
                    DropdownMenu(expanded = tipoExpanded, onDismissRequest = { tipoExpanded = false }) {
                        DropdownMenuItem(text = { Text("Todos los tipos") }, onClick = { selectedTipo = null; tipoExpanded = false })
                        TipoMovimiento.values().forEach { t ->
                            DropdownMenuItem(text = { Text(t.etiqueta) }, onClick = { selectedTipo = t; tipoExpanded = false })
                        }
                    }
                }
            }

        }
        if (filtered.isEmpty()) {
            item { Nota("No hay movimientos registrados con los filtros actuales.") }
        }
        items(filtered, key = { it.id }) { mov ->
            val mat = obraMateriales.find { it.id == mov.materialId }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(mat?.nombre ?: "Material",style=MaterialTheme.typography.titleMedium)
                    Nota(fechaCorta(mov.fechaHora))
                    Spacer(Modifier.height(12.dp))
                    Text(juntos(mov.tipo.etiqueta,mov.cantidad.medida()+" "+mat?.unidadMedida.orEmpty()),
                        style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                    Nota("Saldo de "+mov.saldoAnterior.medida()+" a "+mov.saldoPosterior.medida()+" "+mat?.unidadMedida.orEmpty())
                    val destino=juntos(mov.partidaId.orEmpty(),mov.zonaId.orEmpty())
                    val nota=textoSeguro(mov.observacion)
                    val persona=textoSeguro(mov.responsable)
                    var open by remember{mutableStateOf(false)}
                    if(juntos(destino,nota,persona).isNotEmpty()){
                        if(open){
                            Spacer(Modifier.height(12.dp))
                            Nota(destino)
                            Nota(nota)
                            Nota(persona)
                        }
                        Accion(if(open) "Ver menos" else "Ver más",
                        if(open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, Tono.Azul, compacta=true) { open = !open }
                    }
                }
            }
        }
    }
}
