package com.quiroz.obras

import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.*
import com.google.firebase.auth.*
import com.quiroz.obras.ui.main.cambiarClave
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.*
import org.junit.Test

class ClaveEmuladaTest {
    @Test fun tresPerfiles() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("authLocal")=="si")
        val app=FirebaseApp.initializeApp(InstrumentationRegistry.getInstrumentation().targetContext,
            FirebaseOptions.Builder().setProjectId("demo-obracontrol").setApiKey("demo-key")
                .setApplicationId("1:123:android:abc").build(),"local")
        val auth=FirebaseAuth.getInstance(app)
        auth.useEmulator("127.0.0.1",9099)
        try {
            runBlocking {
                for (nombre in listOf("uno","dos","tres")){
                    val email="$nombre@example.org"
                    val primera=java.util.UUID.randomUUID().toString()
                    val segunda=java.util.UUID.randomUUID().toString()
                    val uid=auth.createUserWithEmailAndPassword(email,primera).await().user!!.uid
                    assertTrue(runCatching{cambiarClave(auth,uid,email,"incorrecta",segunda)}.isFailure)
                    cambiarClave(auth,uid,email,primera,segunda)
                    auth.signOut()
                    assertTrue(runCatching{auth.signInWithEmailAndPassword(email,primera).await()}.isFailure)
                    assertEquals(uid,auth.signInWithEmailAndPassword(email,segunda).await().user!!.uid)
                    auth.signOut()
                }
            }
        } finally {app.delete()}
    }
}
