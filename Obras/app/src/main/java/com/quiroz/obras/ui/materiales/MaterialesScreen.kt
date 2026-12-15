package com.quiroz.obras.ui.materiales

import androidx.compose.foundation.layout.*
import com.quiroz.obras.ui.main.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quiroz.obras.data.Material
import com.quiroz.obras.data.CategoriaMaterial
import com.quiroz.obras.data.Obra
import com.quiroz.obras.data.UserRole
import com.quiroz.obras.data.cantidadValida
import com.quiroz.obras.data.remote.MaterialCreateDto
import com.quiroz.obras.ui.SharedViewModel
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialesScreen(
    userRole: UserRole,
    onRegistrarMovimiento: () -> Unit = {},
    onVerKardex: () -> Unit = {},
    sharedViewModel: SharedViewModel = viewModel(factory = SharedViewModel.Factory)
) {
    val scope = rememberCoroutineScope()
    val materiales by sharedViewModel.repository.materiales.collectAsState()
    val categorias by sharedViewModel.repository.categorias.collectAsState()
    val obras by sharedViewModel.repository.obras.collectAsState()
    val selectedObraId by sharedViewModel.selectedObraId.collectAsState()

    val currentObra = obras.find { it.id == selectedObraId } ?: obras.firstOrNull()
    val obraMateriales = materiales.filter { it.obraId == currentObra?.id }

    var searchQuery by rememberSaveable(selectedObraId) { mutableStateOf("") }
    var showAddMaterialDialog by remember { mutableStateOf(false) }

    // Dialog state handlers
    var showConteo by remember { mutableStateOf<String?>(null) }
    var showNiveles by remember { mutableStateOf<String?>(null) }
    
    obraMateriales.find { it.id == showConteo }?.let { material ->
        ConteoDialog(material, sharedViewModel) { showConteo = null }
    }
    obraMateriales.find { it.id == showNiveles }?.let { material ->
        NivelesDialog(material, sharedViewModel) { showNiveles = null }
    }
    
    var aviso by remember { mutableStateOf("") }

    var faltantes by rememberSaveable(currentObra?.id){mutableStateOf(false)}
    val coincidencias = obraMateriales.filter {
        it.nombre.contains(searchQuery, ignoreCase = true) || it.codigo.contains(searchQuery, ignoreCase = true)
    }

    val reponer=coincidencias.filter{it.stockActual<=it.stockMinimo}
    val filtered=if(faltantes)reponer else coincidencias
    val admin=userRole==UserRole.ADMINISTRADOR
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item {
            CabeceraAlmacen(userRole, searchQuery,{searchQuery=it},{aviso="";showAddMaterialDialog=true},onRegistrarMovimiento,onVerKardex,coincidencias.size,reponer.size,faltantes){faltantes=it}
        }
        if(aviso.isNotEmpty())item{Text(aviso,color=Tono.Verde.color())}
        if(filtered.isEmpty())item{Nota(if(faltantes && coincidencias.isNotEmpty())"No hay materiales por reponer." else if(searchQuery.isBlank())"Sin materiales para mostrar." else "No hay coincidencias.")}
        items(filtered,key={it.id}){mat->
            val cat=categorias.find{it.id==mat.categoriaId}
            TarjetaMaterial(mat,cat?.nombre.orEmpty(),admin,{showConteo=mat.id},{showNiveles=mat.id})
        }
    }
    if (showAddMaterialDialog && currentObra!=null && userRole==UserRole.ADMINISTRADOR) {
        val datos=remember{mutableStateMapOf<String,String>()}
        var enviando by remember{mutableStateOf(false)}
        var problema by remember{mutableStateOf("")}
        AltaMaterial(datos,categorias.associate{it.id to it.nombre},enviando,problema,
            cerrar={showAddMaterialDialog=false},guardar={
                if(!enviando){
                    enviando=true
                    problema=""
                    fun campo(k:String)=datos.getValue(k).trim()
                    val dto=MaterialCreateDto(categoriaId=datos["categoriaId"]?.toLongOrNull(),
                        codigo=campo("codigo"),nombre=campo("nombre"),unidad=campo("unidad"),ubicacion=campo("ubicacion"),
                        costoUnitario=campo("costoUnitario").cantidadValida()!!,
                        stockMinimo=campo("stockMinimo").cantidadValida()!!,
                        stockObjetivo=campo("stockObjetivo").cantidadValida()!!)
                    scope.launch{
                        if(sharedViewModel.repository.createMaterial(currentObra.id.toLong(),dto)){
                            showAddMaterialDialog=false
                            aviso="Material creado. Registra un ingreso para sumar existencias."
                        }else problema="No se pudo guardar. Revisa el código y la conexión."
                        enviando=false
                    }
                }
            })
    }
}

@Composable internal fun CabeceraAlmacen(rol:UserRole,busqueda:String,buscar:(String)->Unit,nuevo:()->Unit,movimiento:()->Unit,historial:()->Unit,total:Int,bajos:Int,pendientes:Boolean,filtrar:(Boolean)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Almacén",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            if(rol==UserRole.ADMINISTRADOR) Accion("Nuevo material",Icons.Default.Add,Tono.Azul,click=nuevo)
        }
        OutlinedTextField(busqueda,buscar,Modifier.fillMaxWidth(),singleLine=true,
            shape=RoundedCornerShape(16.dp),leadingIcon={Icon(Icons.Default.Search,null)},
            trailingIcon={if(busqueda.isNotEmpty())IconButton(onClick={buscar("")}){Icon(Icons.Default.Close,"Borrar búsqueda")}},
            colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant),
            placeholder={Text("Buscar por nombre o código")})
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(rol!=UserRole.PROPIETARIO) Accion("Movimiento",Icons.Default.SwapVert,Tono.Azul,Modifier.weight(1f),fuerte=true,click=movimiento)
            Accion("Historial",Icons.Default.History,Tono.Azul,Modifier.weight(1f),click=historial)
        }
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf("Todos" to total,"Reponer" to bajos).forEachIndexed{i,(nombre,n)->
                val activo=pendientes==(i==1)
                Surface(selected=activo,onClick={filtrar(i==1)},shape=RoundedCornerShape(50),color=if(activo)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    contentColor=if(activo)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant){
                    Row(Modifier.heightIn(min=48.dp).padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        if(activo)Icon(Icons.Default.Check,null,Modifier.size(17.dp))
                        Text(nombre,style=MaterialTheme.typography.labelLarge)
                        Text(n.toString(),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
