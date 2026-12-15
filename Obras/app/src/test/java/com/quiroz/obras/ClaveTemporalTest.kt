package com.quiroz.obras

import com.quiroz.obras.ui.login.esTemporal
import org.junit.Assert.*
import org.junit.Test

class ClaveTemporalTest {
    @Test fun reconoceClaveEntregada() {
        assertTrue(esTemporal(" OC-ABCD-2345-6789-WXYZ "))
        assertTrue(esTemporal("oc-abcd-2345-6789-wxyz"))
    }
    @Test fun respetaClavePersonal() {
        assertFalse(esTemporal("OC-personal"))
        assertFalse(esTemporal("OC-ABCD-2345-6789"))
        assertFalse(esTemporal("OC-ABCD-2345-6789-WXYZ!"))
    }
}
