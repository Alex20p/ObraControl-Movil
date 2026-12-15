package com.quiroz.obracontrolservice;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

@ActiveProfiles("local")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:obras_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
            "OBRA_BUCKET=",
            "obra.avisos=false",
            "spring.security.user.password=clave-prueba"
        })
class ObrasApiTest {
    private static final SecretKey CLAVE = Jwts.SIG.HS256.key().build();

    @DynamicPropertySource
    static void clavePrueba(DynamicPropertyRegistry props) {
        if ("true".equals(System.getenv("OBRA_PG_TEST"))) {
            String schema = "qa_" + java.util.UUID.randomUUID().toString().replace("-", "");
            props.add(
                    "spring.datasource.url",
                    () ->
                            "jdbc:postgresql://127.0.0.1:55432/obracontrol_pruebas?currentSchema="
                                    + schema);
            props.add("spring.datasource.username", () -> "${DB_USERNAME}");
            props.add("spring.datasource.password", () -> "${DB_PASSWORD}");
            props.add("spring.flyway.schemas", () -> schema);
        }
        props.add("obra.jwt.secret", () -> Encoders.BASE64.encode(CLAVE.getEncoded()));
    }

    @MockitoBean FirebaseAuth firebase;
    @MockitoBean com.google.firebase.messaging.FirebaseMessaging mensajes;
    @org.springframework.beans.factory.annotation.Autowired Datos db;
    @org.springframework.beans.factory.annotation.Autowired Avisos avisos;

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.beans.factory.ObjectProvider<
                    com.google.firebase.messaging.FirebaseMessaging>
            envio;

    private void identidad(String uid) throws Exception {
        var token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn(uid);
        when(firebase.verifyIdToken(uid, true)).thenReturn(token);
    }

    private HttpRequest.Builder como(String ruta, String uid) {
        return solicitud(ruta).header("Authorization", "Bearer " + uid);
    }

    @Test
    @Sql(
            statements = {
                "INSERT INTO obras(empresa_id,id,nombre,direccion) VALUES"
                        + " (1,71,'Privada','Lima'),(1,72,'Visible','Lima')",
                "INSERT INTO perfiles_firebase VALUES ('ing','i@example.org','ADMINISTRADOR',true),"
                    + "('alm','a@example.org','ALMACENERO',true),('prop','p@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "INSERT INTO asignaciones_obra VALUES (72,'prop'),(72,'alm')"
            })
    void controlaRolesYAsignaciones() throws Exception {
        for (String uid : new String[] {"ing", "alm", "prop", "pendiente"}) identidad(uid);
        assertEquals(403, enviar(como("auth/me", "pendiente")).statusCode());
        var perfil = enviar(como("auth/me", "prop"));
        assertEquals(200, perfil.statusCode());
        assertTrue(perfil.body().contains("PROPIETARIO"));
        assertFalse(perfil.body().contains("Privada"));
        assertTrue(perfil.body().contains("Visible"));
        assertFalse(enviar(como("obras", "alm")).body().contains("Privada"));
        assertEquals(403, enviar(como("obras/71", "prop")).statusCode());
        assertEquals(403, enviar(como("obras/71/materiales", "alm")).statusCode());
        assertEquals(200, enviar(como("obras/72/movimientos", "prop")).statusCode());
        assertEquals(403, enviar(como("usuarios", "alm")).statusCode());
        assertEquals(200, enviar(como("usuarios", "ing")).statusCode());
        String ruta = "obras/71/asignaciones/alm";
        assertEquals(
                403,
                enviar(como(ruta, "alm").PUT(HttpRequest.BodyPublishers.noBody())).statusCode());
        for (int i = 0; i < 2; i++) {
            assertEquals(
                    204,
                    enviar(como(ruta, "ing").PUT(HttpRequest.BodyPublishers.noBody()))
                            .statusCode());
        }
        assertEquals(200, enviar(como("obras/71/materiales", "alm")).statusCode());
        assertEquals(204, enviar(como(ruta, "ing").DELETE()).statusCode());
        assertEquals(403, enviar(como("obras/71/materiales", "alm")).statusCode());
        String datos =
                """
{"materialId":1,"solicitudId":"900bfac1-5442-4edb-95ec-e96916ab34e2","tipo":"INGRESO","cantidad":1}
""";
        assertEquals(
                403,
                enviar(
                                como("obras/72/movimientos", "prop")
                                        .header("Content-Type", "application/json")
                                        .POST(HttpRequest.BodyPublishers.ofString(datos)))
                        .statusCode());
    }

    @LocalServerPort int puerto;
    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpRequest.Builder solicitud(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + "/api/" + ruta));
    }

    private HttpResponse<String> enviar(HttpRequest.Builder req) throws Exception {
        return cliente.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> login(String clave) throws Exception {
        return enviar(
                solicitud("auth/login")
                        .header("Content-Type", "application/json")
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        "{\"usuario\":\"jefatura\",\"password\":\""
                                                + clave
                                                + "\"}")));
    }

    @Test
    void exigeSesionValida() throws Exception {
        assertEquals(401, enviar(solicitud("obras")).statusCode());
        assertEquals(401, login("incorrecta").statusCode());
        assertEquals(401, enviar(como("auth/me", "invalido")).statusCode());
        String vencido =
                Jwts.builder()
                        .issuer("obracontrolservice")
                        .subject("jefatura")
                        .expiration(Date.from(Instant.now().minusSeconds(60)))
                        .signWith(CLAVE)
                        .compact();
        assertEquals(
                401,
                enviar(solicitud("obras").header("Authorization", "Bearer " + vencido))
                        .statusCode());
    }

    @Test
    @Sql(
            statements =
                    "INSERT INTO obras(empresa_id,nombre, direccion) VALUES (1,'Residencial Los Algarrobos',"
                            + " 'Santa Victoria, Chiclayo')")
    void jefaturaObtieneTokenYConsultaObras() throws Exception {
        var sesion = login("clave-prueba");
        assertEquals(200, sesion.statusCode());
        assertTrue(sesion.headers().firstValue("Set-Cookie").isEmpty());
        var json = new ObjectMapper().readTree(sesion.body());
        assertEquals("Bearer", json.get("tipo").asString());
        assertEquals("jefatura", json.get("usuario").asString());
        var respuesta =
                enviar(
                        solicitud("obras")
                                .header("Authorization", "Bearer " + json.get("token").asString()));
        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.body().contains("Residencial Los Algarrobos"));
    }

    @Test
    @Sql(
            statements = {
                "INSERT INTO obras(empresa_id,id,nombre,direccion) VALUES"
                        + " (1,91,'Almacen','Lima'),(1,92,'Otra','Lima')",
                "INSERT INTO perfiles_firebase VALUES"
                    + " ('admin91','admin91@example.org','ADMINISTRADOR',true),"
                    + "('alm91','alm91@example.org','ALMACENERO',true),('prop91','prop91@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "INSERT INTO asignaciones_obra VALUES (91,'alm91'),(91,'prop91')"
            })
    void catalogosSeparadosPorObra() throws Exception {
        for (String uid : new String[] {"admin91", "alm91", "prop91"}) identidad(uid);
        String ruta = "obras/91/partidas";
        var body = HttpRequest.BodyPublishers.ofString("{\"nombre\":\"Cimentacion\"}");
        var alta =
                enviar(como(ruta, "admin91").header("Content-Type", "application/json").POST(body));
        assertEquals(201, alta.statusCode());
        long id = new ObjectMapper().readTree(alta.body()).get("id").asLong();
        assertEquals(
                409,
                enviar(como(ruta, "admin91").header("Content-Type", "application/json").POST(body))
                        .statusCode());
        assertEquals(
                403,
                enviar(como(ruta, "alm91").header("Content-Type", "application/json").POST(body))
                        .statusCode());
        assertEquals(403, enviar(como("obras/92/partidas", "alm91")).statusCode());
        assertEquals(403, enviar(como("obras/91/proveedores", "prop91")).statusCode());
        assertEquals(
                201,
                enviar(
                                como("obras/91/categorias", "admin91")
                                        .header("Content-Type", "application/json")
                                        .POST(body))
                        .statusCode());
        assertEquals(
                404,
                enviar(
                                como("obras/92/partidas/" + id, "admin91")
                                        .header("Content-Type", "application/json")
                                        .PUT(body))
                        .statusCode());
        assertEquals(
                200,
                enviar(
                                como(ruta + "/" + id + "/activo?activo=false", "admin91")
                                        .PUT(HttpRequest.BodyPublishers.noBody()))
                        .statusCode());
        assertEquals("[]", enviar(como(ruta, "prop91")).body());
        assertTrue(
                enviar(como(ruta + "?incluirInactivos=true", "admin91"))
                        .body()
                        .contains("Cimentacion"));
    }

    private tools.jackson.databind.JsonNode api(
            String uid, String metodo, String ruta, String json, int esperado) throws Exception {
        var cuerpo =
                json == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json);
        var r =
                enviar(
                        como(ruta, uid)
                                .header("Content-Type", "application/json")
                                .method(metodo, cuerpo));
        assertEquals(esperado, r.statusCode(), ruta + " " + r.body());
        return new ObjectMapper().readTree(r.body());
    }

    @Test
    @Sql(
            statements = {
                "insert into obras(empresa_id,id,nombre,direccion) values(1,81,'Obra','Lima')",
                "insert into perfiles_firebase"
                    + " values('a81','a81@example.org','ADMINISTRADOR',true),('b81','b81@example.org','ALMACENERO',true),('p81','p81@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "insert into asignaciones_obra values(81,'b81'),(81,'p81')"
            })
    void despachos() throws Exception {
        for (var u : java.util.List.of("a81", "b81", "p81")) identidad(u);
        String base = "obras/81/";
        long m =
                api(
                                "a81",
                                "POST",
                                base + "materiales",
                                """
{"nombre":"Arena","codigo":"A","unidad":"kg","ubicacion":"Patio","costoUnitario":5,"stockMinimo":2,"stockObjetivo":15}
""",
                                201)
                        .get("id")
                        .asLong();
        api(
                "a81",
                "POST",
                base + "materiales",
                """
{"nombre":"Arena","codigo":"A","unidad":"kg","ubicacion":"Patio","costoUnitario":5,"stockMinimo":2,"stockObjetivo":15}
""",
                409);
        String pedido =
                """
{"partida":"Piso","zona":"A","prioridad":"ALTA","detalles":[{"materialId":%d,"cantidad":5}]}
"""
                        .formatted(m);
        String ruta = base + "solicitudes";
        api("b81", "POST", ruta, pedido, 403);
        ruta += "/" + api("a81", "POST", ruta, pedido, 201).get("id").asLong() + "/atender";
        String dto =
                """
                {"solicitudId":"%s","materialId":%d,"cantidad":%d}
                """;
        String primera = dto.formatted(java.util.UUID.randomUUID(), m, 3);
        api("p81", "POST", ruta, primera, 403);
        api("b81", "POST", ruta, primera, 409);
        api(
                "b81",
                "POST",
                base + "movimientos",
                dto.formatted(java.util.UUID.randomUUID(), m, 6)
                        .replace("{", "{\"tipo\":\"INGRESO\","),
                201);
        assertEquals("PARCIAL", api("b81", "POST", ruta, primera, 200).get("estado").asString());
        api("b81", "POST", ruta, primera, 200);
        String fin = dto.formatted(java.util.UUID.randomUUID(), m, 2);
        assertEquals("ATENDIDA", api("b81", "POST", ruta, fin, 200).get("estado").asString());
        api("b81", "POST", ruta, fin, 200);
        api("b81", "POST", ruta, fin.replace(":2}", ":1}"), 409);
        assertEquals(
                1,
                api("p81", "GET", base + "materiales/" + m, null, 200).get("stockActual").asInt());
        assertEquals(3, api("p81", "GET", base + "movimientos", null, 200).size());
    }

    @Test
    @Sql(
            statements = {
                "insert into obras(empresa_id,id,nombre,direccion) values(1,82,'Obra de prueba','Lima')",
                "insert into perfiles_firebase"
                    + " values('a82','a82@example.org','ADMINISTRADOR',true),('b82','b82@example.org','ALMACENERO',true),('p82','p82@example.org','PROPIETARIO',true),('q82','q82@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "insert into asignaciones_obra values(82,'b82'),(82,'p82'),(82,'q82')"
            })
    void seguimiento() throws Exception {
        for (var uid : java.util.List.of("a82", "b82", "p82", "q82")) identidad(uid);
        String b = "obras/82/";
        api("a82", "PUT", b + "presupuesto", "{\"monto\":1000}", 200);
        api("b82", "GET", b + "gastos", null, 403);
        api(
                "a82",
                "POST",
                b + "gastos",
                """
                {"categoria":"MATERIALES","monto":250,"fecha":"2026-10-01"}
                """,
                201);
        String actividad =
                """
{"nombre":"Piso","inicio":"2026-10-01","fin":"2026-10-20","responsable":"Ing","peso":100}
""";
        long id = api("a82", "POST", b + "cronograma", actividad, 201).get("id").asLong();
        api("a82", "POST", b + "cronograma", actividad, 409);
        api("a82", "POST", b + "avances", "{\"actividadId\":" + id + ",\"porcentaje\":40}", 201);
        var panel = api("p82", "GET", b + "dashboard", null, 200);
        assertEquals(40, panel.get("avance").get("avanceFisico").asInt());
        assertEquals(25, panel.get("finanzas").get("avanceFinanciero").asInt());
        assertFalse(panel.has("inventario"));
        assertFalse(api("b82", "GET", b + "dashboard", null, 200).has("finanzas"));
        long consulta =
                api(
                                "p82",
                                "POST",
                                b + "consultas",
                                "{\"asunto\":\"Piso\",\"mensaje\":\"¿Cuándo termina?\"}",
                                201)
                        .get("id")
                        .asLong();
        api("q82", "GET", b + "consultas/" + consulta, null, 404);
        api("p82","GET","consultas",null,403);
        api("b82","GET","consultas",null,403);
        var entrada=api("a82","GET","consultas",null,200).get(0);
        assertEquals(consulta,entrada.get("id").asLong());
        assertEquals(82,entrada.get("obraId").asLong());
        assertEquals("Obra de prueba",entrada.get("nombreObra").asString());
        api(
                "a82",
                "POST",
                b + "consultas/" + consulta + "/respuestas",
                "{\"mensaje\":\"Mañana\"}",
                201);
        var lectura=api("p82","GET",b+"consultas/"+consulta,null,200);
        assertEquals("Mañana",lectura.get("respuestas").get(0).get("mensaje").asString());
        assertEquals("RESPONDIDA",api("a82","GET","consultas",null,200).get(0).get("estado").asString());
        assertEquals(2, api("p82", "GET", "notificaciones/pendientes", null, 200).size());
        api("p82", "PATCH", "notificaciones/leer-todas", null, 204);
        assertEquals(0, api("p82", "GET", "notificaciones/pendientes", null, 200).size());
        api("b82", "GET", b + "reportes/GASTOS", null, 403);
        for (String formato : java.util.List.of("pdf", "xlsx")) {
            var r =
                    cliente.send(
                            como(b + "reportes/GASTOS?formato=" + formato, "p82").build(),
                            HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, r.statusCode());
            if (formato.equals("pdf")) {
                try (var doc = org.apache.pdfbox.Loader.loadPDF(r.body())) {
                    assertEquals(1, doc.getNumberOfPages());
                }
            } else {
                try (var libro =
                        new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                                new java.io.ByteArrayInputStream(r.body()))) {
                    assertEquals(
                            250, libro.getSheetAt(0).getRow(3).getCell(3).getNumericCellValue());
                }
            }
        }
        assertTrue(api("a82", "GET", "auditoria", null, 200).size() > 0);
        api("a82", "PATCH", "usuarios/b82/estado", "{\"activo\":false}", 200);
        api("b82", "GET", "auth/me", null, 403);
    }

    @Test
    @Sql(
            statements = {
                "insert into obras(empresa_id,id,nombre,direccion) values(1,83,'Equipo','Perú')",
                "insert into perfiles_firebase"
                    + " values('a83','a83@example.org','ADMINISTRADOR',true),('p83','p83@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "insert into asignaciones_obra values(83,'p83')"
            })
    void usuariosYDispositivos() throws Exception {
        identidad("a83");
        identidad("p83");
        api("a83", "PATCH", "usuarios/a83/estado", "{\"activo\":false}", 409);
        api("a83", "PUT", "usuarios/a83", "{\"rol\":\"PROPIETARIO\"}", 409);
        api("a83", "DELETE", "obras/83/asignaciones/a83", null, 409);
        api("p83", "DELETE", "obras/83/asignaciones/a83", null, 403);
        api("p83", "PUT", "usuarios/a83", "{\"rol\":\"PROPIETARIO\"}", 403);
        api("p83", "PATCH", "usuarios/a83/estado", "{\"activo\":false}", 403);
        var d = api("p83", "POST", "dispositivos", "{\"token\":\"solo-prueba\"}", 200);
        api("p83", "DELETE", "dispositivos/" + d.get("id").asLong(), null, 204);
        api("a83", "PATCH", "obras/83/estado", "{\"estado\":\"EN_EJECUCION\"}", 200);
        assertTrue(api("p83", "GET", "dashboard", null, 200).get("activas").asInt() > 0);
        api("a83", "PUT", "usuarios/p83", "{\"rol\":\"ALMACENERO\"}", 200);
        api("p83", "GET", "obras/83", null, 403);
        api("p83", "GET", "auditoria", null, 403);
    }

    @Test
    @Sql(
            statements = {
                "insert into obras(empresa_id,id,nombre,direccion) values(1,84,'Almacén','Lima')",
                "insert into perfiles_firebase"
                    + " values('a84','a84@example.org','ADMINISTRADOR',true),('b84','b84@example.org','ALMACENERO',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase p where rol_original is not null and not exists (select 1 from miembros_empresa m where m.uid=p.uid)",
                "insert into asignaciones_obra values(84,'b84')"
            })
    void colaDeAvisos() throws Exception {
        identidad("b84");
        api("b84", "POST", "dispositivos", "{\"token\":\"fcm-simulado\"}", 200);
        avisos.emitir(84, "Stock mínimo", "ALMACENERO", null);
        var cola = new Mensajeria(envio, db, avisos);
        var error = mock(com.google.firebase.messaging.FirebaseMessagingException.class);
        when(mensajes.send(any())).thenThrow(error).thenReturn("confirmado");
        cola.enviar();
        assertEquals(1, api("b84", "GET", "notificaciones", null, 200).size());
        cola.enviar();
        cola.enviar();
        verify(mensajes, times(2)).send(any());
    }

    @Test
    @Sql(
            statements = {
                "insert into obras(empresa_id,id,nombre,direccion) values(1,85,'Fotos','Lima')",
                "insert into perfiles_firebase values('a85','a85@example.org','ADMINISTRADOR',true)",
                "insert into miembros_empresa select 1,uid,rol_original,activo_original from perfiles_firebase where uid='a85'",
                "insert into perfiles_firebase values('p85','p85@example.org','PROPIETARIO',true)",
                "insert into miembros_empresa values(1,'p85','PROPIETARIO',true)",
                "insert into asignaciones_obra values(85,'p85')"
            })
    void validaFotosYRestringeLecturaSinBucket() throws Exception {
        identidad("a85");
        identidad("p85");
        String ruta = "obras/85/evidencias";
        for (int intento = 0; intento < 3; intento++) {
            int status = intento == 0 ? 415 : 201;
            boolean visible = intento == 2;
            var bytes = new java.io.ByteArrayOutputStream();
            bytes.write(
                    "--obra85\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\"foto.png\"\r\nContent-Type: image/png\r\n\r\n"
                            .getBytes());
            if (status == 415) bytes.write("texto".getBytes());
            else
                javax.imageio.ImageIO.write(
                        new java.awt.image.BufferedImage(5, 5, 1), "png", bytes);
            bytes.write("\r\n--obra85--\r\n".getBytes());
            var r =
                    enviar(
                            como(ruta + "?descripcion=Foto&visible=" + visible, "a85")
                                    .header("Content-Type", "multipart/form-data; boundary=obra85")
                                    .POST(
                                            HttpRequest.BodyPublishers.ofByteArray(
                                                    bytes.toByteArray())));
            assertEquals(status, r.statusCode(), r.body());
            if (status == 415) continue;
            String foto = ruta + "/" + new ObjectMapper().readTree(r.body()).get("id").asLong();
            var original = cliente.send(como(foto, "a85").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, original.statusCode());
            assertEquals(5, javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(original.body())).getWidth());
            var lectura = cliente.send(como(foto, "p85").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(visible ? 200 : 404, lectura.statusCode());
            if (visible) assertTrue(java.util.Arrays.equals(original.body(), lectura.body()));
            assertEquals(visible ? 1 : 0, api("p85", "GET", ruta, null, 200).size());
            assertEquals(visible ? 1 : 0, api("p85", "GET", "notificaciones", null, 200).size());
            api("a85", "DELETE", foto, null, 204);
            assertTrue(api("a85", "GET", ruta, null, 200).isEmpty());
        }
    }

    @Test
    @Sql(statements = {
        "insert into empresas(id,nombre) values(101,'Norte'),(102,'Sur')",
        "insert into obras(empresa_id,id,nombre,direccion,codigo) values(101,101,'Torre Norte','Piura','ABC'),(102,102,'Torre Sur','Tacna','ABC')",
        "insert into perfiles_firebase(uid,correo) values('norte','n@example.org'),('sur','s@example.org'),('ambas','dos@example.org')",
        "insert into miembros_empresa values(101,'norte','ADMINISTRADOR',true),(102,'sur','ADMINISTRADOR',true),(101,'ambas','ALMACENERO',true),(102,'ambas','PROPIETARIO',true)",
        "insert into consultas(obra_id,autor,asunto,mensaje) values (102,'ambas','Entrega','Fecha')",
        "insert into asignaciones_obra values(101,'ambas'),(102,'ambas')"
    })
    void aislaConstructoras() throws Exception {
        for (String uid : java.util.List.of("norte","sur","ambas")) identidad(uid);
        assertTrue(api("norte","GET","consultas",null,200).isEmpty());
        assertEquals(1,api("sur","GET","consultas",null,200).size());
        var perfil = api("ambas","GET","auth/me",null,200);
        assertEquals(2, perfil.get("empresas").size());
        assertEquals("ALMACENERO",perfil.get("rol").asText());
        var sur = enviar(como("auth/me","ambas").header("X-Empresa-Id","102"));
        assertEquals("PROPIETARIO",new ObjectMapper().readTree(sur.body()).get("rol").asText());
        assertFalse(sur.body().contains("Torre Norte"));
        assertEquals(403,enviar(como("obras","norte").header("X-Empresa-Id","102")).statusCode());
        assertEquals(400,enviar(como("obras","norte").header("X-Empresa-Id","abc")).statusCode());
        assertEquals(1,api("norte","GET","obras",null,200).size());
        assertEquals(2,api("sur","GET","usuarios",null,200).size());
        api("sur","GET","usuarios/norte",null,404);
        api("sur","PATCH","usuarios/norte/estado","{\"activo\":false}",404);
        api("sur","GET","obras/101",null,403);
        api("sur","PATCH","obras/101/estado","{\"estado\":\"FINALIZADA\"}",403);
        api("sur","GET","obras/101/dashboard",null,403);
        api("sur","GET","obras/101/materiales",null,403);
        api("sur","DELETE","obras/101/asignaciones/ambas",null,403);
        api("sur","PUT","obras/102/asignaciones/norte",null,404);
        avisos.emitir(101,"Solo norte","ALMACENERO",null);
        assertEquals(0,api("sur","GET","notificaciones",null,200).size());
        assertEquals(1,api("norte","GET","notificaciones",null,200).size());
        api("sur","PUT","usuarios/ambas","{\"rol\":\"ALMACENERO\"}",200);
        api("sur","PATCH","usuarios/ambas/estado","{\"activo\":false}",200);
        assertEquals(403,enviar(como("auth/me","ambas").header("X-Empresa-Id","102")).statusCode());
        api("ambas","GET","obras/101",null,200);
        assertEquals(0,api("norte","GET","auditoria",null,200).size());
        assertTrue(api("sur","GET","auditoria",null,200).size()>=2);
        String cambio = "{\"nombre\":\"  Constructora Horizonte  \"}";
        api("ambas","PUT","empresa/nombre",cambio,403);
        api("norte","PUT","empresa/nombre","{\"nombre\":\" \"}",403);
        var otra=api("sur","GET","auth/me",null,200);
        api("norte","PUT","empresa/nombre",cambio,403);
        assertEquals(otra,api("sur","GET","auth/me",null,200));
        var nueva=api("ambas","GET","auth/me",null,200);
        assertEquals("Norte",nueva.get("empresas").get(0).get("nombre").asString());
        assertEquals(perfil.get("obras"),nueva.get("obras"));
        assertEquals(0,api("norte","GET","auditoria",null,200).size());
        String invitacion = "{\"correo\":\"nuevo@example.org\",\"rolInvitado\":\"PROPIETARIO\"}";
        api("sur","POST","obras/102/invitaciones",invitacion,204);
        api("norte","POST","obras/101/invitaciones",invitacion,204);
        var token = mock(FirebaseToken.class);
        when(firebase.verifyIdToken("nuevo",true)).thenReturn(token);
        when(token.getUid()).thenReturn("nuevo");
        when(token.getEmail()).thenReturn("nuevo@example.org");
        when(token.getClaims()).thenReturn(java.util.Map.of("firebase",java.util.Map.of("sign_in_provider","google.com")));
        api("nuevo","GET","auth/me",null,403);
        when(token.isEmailVerified()).thenReturn(true);
        assertEquals(2,api("nuevo","GET","auth/me",null,200).get("empresas").size());
        assertEquals(1,api("nuevo","GET","obras",null,200).size());
    }

    @Test
    void primerAdministradorSoloConAltaVerificada() throws Exception {
        long empresa = db.insertar("insert into empresas(nombre) values(?)","Constructora nueva");
        db.cambiar("insert into altas_empresa values(?,?,?)",empresa,"alta@example.org",Instant.now().plusSeconds(600).atOffset(java.time.ZoneOffset.UTC));
        var token = mock(FirebaseToken.class);
        when(firebase.verifyIdToken("alta",true)).thenReturn(token);
        when(token.getUid()).thenReturn("alta");
        when(token.getEmail()).thenReturn("alta@example.org");
        when(token.getClaims()).thenReturn(java.util.Map.of("firebase",java.util.Map.of("sign_in_provider","google.com")));
        api("alta","GET","auth/me",null,403);
        when(token.isEmailVerified()).thenReturn(true);
        var perfil = api("alta","GET","auth/me",null,200);
        assertEquals(empresa,perfil.get("empresaId").asLong());
        assertEquals("ADMINISTRADOR",perfil.get("rol").asText());
        assertEquals(0,perfil.get("obras").size());
        api("alta","POST","obras","{\"nombre\":\"Nuevo edificio\",\"direccion\":\"Calle Azul 200\"}",201);
        assertEquals(1,api("alta","GET","obras",null,200).size());
        assertTrue(db.filas("select * from altas_empresa where empresa_id=?",empresa).isEmpty());
    }

    @Test
    @Sql(statements={
        "insert into empresas(id,nombre) values(301,'Taller'),(302,'Externa')",
        "insert into obras(id,empresa_id,nombre,direccion) values(301,301,'A','Perú'),(303,301,'B','Perú'),(302,302,'C','Perú')",
        "insert into perfiles_firebase(uid,correo) values('admin301','a301@example.org')",
        "insert into miembros_empresa values(301,'admin301','ADMINISTRADOR',true)"
    })
    void accesoPorCorreoVerificado() throws Exception {
        identidad("admin301");
        String ruta="obras/301/invitaciones";
        String alta="""
                {"correo":"ana301@example.org","nombre":"Ana","apellido":"López","telefono":"987654321",
                 "rolInvitado":"PROPIETARIO","obras":[301,303]}
                """;
        api("admin301","POST",ruta,alta.replace("303","302"),403);
        api("admin301","POST",ruta,alta,204);
        var fila=api("admin301","GET",ruta,null,200).get(0);
        assertEquals("SIN_CONFIGURAR",fila.get("envio").asString());
        String reenvio=ruta+"/"+fila.get("id").asLong()+"/reenviar";
        api("admin301","POST",reenvio,null,409);
        db.cambiar("update invitaciones_google set intento=null where empresa_id=301");
        api("admin301","POST",reenvio,null,204);
        var token=mock(FirebaseToken.class);
        when(firebase.verifyIdToken("ana301",true)).thenReturn(token);
        when(token.getUid()).thenReturn("ana301");
        when(token.getEmail()).thenReturn("ANA301@example.org");
        when(token.getClaims()).thenReturn(java.util.Map.of("firebase",java.util.Map.of("sign_in_provider","password")));
        api("ana301","GET","auth/me",null,403);
        when(token.isEmailVerified()).thenReturn(true);
        var perfil=api("ana301","GET","auth/me",null,200);
        assertEquals(2,perfil.get("obras").size());
        when(token.getClaims()).thenReturn(java.util.Map.of("firebase",java.util.Map.of("sign_in_provider","google.com")));
        assertEquals(perfil,api("ana301","GET","auth/me",null,200));
        assertEquals("Ana",api("admin301","GET","usuarios/ana301",null,200).get("nombre").asString());
        String editar="""
                {"nombre":"Ana María","apellido":"Pérez","telefono":"987654321"}
                """;
        api("ana301","PUT","auth/me",editar,400);
        api("ana301","PUT","auth/me","{\"telefono\":\"abc\"}",400);
        api("ana301","PUT","auth/me","{\"telefono\":\"987654321\"}",204);
        var actualizado=api("ana301","GET","auth/me",null,200);
        assertEquals("987654321",actualizado.get("contacto").get("telefono").asString());
        assertEquals("Ana",actualizado.get("contacto").get("nombre").asString());
        assertEquals(perfil.get("rol"),actualizado.get("rol"));
        assertEquals(perfil.get("obras"),actualizado.get("obras"));
        api("admin301","PUT","auth/me",editar,400);
        api("admin301","PUT","auth/me","{\"telefono\":\"987654320\"}",204);
        api("admin301","PUT","auth/me","{\"telefono\":null}",204);
        assertEquals("Ana",api("admin301","GET","usuarios/ana301",null,200).get("nombre").asString());
        assertEquals(0,api("admin301","GET",ruta,null,200).size());
    }

    @Test void correoSeguro() {
        var datos=new CorreoInvitacion.DatosCorreo("ana@example.org","Ana","<b>","PROPIETARIO","Empresa","Obra");
        var html=CorreoInvitacion.plantilla(datos,java.util.List.of("Torre B"),"https://example.org/?a=1&b=2","");
        assertTrue(html.contains("Torre B") && html.contains("&lt;b&gt;") && html.contains("Crear mi contraseña"));
        assertFalse(html.contains("Descargar"));
        var existente=CorreoInvitacion.plantilla(datos,java.util.List.of(),"","https://drive.google.com/file/d/demo");
        assertFalse(existente.contains("Crear mi contraseña"));
        assertTrue(existente.contains("Descargar"));
    }

    @Test
    void primeraConstructoraAislada() throws Exception {
        var token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn("altaNueva");
        when(token.getEmail()).thenReturn("altaNueva@example.org");
        when(token.getClaims()).thenReturn(java.util.Map.of("firebase",java.util.Map.of("sign_in_provider","password")));
        when(firebase.verifyIdToken("altaNueva",true)).thenReturn(token);
        String ruta = "auth/constructora";
        var body = HttpRequest.BodyPublishers.ofString("""
            {"constructora":"Constructora Prueba","nombre":"Sara","apellido":"Perez"}
            """);
        var alta = como(ruta,"altaNueva").header("Content-Type","application/json").POST(body);
        assertEquals(403,enviar(alta).statusCode());
        when(token.isEmailVerified()).thenReturn(true);
        assertEquals(403,enviar(como(ruta,"altaNueva").header("Content-Type","application/json")
                .header("X-Empresa-Id","1").POST(body)).statusCode());
        assertEquals(403,enviar(como("auth/me","altaNueva")).statusCode());
        assertEquals(201,enviar(alta).statusCode());
        assertEquals(409,enviar(alta).statusCode());
        var perfil = enviar(como("auth/me","altaNueva"));
        assertEquals(200,perfil.statusCode());
        assertTrue(perfil.body().contains("Constructora Prueba"));
        assertTrue(perfil.body().contains("ADMINISTRADOR"));
        assertTrue(perfil.body().contains("Sara"));
        assertEquals(403,enviar(como("auth/me","altaNueva").header("X-Empresa-Id","1")).statusCode());
        assertEquals(200,enviar(como("usuarios","altaNueva")).statusCode());
    }
}
