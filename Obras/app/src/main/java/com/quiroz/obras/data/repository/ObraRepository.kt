package com.quiroz.obras.data.repository

import com.quiroz.obras.data.*
import com.quiroz.obras.data.remote.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ObraRepository(
    private val api: ApiService
) {
    private val _obras = MutableStateFlow<List<Obra>>(emptyList())
    val obras: StateFlow<List<Obra>> = _obras.asStateFlow()

    private val _partidas = MutableStateFlow<List<Partida>>(emptyList())
    val partidas: StateFlow<List<Partida>> = _partidas.asStateFlow()

    private val _zonas = MutableStateFlow<List<Zona>>(emptyList())
    val zonas: StateFlow<List<Zona>> = _zonas.asStateFlow()

    private val _categorias = MutableStateFlow<List<CategoriaMaterial>>(emptyList())
    val categorias: StateFlow<List<CategoriaMaterial>> = _categorias.asStateFlow()

    private val _proveedores = MutableStateFlow<List<Proveedor>>(emptyList())
    val proveedores: StateFlow<List<Proveedor>> = _proveedores.asStateFlow()

    private val _materiales = MutableStateFlow<List<Material>>(emptyList())
    val materiales: StateFlow<List<Material>> = _materiales.asStateFlow()

    private val _movimientos = MutableStateFlow<List<Movimiento>>(emptyList())
    val movimientos: StateFlow<List<Movimiento>> = _movimientos.asStateFlow()

    private val _alertas = MutableStateFlow<List<Alerta>>(emptyList())
    val alertas: StateFlow<List<Alerta>> = _alertas.asStateFlow()

    fun iniciarObras(lista:List<Obra>){
        limpiarObra()
        _obras.value=lista
    }

    fun limpiarObra(){
        _partidas.value=emptyList()
        _zonas.value=emptyList()
        _categorias.value=emptyList()
        _proveedores.value=emptyList()
        _materiales.value=emptyList()
        _movimientos.value=emptyList()
        _alertas.value=emptyList()
    }

    suspend fun fetchObras(): Boolean {
        return try {
            val response = api.getObras()
            if (response.isSuccessful && response.body() != null) {
                _obras.value = response.body()!!.map { it.toDomain() }
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun createObra(nombre: String, direccion: String): Boolean {
        return try {
            val res = api.createObra(ObraCreateDto(nombre, direccion))
            if (res.isSuccessful) {
                fetchObras()
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun fetchCategorias(obraId:Long):Boolean = try {
        val response=api.getCategorias(obraId)
        if(response.isSuccessful)_categorias.value=response.body()?.map{it.toDomain()}.orEmpty()
        response.isSuccessful
    } catch(e:kotlinx.coroutines.CancellationException){ throw e }
      catch(_:Exception){ false }

    suspend fun fetchCatalogos(obraId: Long) = kotlinx.coroutines.coroutineScope {
        launch {
            try {
                val response = api.getPartidas(obraId)
                if (response.isSuccessful) _partidas.value = response.body()?.map { it.toDomain() } ?: emptyList()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
              catch (_: Exception) { /* El resto de los catálogos puede seguir disponible. */ }
        }
        launch {
            try {
                val response = api.getZonas(obraId)
                if (response.isSuccessful) _zonas.value = response.body()?.map { it.toDomain() } ?: emptyList()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
              catch (_: Exception) { /* El resto de los catálogos puede seguir disponible. */ }
        }
        launch { fetchCategorias(obraId) }
        launch {
            try {
                val response = api.getProveedores(obraId)
                if (response.isSuccessful) _proveedores.value = response.body()?.map { it.toDomain() } ?: emptyList()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
              catch (_: Exception) { /* El resto de los catálogos puede seguir disponible. */ }
        }
        Unit
    }

    suspend fun createPartida(obraId: Long, nombre: String, desc: String): Boolean {
        return try {
            val res = api.createPartida(obraId, PartidaCreateDto(nombre))
            if (res.isSuccessful) {
                fetchCatalogos(obraId)
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun createZona(obraId: Long, nombre: String, desc: String): Boolean {
        return try {
            val res = api.createZona(obraId, ZonaCreateDto(nombre))
            if (res.isSuccessful) {
                fetchCatalogos(obraId)
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun fetchMateriales(obraId: Long): Boolean {
        return try {
            val response = api.getMateriales(obraId)
            if (response.isSuccessful && response.body() != null) {
                _materiales.value = response.body()!!.map { it.toDomain() }
                updateAlertas()
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun createMaterial(obraId: Long, dto: MaterialCreateDto): Boolean {
        return try {
            val res = api.createMaterial(obraId, dto)
            if (res.isSuccessful) {
                fetchMateriales(obraId)
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun updateMaterial(obraId: Long, id: Long, dto: MaterialCreateDto): Boolean {
        return try {
            val res = api.updateMaterial(obraId, id, dto)
            if (res.isSuccessful) {
                fetchMateriales(obraId)
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun fetchMovimientos(obraId: Long): Boolean {
        return try {
            val response = api.getMovimientos(obraId)
            if (response.isSuccessful && response.body() != null) {
                _movimientos.value = response.body()!!.map { it.toDomain() }
                true
            } else false
        } catch (e: Exception) { false }
    }

    suspend fun createMovimiento(obraId: Long, dto: MovimientoCreateDto): Boolean {
        return try {
            val res = api.createMovimiento(obraId, dto)
            if (res.isSuccessful) {
                fetchMovimientos(obraId)
                fetchMateriales(obraId)
                true
            } else false
        } catch (e: Exception) { false }
    }

    private fun updateAlertas() {
        _alertas.value = _materiales.value.filter { it.stockActual <= it.stockMinimo }.map {
            Alerta(it.id, it.obraId, it.nombre + " · " + it.stockActual.medida() + " " + it.unidadMedida + " disponibles", "STOCK_BAJO", "")
        }
    }

    private fun ObraDto.toDomain() = Obra(id.toString(), nombre, direccion, EstadoObra.ACTIVA)
    private fun PartidaDto.toDomain() = Partida(id.toString(), obraId.toString(), nombre, descripcion ?: "")
    private fun ZonaDto.toDomain() = Zona(id.toString(), obraId.toString(), nombre, descripcion ?: "")
    private fun CategoriaDto.toDomain() = CategoriaMaterial(id.toString(), nombre, descripcion ?: "")
    private fun ProveedorDto.toDomain() = Proveedor(id.toString(), nombre, ruc ?: "", telefono ?: "", contacto ?: "")
    private fun MaterialDto.toDomain() = Material(
        id.toString(), obraId.toString(), categoriaId?.toString().orEmpty(), codigo, nombre, unidad, costoUnitario, stockActual, stockMinimo, stockObjetivo, ubicacion
    )
    private fun MovimientoDto.toDomain() = Movimiento(
        id.toString(), 
        // A hack to figure out obraId from materials if backend doesn't send it, but we can assume it matches current
        // For simplicity, finding it from local material list
        _materiales.value.find { it.id == materialId.toString() }?.obraId ?: "",
        materialId.toString(), cantidad, 
        runCatching { TipoMovimiento.valueOf(tipo) }.getOrElse { TipoMovimiento.INGRESO },
        partida, zona, registradoPor, fecha, observacion ?: "", null, salidaId?.toString(),
        saldoAnterior, saldoPosterior, solicitudId
    )
}
