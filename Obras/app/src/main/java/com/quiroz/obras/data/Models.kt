package com.quiroz.obras.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

object PerfilLocal {
    var nombre: String = "Mariana Salazar Ríos"
    var correo: String = "m.salazar@obracontrol.com"
}

enum class UserRole {
    ADMINISTRADOR,
    ALMACENERO,
    PROPIETARIO
}

data class Empresa(val id: Long, val nombre: String, val rol: UserRole)

data class UserProfile(
    val uid: String,
    val email: String,
    val name: String,
    val role: UserRole,
    val company: String = "ObraControl",
    val photoUrl: String? = null,
    val assignedObraIds: List<String> = emptyList(),
    val obrasAutorizadas: List<Obra> = emptyList(),
    val empresaId: Long = 0,
    val empresas: List<Empresa> = emptyList(),
    val nombres:String = "", val apellido:String = "", val telefono:String = ""
)

enum class EstadoObra {
    ACTIVA,
    PAUSADA,
    FINALIZADA
}

enum class TipoMovimiento {
    INGRESO,
    SALIDA,
    MERMA,
    DEVOLUCION,
    CONTEO
}

data class Obra(
    val id: String,
    val nombre: String,
    val direccion: String,
    val estado: EstadoObra = EstadoObra.ACTIVA,
    val avanceFisico: Double = 0.0,
    val presupuestoTotal: Double = 0.0,
    val gastoAcumulado: Double = 0.0,
    val propietarioNombre: String = "Cliente Propietario",
    val almaceneroNombre: String = "Encargado de Almacén",
    val fechaInicio: String = "2025-01-15",
    val fechaEntregaEstimada: String = "2025-12-20"
)

data class Partida(
    val id: String,
    val obraId: String,
    val nombre: String,
    val descripcion: String = "",
    val presupuestoAsignado: Double = 0.0,
    val avancePorcentaje: Double = 0.0
)

data class Zona(
    val id: String,
    val obraId: String,
    val nombre: String,
    val descripcion: String = ""
)

data class CategoriaMaterial(
    val id: String,
    val nombre: String,
    val descripcion: String = ""
)

data class Proveedor(
    val id: String,
    val nombre: String,
    val ruc: String = "",
    val telefono: String = "",
    val contacto: String = ""
)

data class Material(
    val id: String,
    val obraId: String,
    val categoriaId: String = "c1",
    val codigo: String,
    val nombre: String,
    val unidadMedida: String, // "bolsas", "m3", "kg", "unidades"
    val costoUnitario: Double,
    val stockActual: Double = 0.0,
    val stockMinimo: Double = 0.0,
    val objetivo: Double = 0.0,
    val ubicacion: String = "Almacén Principal",
    val proveedorNombre: String = "Proveedor Central"
)

data class Movimiento(
    val id: String,
    val obraId: String,
    val materialId: String,
    val cantidad: Double,
    val tipo: TipoMovimiento,
    val partidaId: String? = null,
    val zonaId: String? = null,
    val responsable: String,
    val fechaHora: String,
    val observacion: String = "",
    val fotoEvidenciaUri: String? = null,
    val salidaId: String? = null,
    val saldoAnterior: Double = 0.0,
    val saldoPosterior: Double = 0.0,
    val solicitudUuid: String = UUID.randomUUID().toString()
)

data class Prevision(
    val materialId: String,
    val partidaId: String,
    val zonaId: String,
    val cantidad: Double
)

enum class EstadoSolicitud {
    PENDIENTE,
    PARCIAL,
    ATENDIDA,
    RECHAZADA,
    CANCELADA
}

data class SolicitudMaterial(
    val id: String,
    val obraId: String,
    val materialId: String,
    val materialNombre: String,
    val cantidadSolicitada: Double,
    val cantidadEntregada: Double = 0.0,
    val partidaNombre: String,
    val zonaNombre: String,
    val solicitanteNombre: String,
    val estado: EstadoSolicitud = EstadoSolicitud.PENDIENTE,
    val fechaSolicitud: String,
    val observacion: String = ""
)

data class AvanceEvidencia(
    val id: String,
    val obraId: String,
    val partidaNombre: String,
    val zonaNombre: String,
    val avancePorcentaje: Double,
    val descripcion: String,
    val fotoUris: List<String> = emptyList(),
    val fechaRegistro: String,
    val registradoPor: String
)

data class ConsultaPropietario(
    val id: String,
    val obraId: String,
    val propietarioNombre: String,
    val asunto: String,
    val mensaje: String,
    val respuestaIngeniero: String? = null,
    val fecha: String,
    val atendida: Boolean = false
)

data class NotificacionItem(
    val id: String,
    val titulo: String,
    val mensaje: String,
    val fecha: String,
    val leida: Boolean = false,
    val tipo: String = "INFO", // "INFO", "STOCK", "SOLICITUD", "AVANCE"
    val targetRoute: String? = null
)

data class Alerta(
    val id: String,
    val obraId: String,
    val mensaje: String,
    val tipo: String, // "STOCK_BAJO", "GENERAL"
    val fecha: String
)

val TipoMovimiento.etiqueta: String get() = when (this) {
    TipoMovimiento.DEVOLUCION -> "Devolución"
    TipoMovimiento.CONTEO -> "Conteo físico"
    else -> name.lowercase().replaceFirstChar { it.uppercaseChar() }
}

fun Double.medida(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
fun String.cantidadValida(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf {
    it.isFinite() && it >= 0 && it <= 999_999_999 && BigDecimal.valueOf(it).stripTrailingZeros().scale() <= 3
}
fun redondear(valor: Double): Double = BigDecimal.valueOf(valor)
    .setScale(3, RoundingMode.HALF_UP).toDouble()

fun pendienteDevolver(salida: Movimiento, movimientos: List<Movimiento>): Double = redondear(
    salida.cantidad - movimientos.filter { it.salidaId == salida.id }.sumOf { it.cantidad }
)

fun entregaNeta(movimientos: List<Movimiento>, material: String, partida: String, zona: String): Double =
    redondear(movimientos.filter { it.materialId == material && it.partidaId == partida && it.zonaId == zona }
        .sumOf { when (it.tipo) {
            TipoMovimiento.SALIDA -> it.cantidad
            TipoMovimiento.DEVOLUCION -> -it.cantidad
            else -> 0.0
        } })
