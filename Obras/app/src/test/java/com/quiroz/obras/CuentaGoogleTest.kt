package com.quiroz.obras

import com.quiroz.obras.ui.login.errorCuentaGoogle
import org.junit.Assert.*
import org.junit.Test

class CuentaGoogleTest {
    @Test fun mismoCorreo() = assertNull(errorCuentaGoogle(" Ana@ejemplo.com ", "ana@ejemplo.com"))
    @Test fun otroCorreo() = assertNotNull(errorCuentaGoogle("ana@ejemplo.com", "otra@ejemplo.com"))
    @Test fun correoVacioPermiteElegir() = assertNull(errorCuentaGoogle("", "ana@ejemplo.com"))
    @Test fun sinCorreoConfirmado() {
        assertNotNull(errorCuentaGoogle("ana@ejemplo.com", null))
        assertNotNull(errorCuentaGoogle("", "  "))
    }
}
