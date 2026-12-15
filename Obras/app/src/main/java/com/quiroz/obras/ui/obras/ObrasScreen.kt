package com.quiroz.obras.ui.obras

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quiroz.obras.data.EstadoObra
import com.quiroz.obras.data.Obra
import com.quiroz.obras.data.Partida
import com.quiroz.obras.data.Zona
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.ui.SharedViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObrasScreen(
    userRole: UserRole,
    sharedViewModel: SharedViewModel = viewModel(factory = SharedViewModel.Factory)
) {
    val scope = rememberCoroutineScope()
    val obras by sharedViewModel.repository.obras.collectAsState()
    val partidas by sharedViewModel.repository.partidas.collectAsState()
    val zonas by sharedViewModel.repository.zonas.collectAsState()
    val selectedObraId by sharedViewModel.selectedObraId.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showPartidaDialog by remember { mutableStateOf(false) }
    var showZonaDialog by remember { mutableStateOf(false) }

    var newNombre by remember { mutableStateOf("") }
    var newDireccion by remember { mutableStateOf("") }

    var newPartidaNombre by remember { mutableStateOf("") }
    var newPartidaDesc by remember { mutableStateOf("") }
    var newZonaNombre by remember { mutableStateOf("") }
    var newZonaDesc by remember { mutableStateOf("") }

    val filteredObras = obras.filter { it.nombre.contains(searchQuery, ignoreCase = true) || it.direccion.contains(searchQuery, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis obras") },
                actions = {
                    if (userRole == UserRole.ADMINISTRADOR) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.padding(end = 12.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nueva obra", fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )

        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar obra por nombre o dirección") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredObras) { obra ->
                    val obraPartidas = partidas.filter { it.obraId == obra.id }
                    val obraZonas = zonas.filter { it.obraId == obra.id }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = obra.nombre, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (obra.estado == EstadoObra.ACTIVA) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                                ) {
                                    Text(
                                        text = obra.estado.name,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 11.sp,
                                        color = if (obra.estado == EstadoObra.ACTIVA) Color(0xFF2E7D32) else Color(0xFFEF6C00),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = obra.direccion, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(text = "Partidas (${obraPartidas.size}): ${obraPartidas.joinToString { it.nombre }}", fontSize = 12.sp)
                            Text(text = "Zonas (${obraZonas.size}): ${obraZonas.joinToString { it.nombre }}", fontSize = 12.sp)

                            if (userRole == UserRole.ADMINISTRADOR) {
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            sharedViewModel.selectObra(obra.id)
                                            showPartidaDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Nueva partida", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    }
                                    Button(
                                        onClick = {
                                            sharedViewModel.selectObra(obra.id)
                                            showZonaDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiary,
                                            contentColor = MaterialTheme.colorScheme.onTertiary
                                        )
                                    ) {
                                        Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Nueva zona", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Registrar Nueva Obra") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newNombre, onValueChange = { newNombre = it }, label = { Text("Nombre de la Obra") })
                        OutlinedTextField(value = newDireccion, onValueChange = { newDireccion = it }, label = { Text("Dirección") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (newNombre.isNotBlank() && newDireccion.isNotBlank()) {
                            scope.launch {
                                sharedViewModel.repository.createObra(
                                    newNombre,
                                    newDireccion
                                )
                                newNombre = ""
                                newDireccion = ""
                                showAddDialog = false
                            }
                        }
                    }) {
                        Text("Guardar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancelar") }
                }
            )
        }

        if (showPartidaDialog) {
            AlertDialog(
                onDismissRequest = { showPartidaDialog = false },
                title = { Text("Crear Partida de Trabajo") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newPartidaNombre, onValueChange = { newPartidaNombre = it }, label = { Text("Nombre de Partida") })
                        OutlinedTextField(value = newPartidaDesc, onValueChange = { newPartidaDesc = it }, label = { Text("Descripción") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (newPartidaNombre.isNotBlank() && selectedObraId != null) {
                            scope.launch {
                                sharedViewModel.repository.createPartida(selectedObraId!!.toLong(), newPartidaNombre, newPartidaDesc)
                                newPartidaNombre = ""
                                newPartidaDesc = ""
                                showPartidaDialog = false
                            }
                        }
                    }) { Text("Crear") }
                },
                dismissButton = { TextButton(onClick = { showPartidaDialog = false }) { Text("Cancelar") } }
            )
        }

        if (showZonaDialog) {
            AlertDialog(
                onDismissRequest = { showZonaDialog = false },
                title = { Text("Crear Zona Física") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newZonaNombre, onValueChange = { newZonaNombre = it }, label = { Text("Nombre de Zona") })
                        OutlinedTextField(value = newZonaDesc, onValueChange = { newZonaDesc = it }, label = { Text("Descripción") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (newZonaNombre.isNotBlank() && selectedObraId != null) {
                            scope.launch {
                                sharedViewModel.repository.createZona(selectedObraId!!.toLong(), newZonaNombre, newZonaDesc)
                                newZonaNombre = ""
                                newZonaDesc = ""
                                showZonaDialog = false
                            }
                        }
                    }) { Text("Crear") }
                },
                dismissButton = { TextButton(onClick = { showZonaDialog = false }) { Text("Cancelar") } }
            )
        }
    }
}
