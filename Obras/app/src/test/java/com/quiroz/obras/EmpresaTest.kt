package com.quiroz.obras

import com.quiroz.obras.data.remote.paraEmpresa
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class EmpresaTest {
    private fun solicitud(ruta: String) = Request.Builder().url("https://example.org/api/$ruta")
        .header("X-Empresa-Id","9").build()

    @Test fun perfilYSeleccion() {
        val perfil = solicitud("auth/me")
        assertNull(paraEmpresa(perfil,null).header("X-Empresa-Id"))
        assertEquals("2",paraEmpresa(perfil,2).header("X-Empresa-Id"))
        for (ruta in listOf("usuarios","obras","notificaciones","obras/3/invitaciones")) {
            val req = solicitud(ruta)
            assertEquals(listOf("1"),paraEmpresa(req,1).headers("X-Empresa-Id"))
            assertEquals(listOf("2"),paraEmpresa(req,2).headers("X-Empresa-Id"))
        }
    }

    @Test(expected = IOException::class)
    fun bloqueaAccesoSinConstructora() {
        paraEmpresa(solicitud("usuarios"),null)
    }

    @Test fun transporteCompartidoYCancelacionSeparada() {
        val a = com.quiroz.obras.data.remote.ApiClient.Conexion("a",1L).http
        val b = com.quiroz.obras.data.remote.ApiClient.Conexion("b",2L).http
        assertSame(a.connectionPool,b.connectionPool)
        assertNotSame(a.dispatcher,b.dispatcher)
        assertNotSame(a.interceptors.first(),b.interceptors.first())
    }

    @Test fun altaSinEmpresaPrevia() {
        val alta=solicitud("auth/constructora").newBuilder().post(okhttp3.FormBody.Builder().build()).build()
        assertNull(paraEmpresa(alta,null).header("X-Empresa-Id"))
    }
}
