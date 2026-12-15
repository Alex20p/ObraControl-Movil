package com.quiroz.obras

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.test.platform.app.InstrumentationRegistry
import com.quiroz.obras.data.*
import com.quiroz.obras.ui.materiales.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.quiroz.obras.ui.main.*
import com.quiroz.obras.ui.theme.*
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class InterfazTest {
    @get:Rule val ui=createComposeRule()
    @Test fun obra(){
        val obra=JSONObject("""{"id":456,"nombre":"Brisas","estado":"EN_EJECUCION","ingenieroUid":"datoPrivado","codigo":"CHI-PIM","fechaInicio":"2026-11-29"}""")
        ui.setContent { ObrasTheme(true){Registro(obra,"/obras",emptyMap()){}} }
        ui.onNodeWithText("Brisas").assertIsDisplayed()
        ui.onNodeWithText("En ejecución").assertIsDisplayed()
        ui.onNodeWithText("CHI-PIM").assertDoesNotExist()
        ui.onNodeWithText("Ver más").performClick()
        ui.onNodeWithText("CHI-PIM").assertIsDisplayed()
        ui.onNodeWithText("datoPrivado",substring=true).assertDoesNotExist()
        ui.onNodeWithText("456",substring=true).assertDoesNotExist()
    }
    @Test fun foto(){
        ui.setContent { ObrasTheme(false){Column{
            var flag by remember{mutableStateOf("false")}
            Campo("visible",flag,emptyMap(),false){flag=it}
            Campo("avanceId?","23",mapOf("23" to "Cimientos"),false){}
        }} }
        ui.onNodeWithText("Cimientos").assertIsDisplayed()
        ui.onNodeWithText("Solo para uso interno").assertIsDisplayed()
        ui.onNode(isToggleable()).performClick()
        ui.onNodeWithText("El propietario verá la foto").assertIsDisplayed()
        ui.onNodeWithText("true",substring=true).assertDoesNotExist()
    }
    @Test fun reporte(){
        val datos=JSONObject("""{"inventario":{"materiales":1,"bajos":0},"ultimosMovimientos":[{"solicitudId":"datoPrivado","tipo":"SALIDA","cantidad":48}]}""")
        ui.setContent { ObrasTheme(true){Column{Resumen(datos,"dashboard",emptyMap())}} }
        ui.onNodeWithText("Almacén").assertIsDisplayed()
        ui.onNodeWithText("Dinero de la obra").assertDoesNotExist()
        ui.onNodeWithText("Últimos movimientos").performClick()
        ui.onNodeWithText("Salida · 48").assertIsDisplayed()
        ui.onNodeWithText("datoPrivado",substring=true).assertDoesNotExist()
    }
    @Test fun inicio(){
        val menu=listOf("Obras","Cronograma","Gastos","Usuarios").map{JSONObject().put("name",it)}
        ui.setContent{ObrasTheme(true){Inicio(menu,"","Administrador",true,{},{},{},{})}}
        ui.onNodeWithText("Cronograma").assertDoesNotExist()
        ui.onNodeWithText("Obra y avances").performClick()
        ui.onNodeWithText("Cronograma").assertIsDisplayed()
        ui.onNodeWithText("Gastos").assertDoesNotExist()
    }
    @Test fun seccionesYRegreso() {
        val opciones = menu()
        var seleccion = ""
        val noche = mutableStateOf(false)
        ui.setContent {
            ObrasTheme(noche.value) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(16.dp)) {
                        item {
                            Inicio(opciones, "", "Administrador", true,
                                { seleccion = it.raw("name") }, { seleccion = "Inventario" },
                                { seleccion = "Historial" }, {})
                        }
                    }
                }
            }
        }
        ui.onNodeWithText("Obra y avances").performScrollTo().performClick()
        ui.onNodeWithText("Cronograma").assertHasClickAction().performScrollTo().performClick()
        ui.runOnIdle { assertEquals("Cronograma", seleccion) }
        ui.onAllNodesWithText("Consultas").onLast().performScrollTo()
        captura("seccionesDia")
        ui.runOnIdle { noche.value = true }
        ui.onNodeWithText("Almacén").performScrollTo().performClick()
        ui.onNodeWithText("Cronograma").assertDoesNotExist()
        ui.onNodeWithText("Historial de movimientos").performScrollTo().performClick()
        ui.runOnIdle { assertEquals("Historial", seleccion) }
        captura("seccionesNoche")
        ui.onNodeWithText("Almacén").performScrollTo().performClick()
        ui.onNodeWithText("Historial de movimientos").assertDoesNotExist()
    }

    @Test fun filtrosReporte() {
        val datos = mutableStateMapOf("informe" to "INVENTARIO", "formato" to "pdf")
        var descargas = 0
        ui.setContent {
            ObrasTheme(false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(16.dp)) {
                        item {
                            FormularioReporte(datos, mapOf("INVENTARIO" to "Inventario"),
                                mapOf("pdf" to "PDF", "xlsx" to "Excel"), emptyMap(), false) { descargas++ }
                        }
                    }
                }
            }
        }
        ui.onNodeWithText("PDF").assertIsSelected()
        ui.onNodeWithText("Excel").performClick().assertIsSelected()
        captura("formatosReporte")
        ui.onNodeWithText("Filtros opcionales").performClick()
        ui.runOnIdle { datos["desde"] = "2026-10-15"; datos["hasta"] = "2026-10-01" }
        ui.onNodeWithText("Descargar reporte").performScrollTo().assertIsNotEnabled()
        ui.onNodeWithText("Limpiar filtros").performScrollTo().performClick()
        ui.onNodeWithText("Descargar reporte").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(1, descargas); assertEquals("xlsx", datos["formato"]) }
    }

    @Test fun historialSinRutas(){
        val dato=JSONObject("""{"accion":"PUT","entidad":"/api/obras/{id}/materiales/{materialId}"}""")
        ui.setContent{ObrasTheme(false){Registro(dato,"/auditoria",emptyMap()){}}}
        ui.onNodeWithText("Actualización · Materiales").assertIsDisplayed()
        ui.onNodeWithText("/api/",substring=true).assertDoesNotExist()
    }
    @Test fun fechaYMoneda(){
        assertTrue(fechaCorta("2026-12-13T03:51:00.065018Z").endsWith("22:51"))
        assertEquals("S/ 3,528.00",cifra("3528.0",true))
    }

    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun captura(nombre:String){
        val bitmap=ui.onRoot().captureToImage().asAndroidBitmap()
        context.openFileOutput(nombre+".png",0).use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    }
    private fun org.json.JSONArray.objects()=List(length()){getJSONObject(it)}
    private fun menu()=JSONObject(context.assets.open("gestion.json").bufferedReader().use{it.readText()}).getJSONArray("menu").objects()
    @Test fun permisos(){
        val admin=UserProfile("a","ana@example.org","Ana",UserRole.ADMINISTRADOR)
        val otra=JSONObject("""{"uid":"b","correo":"b@example.org","activo":true,"rol":"ALMACENERO"}""")
        val acciones=menu().flatMap{it.getJSONArray("actions").objects()}
        val protegidas=acciones.filter{it.raw("path").startsWith("/usuarios/")||it.raw("path").startsWith("asignaciones/")}
        assertTrue(protegidas.size>=3)
        for(a in protegidas){
            assertFalse(permiteAccion(admin,"1",a,JSONObject().put("uid","a")))
            for(r in UserRole.values())assertEquals(r==UserRole.ADMINISTRADOR,permiteAccion(admin.copy(role=r),"1",a,otra))
        }
        val inv=acciones.first{it.raw("path")=="invitaciones"}
        assertFalse(permiteAccion(admin,null,inv,null))
        for(r in UserRole.values())assertEquals(r==UserRole.ADMINISTRADOR,permiteAccion(admin.copy(role=r),"1",inv,null))
        fun bloqueo(c:String,r:String)=comprobarAcceso(c,r,admin,listOf(otra))
        assertNotNull(bloqueo("ANA@example.org","PROPIETARIO"))
        assertNull(bloqueo("nuevo@example.org","PROPIETARIO"))
        assertNull(bloqueo("b@example.org","ALMACENERO"))
        assertNotNull(bloqueo("b@example.org","PROPIETARIO"))
        otra.put("activo",false)
        assertNotNull(bloqueo("b@example.org","ALMACENERO"))
    }
    @Test fun perfil(){
        val lista=menu().filter{it.raw("roles").contains("I")}
        var abierto=false
        var acceso=""
        val noche=mutableStateOf(false)
        ui.setContent{ObrasTheme(noche.value){Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column {
                com.quiroz.obras.ui.components.AppTopBar("Cix",Obra("1","Residencial Los Portales del Norte","Perú"),
                    3, {}, {abierto=true}, {})
                Column(Modifier.padding(16.dp)){Inicio(lista,"ana@example.org","Administrador",true,{acceso=it.raw("path")},{},{},{},nombre="Ana",obra="Brisas",resumen=JSONObject("""{"avance":{"avanceFisico":62}}"""))}
        }}}}
        ui.onNodeWithText("Dar acceso").assertIsDisplayed()
        ui.onNodeWithText("Consultas").assertIsDisplayed().performClick()
        ui.runOnIdle{assertEquals("consultas",acceso)}
        ui.onNodeWithText("62 %").assertIsDisplayed()
        val icono = ui.onNodeWithContentDescription("Mi perfil").fetchSemanticsNode().boundsInRoot
        val campana = ui.onNodeWithContentDescription("Notificaciones").fetchSemanticsNode().boundsInRoot
        assertTrue(icono.left >= campana.right)
        ui.onNodeWithText("Mi perfil").assertDoesNotExist()
        captura("inicio")
        ui.runOnIdle{noche.value=true}
        captura("inicioNoche")
        ui.onNodeWithContentDescription("Mi perfil").performClick()
        ui.runOnIdle { assertTrue(abierto) }
    }
    @Test fun apariencia(){
        val archivo=context.getSharedPreferences("apariencia_prueba",0)
        archivo.edit().clear().commit()
        val ajustes=Apariencia(archivo)
        ui.setContent{
            TemaPersonal(ajustes){
                var abierto by remember{mutableStateOf(true)}
                if(abierto)PerfilPersonal("Ana Torres","ana@example.org","Administrador","Brisas de Pimentel",
                    {abierto=false},{})
            }
        }
        fun imagen(n:String){
            ui.onNodeWithTag("perfil").captureToImage().asAndroidBitmap().let{img->
                context.openFileOutput(n+".png",0).use{img.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            }
        }
        ui.onNodeWithText("Claro").assertIsSelected()
        imagen("claro")
        ui.onNodeWithText("Editar teléfono").performClick()
        ui.onNodeWithText("Ana Torres").assertExists()
        imagen("editar")
        ui.onNodeWithText("Teléfono (opcional)").performTextInput("123")
        ui.onNodeWithText("Guardar cambios").assertIsNotEnabled()
        ui.onNodeWithText("Cancelar").performScrollTo().performClick()
        ui.onNodeWithText("Sistema").performClick().assertIsSelected()
        ui.onNodeWithText("Oscuro").performClick().assertIsSelected()
        imagen("oscuro")
        ui.onNodeWithText("Mayor contraste").performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText("Texto grande").performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText("Listo").performScrollTo().performClick()
        ui.onNodeWithTag("perfil").assertDoesNotExist()
        assertEquals(Preferencias(Modo.OSCURO,true,true),Apariencia(archivo).actual)
    }
    @Test fun almacen(){
        val rol=mutableStateOf(UserRole.ADMINISTRADOR)
        val mat=Material("1","1",codigo="CEM-MS",nombre="Cemento MS 42.5 kg",unidadMedida="bolsas",costoUnitario=31.5,stockActual=85.0,stockMinimo=90.0,objetivo=180.0)
        val noche=mutableStateOf(false)
        ui.setContent{ObrasTheme(noche.value){
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    var filtrar by remember{mutableStateOf(false)}
                    CabeceraAlmacen(rol.value,"",{},{},{},{},1,1,filtrar){filtrar=it}
                    TarjetaMaterial(mat,"Aglomerantes",rol.value==UserRole.ADMINISTRADOR,{},{})
                }
            }
        }}
        ui.onNodeWithText("Faltan 5 bolsas para llegar al mínimo").assertIsDisplayed()
        ui.onNodeWithText("Reponer").performClick()
        ui.onNodeWithText("Reponer").assertIsSelected()
        ui.onNodeWithText("Todos").performClick()
        captura("lista")
        ui.onNodeWithText("Ver detalles").performClick()
        ui.onNodeWithText("Ajustar niveles").assertIsDisplayed()
        captura("almacen")
        ui.runOnIdle{noche.value=true}
        captura("almacenNoche")
        ui.runOnIdle{rol.value=UserRole.ALMACENERO}
        ui.onNodeWithText("Nuevo material").assertDoesNotExist()
        ui.onNodeWithText("Ajustar niveles").assertDoesNotExist()
        ui.onNodeWithText("Movimiento").assertIsDisplayed()
        ui.runOnIdle{rol.value=UserRole.PROPIETARIO}
        ui.onNodeWithText("Movimiento").assertDoesNotExist()
    }
    @Test fun misObras(){
        val obras=listOf(Obra("8","Brisas de Pimentel","Carretera a Pimentel km 8"),
            Obra("9","Alameda de Santa Victoria","Av. Santa Victoria, Chiclayo"))
        val titular=UserProfile("p","ana@example.org","Ana Torres",UserRole.PROPIETARIO,obrasAutorizadas=obras)
        val cuenta=mutableStateOf(titular)
        val vm=com.quiroz.obras.ui.SharedViewModel(com.quiroz.obras.data.repository.ObraRepository(
            com.quiroz.obras.data.remote.ApiClient.service))
        ui.runOnIdle{vm.iniciar(titular);assertNull(vm.selectedObraId.value)}
        ui.setContent{ObrasTheme(false){Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            MisObras(cuenta.value,cuenta.value.obrasAutorizadas,elegir=vm::selectObra,actualizar={},salir={})
        }}}
        ui.onNodeWithText("Elige una obra").assertIsDisplayed()
        ui.onNodeWithText("Crear obra").assertDoesNotExist()
        ui.onNodeWithText("Hola,",substring=true).assertDoesNotExist()
        ui.onNodeWithText("Entrar").assertDoesNotExist()
        captura("misObras")
        ui.onNodeWithText("Alameda de Santa Victoria").performClick()
        ui.runOnIdle{
            assertEquals("9",vm.selectedObraId.value)
            vm.salirDeObra()
            vm.selectObra("99")
            assertNull(vm.selectedObraId.value)
        }
        ui.onNodeWithText("Brisas de Pimentel").performClick()
        ui.runOnIdle{
            assertEquals("8",vm.selectedObraId.value)
            cuenta.value=titular.copy(role=UserRole.ALMACENERO,obrasAutorizadas=obras.take(1))
            vm.iniciar(cuenta.value)
            assertNull(vm.selectedObraId.value)
        }
        ui.onNodeWithText("Elige una obra").assertIsDisplayed()
        ui.onNodeWithText("Alameda de Santa Victoria").assertDoesNotExist()
        ui.runOnIdle{cuenta.value=titular.copy(obrasAutorizadas=emptyList())}
        ui.onNodeWithText("Aún no tienes obras asignadas").assertIsDisplayed()
        ui.onNodeWithText("Actualizar").assertIsDisplayed()
        captura("sinObras")
        ui.runOnIdle{cuenta.value=titular.copy(role=UserRole.ADMINISTRADOR,obrasAutorizadas=emptyList())}
        ui.onNodeWithText("Pide al administrador",substring=true).assertDoesNotExist()
        ui.onNodeWithText("No hay obras para mostrar").assertIsDisplayed()
    }
    @Test fun rolesInvitacion(){
        ui.setContent{ObrasTheme(false){
            var rol by remember{mutableStateOf("")}
            ElegirRol(rol){rol=it}
        }}
        ui.onNodeWithText("Administrador").assertDoesNotExist()
        ui.onNodeWithText("Dueño de obra").performClick().assertIsSelected()
        ui.onNodeWithText("Almacenero").performClick().assertIsSelected()
        ui.onNodeWithText("Dueño de obra").assertIsNotSelected()
        val crear=menu().first{it.raw("path")=="/obras"}.getJSONArray("actions").objects().first{it.raw("verb")=="POST"}
        for(r in UserRole.values())assertEquals(r==UserRole.ADMINISTRADOR,permiteAccion(UserProfile("u","a@example.org","A",r),null,crear,null))
    }
    @Test fun nuevoMaterial(){
        val v=mutableStateMapOf<String,String>()
        var creado=false
        ui.setContent{ObrasTheme(false){AltaMaterial(v,emptyMap(),false,"",cerrar={},guardar={creado=true})}}
        ui.onNodeWithText("Siguiente").performClick()
        ui.onNodeWithText("Escribe un nombre",substring=true).assertExists()
        ui.runOnIdle{v.putAll(mapOf("nombre" to "Cemento","codigo" to "CEM","unidad" to "bolsas","ubicacion" to "A","costoUnitario" to "31.50","stockMinimo" to "90","stockObjetivo" to "80"))}
        repeat(2){ui.onNodeWithText("Siguiente").performClick()}
        ui.onNodeWithText("Guardar").performClick()
        ui.runOnIdle{assertFalse(creado);v["stockObjetivo"]="180"}
        ui.onNodeWithText("Guardar").performClick()
        ui.runOnIdle{assertTrue(creado)}
    }

    @Test fun cambiarConstructora() {
        val empresas = listOf(Empresa(1,"Chiclayo",UserRole.ADMINISTRADOR),
            Empresa(2,"Constructora Sur",UserRole.PROPIETARIO))
        var elegida by mutableStateOf<Empresa?>(null)
        ui.setContent {
            ObrasTheme(false) {
                val empresa = elegida
                if (empresa == null) Constructoras(empresas, seleccionar = { id ->
                    elegida = empresas.single { it.id == id }
                }, salir = {})
                else {
                    val perfil = UserProfile("persona","ana@example.org","Ana",empresa.rol,
                        company=empresa.nombre,empresaId=empresa.id,empresas=empresas)
                    CompositionLocalProvider(LocalConstructora provides perfil,
                        LocalCambiarEmpresa provides { elegida = null }) {
                        MisObras(perfil,listOf(Obra("1",if(empresa.id==1L)"Pimentel" else "Alameda","Perú")),
                            elegir={},actualizar={},salir={})
                    }
                }
            }
        }
        ui.onNodeWithText("Chiclayo").performClick()
        ui.onNodeWithText("Pimentel").assertIsDisplayed()
        ui.onNodeWithText("Elige una obra").assertExists()
        ui.onNodeWithText("Cambiar").performClick()
        ui.onNodeWithText("Constructora Sur").performClick()
        ui.onNodeWithText("Pimentel").assertDoesNotExist()
        ui.onNodeWithText("Alameda").assertIsDisplayed()
        ui.onNodeWithText("Elige una obra").assertExists()
    }

    @Test fun accesoClaroYOscuro(){
        val noche=mutableStateOf(false)
        ui.setContent { ObrasTheme(noche.value) {
            com.quiroz.obras.ui.login.LoginScreen({},{})
        }}
        ui.onNodeWithText("Continuar con Google").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("¿Olvidaste tu contraseña?").assertExists()
        captura("loginDia")
        ui.onNodeWithText("Crear cuenta").performClick()
        ui.onNodeWithText("Continuar").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Nombre de la constructora").performScrollTo().assertIsDisplayed()
        captura("registroDia")
        ui.onNodeWithText("Continuar").performScrollTo().performClick()
        ui.onNodeWithText("Completa la constructora, tus nombres y apellidos.").assertExists()
        ui.onNodeWithText("Ya tengo cuenta").performScrollTo().performClick()
        ui.runOnIdle { noche.value=true }
        captura("loginNoche")
        ui.onNodeWithText("Entrar").performClick()
        ui.onNodeWithText("Ingresa tu correo y contraseña.").assertExists()
    }

    @Test fun nuevaInvitacion(){
        val perfil=UserProfile("adm","admin@example.org","Ana",UserRole.ADMINISTRADOR,company="Chiclayo",
            obrasAutorizadas=listOf(Obra("1","Brisas de Pimentel","Chiclayo"),Obra("2","Alameda","Chiclayo")))
        val datos=mutableStateMapOf<String,String>()
        val obras=mutableStateListOf<Long>()
        val noche=mutableStateOf(false)
        var enviado=false
        ui.setContent { ObrasTheme(noche.value) {
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                androidx.compose.foundation.lazy.LazyColumn(contentPadding=PaddingValues(16.dp)) {
                    item { FormularioInvitacion(perfil,"1","Brisas de Pimentel",datos,obras,false){enviado=true} }
                }
            }
        }}
        ui.onNodeWithText("Dar acceso").assertIsNotEnabled()
        captura("invitarDia")
        ui.onNodeWithText("Nombre").performTextInput("Tomás")
        ui.onNodeWithText("Apellido").performTextInput("Sánchez")
        ui.onNodeWithText("Correo personal").performTextInput("tomas@example.org")
        ui.onNodeWithText("Almacenero").performScrollTo().performClick()
        ui.onNodeWithText("Alameda").performScrollTo().performClick()
        ui.runOnIdle { noche.value=true }
        ui.onNodeWithText("Dar acceso").performScrollTo().assertIsEnabled()
        captura("invitarNoche")
        ui.onNodeWithText("Dar acceso").performClick()
        ui.runOnIdle {
            assertTrue(enviado)
            assertEquals(listOf(2L),obras.toList())
            assertEquals("ALMACENERO",datos["rolInvitado"])
        }
    }
    @Test fun recuperacionInvalida(){
        val noche=mutableStateOf(false)
        ui.setContent { ObrasTheme(noche.value) { com.quiroz.obras.ui.login.RecoverPasswordScreen {} } }
        ui.onNodeWithText("¿Olvidaste tu contraseña?").assertIsDisplayed()
        captura("recuperarDia")
        ui.runOnIdle { noche.value=true }
        captura("recuperarNoche")
        ui.onNodeWithText("Correo electrónico").performTextInput("sin-arroba")
        ui.onNodeWithText("Enviar enlace").performClick()
        ui.onNodeWithText("Escribe un correo válido", substring=true).assertExists()
    }

    @Test fun cambioConValidacion() {
        val auth=com.google.firebase.auth.FirebaseAuth.getInstance()
        ui.setContent { ObrasTheme(false){Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                androidx.compose.material3.Text("Seguridad",style=MaterialTheme.typography.titleMedium)
                Ficha{CambioClave(auth,"prueba","prueba@example.org")}
            }
        }} }
        ui.onNodeWithText("Cambiar contraseña").performClick()
        captura("seguridad")
        ui.onNodeWithText("Contraseña actual").performTextInput("prueba001")
        ui.onNodeWithText("Nueva contraseña").performTextInput("prueba002")
        ui.onNodeWithText("Repetir contraseña").performTextInput("prueba003")
        ui.onNodeWithText("Guardar contraseña").performClick()
        ui.onNodeWithText("Las contraseñas no coinciden.").assertExists()
        ui.onNodeWithText("Cancelar").performClick()
        ui.onNodeWithText("Contraseña actual").assertDoesNotExist()
    }

    @Test fun estilosPanel(){
        val noche=mutableStateOf(false)
        val datos=JSONObject("""{"inventario":{"materiales":1,"disponibles":1,"bajos":0,"agotados":0,"valorizado":3528},"finanzas":{"porCategoria":[{"categoria":"Materiales","total":5040}]},"actividades":[{"nombre":"Columnas y losas","ejecutado":65}]}""")
        var volver=false
        var actualizar=false
        var destino=""
        ui.setContent { ObrasTheme(noche.value){
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                Column{
                    Column(Modifier.weight(1f).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        BarraGestion(true,true,{volver=true},{actualizar=true})
                        Resumen(datos,"dashboard",emptyMap())
                    }
                    com.quiroz.obras.ui.components.RoleBottomBar(UserRole.ADMINISTRADOR,"dashboard"){destino=it.route}
                }
            }
        }}
        ui.onNodeWithText("Gastos por categoría").performClick()
        ui.onNodeWithText("Actividades").performClick()
        captura("panelDia")
        ui.runOnIdle{noche.value=true}
        captura("panelNoche")
        ui.onNodeWithText("Volver").performClick()
        ui.onNodeWithText("Actualizar").performClick()
        ui.onNodeWithText("Obras").performClick()
        ui.runOnIdle {assertTrue(volver && actualizar);assertEquals("obras",destino)}
    }

    @Test fun nombreConstructora(){
        val rol=mutableStateOf(UserRole.PROPIETARIO)
        ui.setContent { ObrasTheme(false){
            CompositionLocalProvider(LocalConstructora provides UserProfile("test","ana@example.org","Ana",rol.value,company="Chiclayo")){
                Column(Modifier.padding(16.dp)){ConstructoraActual()}
            }
        }}
        ui.onNodeWithText("Editar constructora").assertDoesNotExist()
        ui.runOnIdle{rol.value=UserRole.ADMINISTRADOR}
        ui.onNodeWithText("Editar constructora").assertDoesNotExist()
        ui.onNodeWithText("Chiclayo").assertExists()
    }

    @Test fun primeraEmpresa(){
        var completo=false
        ui.setContent { ObrasTheme(false) {
            com.quiroz.obras.ui.main.AltaConstructora("prueba@example.org",salir={},actualizar={completo=true},
                crear={ if(it==mapOf("nombre" to "Ana","apellido" to "Perez","constructora" to "Norte")) 201 else 400 })
        }}
        ui.onNodeWithText("Revisar datos").assertIsNotEnabled()
        ui.onNodeWithText("Nombres").performTextInput("Ana")
        ui.onNodeWithText("Apellidos").performTextInput("Perez")
        ui.onNodeWithText("Nombre de la constructora").performTextInput("Norte")
        ui.onNodeWithText("Revisar datos").performScrollTo().performClick()
        ui.onNodeWithText("Ana Perez").assertExists()
        ui.onNodeWithText("Crear constructora").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(completo) }
    }

    @Test fun confirmaRegistro(){
        val pendiente=RegistroPendiente(context)
        pendiente.guardar("cuenta1","Ana","Pérez","Constructora Norte")
        assertTrue(pendiente.leer("cuenta2").isEmpty())
        ui.setContent { ObrasTheme(false) {
            AltaConstructora("ana@example.org",datos=pendiente.leer("cuenta1"),salir={},actualizar={},crear={201})
        }}
        ui.onNodeWithText("Ana Pérez").assertExists()
        ui.onNodeWithText("Constructora Norte").assertExists()
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        captura("confirmacionDia")
        ui.onNodeWithText("Corregir datos").performClick()
        ui.onNodeWithText("Apellidos").assertExists()
        pendiente.borrar()
    }

    @Test fun responderAviso(){
        val aviso=JSONObject("""{"id":9,"obraId":22,"mensaje":"Nueva consulta 1","leida":false}""")
        val detalle=JSONObject("""{"id":1,"obraId":22,"estado":"PENDIENTE","asunto":"Entrega","mensaje":"¿Cuándo terminan?","respuestas":[]}""")
        var abierta by mutableStateOf(false)
        val registros=mutableListOf<String>()
        ui.setContent { ObrasTheme(false) { Surface(Modifier.fillMaxSize()) {
            if(!abierta) Column { TarjetaConsulta(aviso,true,"Altos del Valle"){abierta=true} }
            else Conversacion(22,requireNotNull(idConsulta(aviso.raw("mensaje"))),"Altos del Valle",
                UserRole.ADMINISTRADOR,{abierta=false},{}){ruta,verbo,datos ->
                registros.add("$verbo $ruta")
                if(verbo=="POST") JSONObject(detalle.toString()).put("estado","RESPONDIDA")
                    .put("respuestas",org.json.JSONArray().put(datos)) else detalle
            }
        } } }
        ui.onNodeWithText("Abrir consulta").performClick()
        ui.onNodeWithText("¿Cuándo terminan?").assertIsDisplayed()
        ui.onNodeWithText("Enviar respuesta").assertIsNotEnabled()
        ui.onNodeWithText("Escribe tu respuesta").performTextInput("El martes")
        ui.onNodeWithText("Enviar respuesta").performClick()
        ui.onNodeWithText("El martes").assertExists()
        ui.onNodeWithText("Enviar respuesta").assertIsNotEnabled()
        ui.runOnIdle { assertEquals(listOf("GET obras/22/consultas/1","POST obras/22/consultas/1/respuestas"),registros) }
        ui.onNodeWithText("Volver").performClick()
        ui.onNodeWithText("Abrir consulta").assertExists()
    }

    @Test fun leerRespuesta(){
        val detalle=JSONObject("""{"id":1,"obraId":22,"estado":"RESPONDIDA","asunto":"Entrega","mensaje":"¿Cuándo terminan?","respuestas":[{"mensaje":"El martes"}]}""")
        ui.setContent { ObrasTheme(true) { Surface(Modifier.fillMaxSize()) {
            Conversacion(22,1,"Altos del Valle",UserRole.PROPIETARIO,{},{}){_,_,_->detalle}
        } } }
        ui.onNodeWithText("El martes").assertIsDisplayed()
        ui.onNodeWithText("Enviar respuesta").assertDoesNotExist()
    }

    @Test fun consultaCerrada(){
        val detalle=JSONObject("""{"id":1,"obraId":22,"estado":"CERRADA","asunto":"Entrega","mensaje":"¿Cuándo terminan?","respuestas":[]}""")
        ui.setContent { ObrasTheme(false) { Surface(Modifier.fillMaxSize()) {
            Conversacion(22,1,"Altos del Valle",UserRole.ADMINISTRADOR,{},{}){_,_,_->detalle}
        } } }
        ui.onNodeWithText("Consulta cerrada").assertIsDisplayed()
        ui.onNodeWithText("Enviar respuesta").assertDoesNotExist()
    }

    @Test fun accesoPendienteVisible() {
        val persona=JSONObject("""{"nombre":"Alex","apellido":"Quiroz","correo":"alex@example.org","envio":"EXISTENTE","rol":"PROPIETARIO"}""")
        var pulsado=false
        ui.setContent { ObrasTheme(false) {
            Registro(persona,"invitaciones",emptyMap()) {
                androidx.compose.material3.Button(onClick={pulsado=true}){ androidx.compose.material3.Text("Activar acceso") }
            }
        } }
        ui.onNodeWithText("Activar acceso").assertIsDisplayed().performClick()
        ui.onNodeWithText("Ver más").assertDoesNotExist()
        ui.runOnIdle { assertTrue(pulsado) }
    }

    @Test fun primerAccesoTemporal() {
        ui.setContent { ObrasTheme(false) { com.quiroz.obras.ui.login.LoginScreen({},{}) } }
        ui.onNodeWithText("Correo electrónico").performTextInput("ana@example.org")
        ui.onNodeWithText("Contraseña").performTextInput("OC-ABCD-2345-6789-WXYZ")
        ui.onNodeWithText("Entrar").performScrollTo().performClick()
        ui.onNodeWithText("Crea tu contraseña").assertIsDisplayed()
        captura("clavePersonal")
        ui.onNodeWithText("Nueva contraseña").performTextInput("ClaveLocal456")
        ui.onNodeWithText("Repite tu contraseña").performTextInput("Diferente789")
        ui.onNodeWithText("Guardar y entrar").performScrollTo().performClick()
        ui.onNodeWithText("Las contraseñas no coinciden.").assertExists()
        ui.onNodeWithText("Volver").performScrollTo().performClick()
        ui.onNodeWithText("Entrar").assertExists()
    }

    @Test fun correoIncompletoGoogle() {
        ui.setContent { ObrasTheme(false) { com.quiroz.obras.ui.login.LoginScreen({},{}) } }
        ui.onNodeWithText("Correo electrónico").performTextInput("incompleto")
        ui.onNodeWithText("Continuar con Google").performScrollTo().performClick()
        ui.onNodeWithText("Corrige el correo",substring=true).assertExists()
        ui.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        ui.onNodeWithText("Nombres").performTextInput("Ana")
        ui.onNodeWithText("Apellidos").performTextInput("Perez")
        ui.onNodeWithText("Nombre de la constructora").performTextInput("Norte")
        ui.onNodeWithText("Continuar con Google").performScrollTo().performClick()
        ui.onNodeWithText("Corrige el correo",substring=true).assertExists()
    }

    @Test fun barraPropietario(){
        var destino=""
        ui.setContent { ObrasTheme(false) {
            com.quiroz.obras.ui.components.RoleBottomBar(UserRole.PROPIETARIO,"dashboard"){destino=it.route}
        }}
        ui.onNodeWithText("Obras").assertDoesNotExist()
        ui.onNodeWithText("Inicio").assertIsDisplayed()
        ui.onNodeWithText("Fotos").assertIsDisplayed()
        ui.onNodeWithText("Reportes").assertIsDisplayed()
        ui.onNodeWithText("Consultas").performClick()
        ui.runOnIdle { assertEquals("consultas",destino) }
    }

    @Test fun perfilDesdeSelector() {
        val titular=UserProfile("p","ana@example.org","Ana Torres",UserRole.PROPIETARIO)
        val obras=listOf(Obra("1","Pimentel","Perú"))
        ui.setContent { ObrasTheme(false) {
            val nav=androidx.navigation.compose.rememberNavController()
            com.quiroz.obras.ui.navigation.AppNavigation(navController=nav,userProfile=titular,
                selectorObras={MisObras(titular,obras,elegir={},actualizar={},salir={})})
        }}
        ui.onNodeWithContentDescription("Mi perfil").performClick()
        ui.onNodeWithTag("perfil").assertIsDisplayed()
        ui.onNodeWithContentDescription("Mi perfil").assertDoesNotExist()
        ui.onAllNodes(isDialog()).assertCountEquals(0)
        captura("perfilPantalla")
        ui.onNodeWithContentDescription("Volver").performClick()
        ui.onNodeWithText("Mis obras").assertIsDisplayed()
        ui.onNodeWithText("Pimentel").assertExists()
    }

    @Test fun cambioRapido(){
        val obras=listOf(Obra("1","Edificio Altos del Valle","Calle Los Álamos 165, Pimentel"),
            Obra("2","Residencial Los Portales del Norte","Av. Los Sauces 428, La Victoria"))
        val abierto=mutableStateOf(true)
        var elegida=""
        ui.setContent { ObrasTheme(false) {
            if(abierto.value) CambiarObra(obras,"2",{elegida=it},{},{abierto.value=false})
        }}
        ui.onNodeWithText("Obra actual").assertIsDisplayed()
        ui.onNodeWithText(obras[1].nombre).performClick()
        ui.runOnIdle { assertFalse(abierto.value); assertEquals("",elegida); abierto.value=true }
        ui.onNodeWithText(obras[0].nombre).performClick()
        ui.runOnIdle { assertEquals("1",elegida); assertFalse(abierto.value) }
    }
}
