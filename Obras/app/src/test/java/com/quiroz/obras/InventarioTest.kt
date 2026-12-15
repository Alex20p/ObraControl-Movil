package com.quiroz.obras

import com.quiroz.obras.data.*
import org.junit.Assert.*
import org.junit.Test

class InventarioTest {
    private val salida = Movimiento("s1", "obra", "cemento", 12.0, TipoMovimiento.SALIDA,
        "muros", "bloque-a", "Mariana", "2026-12-01 09:15")

    @Test fun devolucionesParcialesSoloReducenLaSalidaQueLesDioOrigen() {
        val otra = salida.copy(id = "s2", cantidad = 5.0)
        val devolucion = salida.copy(id = "d1", tipo = TipoMovimiento.DEVOLUCION, salidaId = salida.id, cantidad = 2.0)
        val movimientos = listOf(salida, otra, devolucion, devolucion.copy(id = "d2", cantidad = 3.0))
        assertEquals(7.0, pendienteDevolver(salida, movimientos), 0.0)
        assertEquals(5.0, pendienteDevolver(otra, movimientos), 0.0)
    }

    @Test fun ajusteDeAlmacenYOtraZonaNoCambianLoEntregadoALaPartida() {
        val movimientos = listOf(salida,
            salida.copy(id = "d1", tipo = TipoMovimiento.DEVOLUCION, salidaId = salida.id, cantidad = 2.0),
            salida.copy(id = "c1", tipo = TipoMovimiento.CONTEO, cantidad = -3.0),
            salida.copy(id = "s2", zonaId = "bloque-b", cantidad = 20.0))
        assertEquals(10.0, entregaNeta(movimientos, "cemento", "muros", "bloque-a"), 0.0)
    }

    @Test fun aceptaFraccionesMediblesYRechazaCantidadesInvalidas() {
        assertEquals(0.125, "0,125".cantidadValida()!!, 0.0)
        for (dato in listOf("-1", "", "NaN", "Infinity", "0.00001")) assertNull(dato.cantidadValida())
    }
}
