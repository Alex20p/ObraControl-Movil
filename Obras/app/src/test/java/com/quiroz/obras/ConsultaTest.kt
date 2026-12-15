package com.quiroz.obras

import com.quiroz.obras.ui.main.idConsulta
import org.junit.Test
import org.junit.Assert.*

class ConsultaTest {
    @Test fun avisosDeConsulta() {
        assertEquals(1L,idConsulta("Nueva consulta 1"))
        assertEquals(17L,idConsulta("Consulta respondida 17"))
    }
    @Test fun noConfundirAvisos() {
        listOf("Consulta respondida","Ingreso 1","Nueva consulta 0","Nueva consulta 4/2",
            "Nueva consulta 999999999999999999999").forEach{assertNull(idConsulta(it))}
    }
}
