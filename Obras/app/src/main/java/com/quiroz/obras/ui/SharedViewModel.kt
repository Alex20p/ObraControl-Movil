package com.quiroz.obras.ui

import androidx.lifecycle.ViewModel
import com.quiroz.obras.data.UserProfile
import com.quiroz.obras.data.UserRole
import kotlinx.coroutines.isActive
import kotlinx.coroutines.async
import androidx.lifecycle.viewModelScope
import com.quiroz.obras.data.repository.ObraRepository
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.quiroz.obras.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SharedViewModel(
    val repository: ObraRepository
) : ViewModel() {

    companion object {
        val Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return SharedViewModel(ObraRepository(com.quiroz.obras.data.remote.ApiClient.service)) as T
            }
        }
    }

    private val _selectedObraId = MutableStateFlow<String?>(null)
    val selectedObraId: StateFlow<String?> = _selectedObraId.asStateFlow()

    val cargandoAlmacen=MutableStateFlow(false)
    val errorAlmacen=MutableStateFlow(false)
    private var pending:kotlinx.coroutines.Job?=null

    private var actualizacion:kotlinx.coroutines.Job?=null
    private var rol:UserRole?=null

    fun iniciar(perfil:UserProfile){
        salirDeObra()
        rol=perfil.role
        repository.iniciarObras(perfil.obrasAutorizadas)

    }

    fun salirDeObra(){
        actualizacion?.cancel()
        pending?.cancel()
        cargandoAlmacen.value=false
        errorAlmacen.value=false
        _selectedObraId.value=null
        repository.limpiarObra()
    }

    fun fetchObras() {
        actualizacion?.cancel()
        actualizacion=viewModelScope.launch {
            if (repository.fetchObras() && isActive) {
                val lista=repository.obras.value
                val id=lista.find{it.id==_selectedObraId.value}?.id

                if(id!=null)selectObra(id) else salirDeObra()
            }
        }
    }

    fun selectObra(id: String) {
        if(id.toLongOrNull()==null)return
        if(rol==null || repository.obras.value.none{it.id==id})return
        pending?.cancel()
        if(id!=_selectedObraId.value)repository.limpiarObra()
        _selectedObraId.value=id
    }

    fun cargarAlmacen(id:String,historial:Boolean) {
        if(rol==null || rol==UserRole.PROPIETARIO || id!=_selectedObraId.value)return
        val obraIdLong=id.toLongOrNull() ?: return
        pending?.cancel()
        cargandoAlmacen.value=true
        errorAlmacen.value=false
        pending=viewModelScope.launch {
            try {
                val materiales=kotlinx.coroutines.coroutineScope {
                    val lista=async { repository.fetchMateriales(obraIdLong) }
                    val extra=if(historial)repository.fetchMovimientos(obraIdLong)
                        else repository.fetchCategorias(obraIdLong)
                    lista.await() && extra
                }
                if(isActive)errorAlmacen.value=!materiales
            }finally{if(isActive)cargandoAlmacen.value=false}
        }
    }
}
