package com.quiroz.obras.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quiroz.obras.data.Empresa
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.ui.theme.*

internal val LocalConstructora = compositionLocalOf<UserProfile?> { null }
internal val LocalCambiarEmpresa = compositionLocalOf<() -> Unit> { {} }

@Composable
internal fun ConstructoraActual() {
    val perfil = LocalConstructora.current ?: return
    val cambiar = LocalCambiarEmpresa.current
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Default.Business, null, tint = c.primary)
        Column(Modifier.weight(1f)) {
            Text("Constructora", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(perfil.company, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (perfil.empresas.size > 1) {
            FilledTonalButton(onClick = cambiar) { Text("Cambiar") }
        }
    }
}

@Composable
internal fun Constructoras(empresas: List<Empresa>, modifier: Modifier = Modifier,
                           seleccionar: (Long) -> Unit, salir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Mis constructoras", style = t.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Elige una empresa para ver tus obras.", color = c.onSurfaceVariant)
        }
        items(empresas, key = { it.id }) { empresa ->
            Surface(onClick = { seleccionar(empresa.id) }, shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, c.outlineVariant)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Marca(Icons.Default.Business, Tono.Azul)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(empresa.nombre, style = t.titleMedium, fontWeight = FontWeight.Bold)
                        Text(etiquetaUi(empresa.rol.name), style = t.bodyMedium, color = c.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, "Entrar", tint = c.primary)
                }
            }
        }
        item { OutlinedButton(onClick = salir) { Text("Cambiar cuenta") } }
    }
}
