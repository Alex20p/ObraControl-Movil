package com.quiroz.obras.data.remote

import retrofit2.Response
import retrofit2.http.*

data class LoginRequestDto(
    val usuario: String,
    val password: String
)

data class LoginResponseDto(
    val token: String,
    val tipo: String,
    val usuario: String,
    val expiresIn: Long
)

data class ObraMeDto(
    val id: Long,
    val nombre: String,
    val direccion: String
)

data class EmpresaDto(val id: Long, val nombre: String, val rol: String)

data class ContactoDto(val nombre:String?, val apellido:String?, val telefono:String?)

data class UserMeResponseDto(
    val contacto:ContactoDto? = null,
    val uid: String,
    val correo: String,
    val rol: String, // "ADMINISTRADOR", "ALMACENERO", "PROPIETARIO"
    val obras: List<ObraMeDto> = emptyList(),
    val empresaId: Long = 0,
    val empresas: List<EmpresaDto> = emptyList()
)

data class ObraDto(
    val id: Long,
    val nombre: String,
    val direccion: String
)

data class ObraCreateDto(
    val nombre: String,
    val direccion: String
)

data class PartidaDto(
    val id: Long,
    val obraId: Long,
    val nombre: String,
    val descripcion: String? = null
)

data class PartidaCreateDto(
    val nombre: String,
    val descripcion: String? = null
)

data class ZonaDto(
    val id: Long,
    val obraId: Long,
    val nombre: String,
    val descripcion: String? = null
)

data class ZonaCreateDto(
    val nombre: String,
    val descripcion: String? = null
)

data class CategoriaDto(
    val id: Long,
    val obraId: Long,
    val nombre: String,
    val descripcion: String? = null
)

data class CategoriaCreateDto(
    val nombre: String,
    val descripcion: String? = null
)

data class ProveedorDto(
    val id: Long,
    val obraId: Long,
    val nombre: String,
    val ruc: String? = null,
    val telefono: String? = null,
    val contacto: String? = null
)

data class ProveedorCreateDto(
    val nombre: String,
    val ruc: String? = null,
    val telefono: String? = null,
    val contacto: String? = null
)

data class MaterialDto(
    val id: Long,
    val obraId: Long,
    val codigo: String,
    val nombre: String,
    val unidad: String,
    val ubicacion: String,
    val costoUnitario: Double,
    val stockMinimo: Double,
    val stockObjetivo: Double,
    val stockActual: Double,
    val categoriaId:Long?=null
)

data class MaterialCreateDto(
    val codigo: String,
    val nombre: String,
    val unidad: String,
    val ubicacion: String,
    val costoUnitario: Double,
    val stockMinimo: Double,
    val stockObjetivo: Double,
    val categoriaId:Long?=null
)

data class MovimientoDto(
    val id: Long,
    val materialId: Long,
    val solicitudId: String,
    val tipo: String, // INGRESO, SALIDA, MERMA, DEVOLUCION, CONTEO
    val cantidad: Double,
    val saldoAnterior: Double,
    val saldoPosterior: Double,
    val costoUnitario: Double,
    val partida: String?,
    val zona: String?,
    val observacion: String?,
    val salidaId: Long?,
    val registradoPor: String,
    val fecha: String
)

data class MovimientoCreateDto(
    val solicitudId: String,
    val materialId: Long,
    val tipo: String,
    val cantidad: Double,
    val partida: String? = null,
    val zona: String? = null,
    val observacion: String? = null,
    val salidaId: Long? = null,
    val saldoEsperado: Double? = null
)

interface ApiService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): Response<LoginResponseDto>

    @POST("auth/constructora")
    suspend fun crearConstructora(@Body datos: Map<String,String>): Response<Unit>

    @GET("auth/me")
    suspend fun me(): Response<UserMeResponseDto>

    @GET("obras")
    suspend fun getObras(): Response<List<ObraDto>>

    @GET("obras/{id}")
    suspend fun getObraDetail(@Path("id") id: Long): Response<ObraDto>

    @POST("obras")
    suspend fun createObra(@Body body: ObraCreateDto): Response<ObraDto>

    @PUT("obras/{id}")
    suspend fun updateObra(@Path("id") id: Long, @Body body: ObraCreateDto): Response<ObraDto>

    // Partidas
    @GET("obras/{obraId}/partidas")
    suspend fun getPartidas(@Path("obraId") obraId: Long): Response<List<PartidaDto>>

    @POST("obras/{obraId}/partidas")
    suspend fun createPartida(@Path("obraId") obraId: Long, @Body body: PartidaCreateDto): Response<PartidaDto>

    // Zonas
    @GET("obras/{obraId}/zonas")
    suspend fun getZonas(@Path("obraId") obraId: Long): Response<List<ZonaDto>>

    @POST("obras/{obraId}/zonas")
    suspend fun createZona(@Path("obraId") obraId: Long, @Body body: ZonaCreateDto): Response<ZonaDto>

    // Categorias
    @GET("obras/{obraId}/categorias")
    suspend fun getCategorias(@Path("obraId") obraId: Long): Response<List<CategoriaDto>>

    @POST("obras/{obraId}/categorias")
    suspend fun createCategoria(@Path("obraId") obraId: Long, @Body body: CategoriaCreateDto): Response<CategoriaDto>

    // Proveedores
    @GET("obras/{obraId}/proveedores")
    suspend fun getProveedores(@Path("obraId") obraId: Long): Response<List<ProveedorDto>>

    @POST("obras/{obraId}/proveedores")
    suspend fun createProveedor(@Path("obraId") obraId: Long, @Body body: ProveedorCreateDto): Response<ProveedorDto>

    // Materiales
    @GET("obras/{obraId}/materiales")
    suspend fun getMateriales(@Path("obraId") obraId: Long): Response<List<MaterialDto>>

    @GET("obras/{obraId}/materiales/{id}")
    suspend fun getMaterialDetail(@Path("obraId") obraId: Long, @Path("id") id: Long): Response<MaterialDto>

    @POST("obras/{obraId}/materiales")
    suspend fun createMaterial(@Path("obraId") obraId: Long, @Body body: MaterialCreateDto): Response<MaterialDto>

    @PUT("obras/{obraId}/materiales/{id}")
    suspend fun updateMaterial(@Path("obraId") obraId: Long, @Path("id") id: Long, @Body body: MaterialCreateDto): Response<MaterialDto>

    // Movimientos
    @GET("obras/{obraId}/movimientos")
    suspend fun getMovimientos(
        @Path("obraId") obraId: Long,
        @Query("materialId") materialId: Long? = null
    ): Response<List<MovimientoDto>>

    @POST("obras/{obraId}/movimientos")
    suspend fun createMovimiento(@Path("obraId") obraId: Long, @Body body: MovimientoCreateDto): Response<MovimientoDto>
}
