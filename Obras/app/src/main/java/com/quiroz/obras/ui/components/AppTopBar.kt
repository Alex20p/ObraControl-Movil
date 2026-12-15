package com.quiroz.obras.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.Obra

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    empresa: String = "ObraControl",
    selectedObra: Obra?,
    unreadNotificationsCount: Int,
    cambiar: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {


    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable(enabled=selectedObra!=null,onClick=cambiar)
                    .heightIn(min = 48.dp)
            ) {
                Column(Modifier.weight(1f,false)) {
                    Text(
                        text = selectedObra?.nombre ?: empresa,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if(selectedObra==null)"Administración" else "$empresa · Cambiar obra",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedObra!=null) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Mis obras",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

            }
        },
        actions = {
            IconButton(onClick = onNotificationsClick) {
                BadgedBox(
                    badge = {
                        if (unreadNotificationsCount > 0) {
                            Badge {
                                Text(if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notificaciones"
                    )
                }
            }
            AccesoPerfil(onProfileClick)
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
internal fun AccesoPerfil(abrir: () -> Unit) {
    IconButton(onClick = abrir, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Default.AccountCircle, contentDescription = "Mi perfil",
            modifier = Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun CabeceraMisObras(volver: (() -> Unit)?, abrir: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (volver != null) {
                IconButton(onClick = volver) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = MaterialTheme.colorScheme.primary)
                }
            } else Spacer(Modifier.width(16.dp))
            Text("Mis obras", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            AccesoPerfil(abrir)
        }
    }
}
