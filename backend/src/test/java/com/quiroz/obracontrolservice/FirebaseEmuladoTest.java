package com.quiroz.obracontrolservice;

import com.google.auth.oauth2.*;
import com.google.firebase.*;
import com.google.firebase.auth.FirebaseAuth;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="FIREBASE_AUTH_EMULATOR_HOST",matches="127[.]0[.]0[.]1:9099")
@ActiveProfiles("qa")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:authqa;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa","spring.datasource.password=","obra.avisos=false",
    "spring.security.user.password=solo-local","obra.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
class FirebaseEmuladoTest {
    @TestConfiguration
    static class Emulador {
        @Bean(destroyMethod="delete")
        FirebaseApp app(){
            return FirebaseApp.initializeApp(FirebaseOptions.builder().setProjectId("demo-obracontrol")
                .setCredentials(GoogleCredentials.create(new AccessToken("owner",new Date(System.currentTimeMillis()+3600000)))).build(),"qa");
        }
        @Bean FirebaseAuth firebase(FirebaseApp app){return FirebaseAuth.getInstance(app);}
    }
    @Autowired Datos db;
    @Autowired FirebaseAuth firebase;

    @Test void mismaIdentidadConClaveYGoogle() throws Exception {
        String correo="dos-"+UUID.randomUUID()+"@gmail.com";
        var usuario=firebase.createUser(new com.google.firebase.auth.UserRecord.CreateRequest().setEmail(correo));
        String link=firebase.generatePasswordResetLink(correo);
        String codigo=Arrays.stream(URI.create(link).getQuery().split("&"))
                .filter(k->k.startsWith("oobCode=")).findFirst().orElseThrow().substring(8);
        String clave=UUID.randomUUID().toString();
        String base="http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:";
        var cambio=http.send(HttpRequest.newBuilder(URI.create(base+"resetPassword?key=demo"))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(
                json.writeValueAsString(Map.of("oobCode",codigo,"newPassword",clave)))).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,cambio.statusCode());
        var cuenta=json.readTree(entrar("signInWithPassword",correo,clave));
        assertEquals(usuario.getUid(),cuenta.get("localId").asString());
        String idp=json.writeValueAsString(Map.of("email",correo,"email_verified",true,"sub",UUID.randomUUID().toString()));
        var datos=new HashMap<String,Object>();
        datos.put("idToken",cuenta.get("idToken").asString());
        datos.put("postBody","providerId=google.com&id_token="+java.net.URLEncoder.encode(idp,java.nio.charset.StandardCharsets.UTF_8));
        datos.put("requestUri","http://localhost");
        datos.put("returnSecureToken",true);
        for(int i=0;i<2;i++) {
            var respuesta=http.send(HttpRequest.newBuilder(URI.create(base+"signInWithIdp?key=demo"))
                    .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(
                    json.writeValueAsString(datos))).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,respuesta.statusCode());
            assertEquals(usuario.getUid(),json.readTree(respuesta.body()).get("localId").asString());
            datos.remove("idToken");
        }
        assertEquals(usuario.getUid(),json.readTree(entrar("signInWithPassword",correo,clave)).get("localId").asString());
    }
    @LocalServerPort int puerto;
    final HttpClient http=HttpClient.newHttpClient();
    final ObjectMapper json=new ObjectMapper();
    String entrar(String operacion,String correo,String clave) throws Exception {
        String url="http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:"+operacion+"?key=demo";
        var r=http.send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("email",correo,"password",clave,"returnSecureToken",true)))).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,r.statusCode());
        return r.body();
    }
    HttpResponse<String> api(String jwt,String ruta,String body) throws Exception {
        var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+puerto+"/api/"+ruta));
        if(jwt!=null)req.header("Authorization","Bearer "+jwt);
        if(body!=null)req.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        return http.send(req.build(),HttpResponse.BodyHandlers.ofString());
    }
    @Test void tresRoles() throws Exception {
        db.cambiar("insert into obras(empresa_id,id,nombre,direccion) values(1,1,'Pimentel','Chiclayo'),(1,2,'Privada','La Victoria')");
        var sesiones=new HashMap<String,String>();
        for(String rol:List.of("ADMINISTRADOR","ALMACENERO","PROPIETARIO")){
            String correo=rol.toLowerCase()+"-"+UUID.randomUUID()+"@example.org", clave=UUID.randomUUID().toString();
            var uid=json.readTree(entrar("signUp",correo,clave)).get("localId").asString();
            db.cambiar("insert into perfiles_firebase(uid,correo) values(?,?)",uid,correo);
            db.cambiar("insert into miembros_empresa values(1,?,?,true)",uid,rol);
            if(!rol.equals("ADMINISTRADOR"))db.cambiar("insert into asignaciones_obra values(1,?)",uid);
            String token=json.readTree(entrar("signInWithPassword",correo,clave)).get("idToken").asString();
            sesiones.put(rol,token);
            var respuesta=api(token,"auth/me",null);
            assertEquals(200,respuesta.statusCode(),rol);
            var perfil=json.readTree(respuesta.body());
            assertEquals(rol,perfil.get("rol").asString());
            assertEquals(uid,perfil.get("uid").asString());
            assertEquals(rol.equals("ADMINISTRADOR")?2:1,perfil.get("obras").size());
            assertEquals(200,api(token,"obras/1/dashboard",null).statusCode());
            assertEquals(rol.equals("ADMINISTRADOR")?200:403,api(token,"obras/2",null).statusCode());
        }
        String admin=sesiones.get("ADMINISTRADOR"),alm=sesiones.get("ALMACENERO"),prop=sesiones.get("PROPIETARIO");

        String correo="prueba-"+UUID.randomUUID()+"@gmail.com";
        String invitacion=json.writeValueAsString(Map.of("correo",correo,"rolInvitado","ALMACENERO"));
        String ruta="obras/1/invitaciones";
        String nuevo="alta-"+UUID.randomUUID()+"@example.org";
        String alta=invitacion.replace(correo,nuevo);
        assertEquals(403,api(prop,ruta+"/temporal",alta).statusCode());
        var respuestaAlta=api(admin,ruta+"/temporal",alta);
        assertEquals(200,respuestaAlta.statusCode());
        String codigo=json.readTree(respuestaAlta.body()).get("temporal").asString();
        var lista=api(admin,ruta,null).body();
        assertFalse(lista.contains(codigo));
        String renovar=ruta+"/"+json.readTree(lista).get(0).get("id").asLong()+"/temporal";
        db.cambiar("update invitaciones_google set vence=CURRENT_TIMESTAMP where correo=?",nuevo);
        assertEquals(400,api(null,"auth/activar",json.writeValueAsString(Map.of("correo",nuevo,"temporal",codigo,"nueva",UUID.randomUUID().toString()))).statusCode());
        String segundo=json.readTree(api(admin,renovar,"{}").body()).get("temporal").asString();
        String personal=UUID.randomUUID().toString();
        String cuerpo=json.writeValueAsString(Map.of("correo",nuevo,"temporal",segundo,"nueva",personal));
        assertEquals(400,api(null,"auth/activar",cuerpo.replace(segundo,codigo)).statusCode());
        assertEquals(400,api(null,"auth/activar",cuerpo.replace(nuevo,correo)).statusCode());
        assertEquals(400,api(null,"auth/activar",cuerpo.replace(personal,segundo)).statusCode());
        assertEquals(204,api(null,"auth/activar",cuerpo).statusCode());
        assertEquals(400,api(null,"auth/activar",cuerpo).statusCode());
        String tokenNuevo=json.readTree(entrar("signInWithPassword",nuevo,personal)).get("idToken").asString();
        assertEquals("ALMACENERO",json.readTree(api(tokenNuevo,"auth/me",null).body()).get("rol").asString());
        assertEquals(403,api(tokenNuevo,"obras/2",null).statusCode());
        String vacio="vacio-"+UUID.randomUUID()+"@example.org";
        var reserva=firebase.createUser(new com.google.firebase.auth.UserRecord.CreateRequest().setEmail(vacio));
        var codigoReserva=api(admin,ruta+"/temporal",alta.replace(nuevo,vacio));
        assertEquals(200,codigoReserva.statusCode());
        assertTrue(codigoReserva.body().contains("temporal"));
        String inicial=json.readTree(codigoReserva.body()).get("temporal").asString();
        assertEquals(204,api(null,"auth/activar",cuerpo.replace(nuevo,vacio).replace(segundo,inicial)).statusCode());
        var accesoReserva=json.readTree(entrar("signInWithPassword",vacio,personal));
        assertEquals(reserva.getUid(),accesoReserva.get("localId").asString());
        assertEquals(200,api(accesoReserva.get("idToken").asString(),"auth/me",null).statusCode());

        String verificado="validado-"+UUID.randomUUID()+"@example.org";
        firebase.createUser(new com.google.firebase.auth.UserRecord.CreateRequest()
                .setEmail(verificado).setPassword(personal).setEmailVerified(true));
        assertTrue(api(admin,ruta+"/temporal",alta.replace(nuevo,verificado)).body().contains("ASIGNADO"));
        var directo=json.readTree(entrar("signInWithPassword",verificado,personal)).get("idToken").asString();
        assertEquals(200,api(directo,"obras/1",null).statusCode());
        assertEquals(403,api(directo,"obras/2",null).statusCode());

        String posterior="posterior-"+UUID.randomUUID()+"@example.org";
        var sujeto=firebase.createUser(new com.google.firebase.auth.UserRecord.CreateRequest().setEmail(posterior));
        String emitida=json.readTree(api(admin,ruta+"/temporal",alta.replace(nuevo,posterior)).body()).get("temporal").asString();
        String elegida=UUID.randomUUID().toString();
        firebase.updateUser(new com.google.firebase.auth.UserRecord.UpdateRequest(sujeto.getUid()).setPassword(elegida));
        assertEquals(409,api(null,"auth/activar",cuerpo.replace(nuevo,posterior).replace(segundo,emitida)).statusCode());
        entrar("signInWithPassword",posterior,elegida);
        db.cambiar("delete from invitaciones_google where correo=?",posterior);
        String previo="previo-"+UUID.randomUUID()+"@example.org";
        entrar("signUp",previo,personal);
        assertTrue(api(admin,ruta+"/temporal",alta.replace(nuevo,previo)).body().contains("EXISTENTE"));
        entrar("signInWithPassword",previo,personal);
        db.cambiar("delete from invitaciones_google where correo=?",previo);
        assertEquals(403,api(prop,ruta,invitacion).statusCode());
        assertEquals(400,api(admin,ruta,invitacion.replace("ALMACENERO","ADMINISTRADOR")).statusCode());
        assertEquals(204,api(admin,ruta,invitacion).statusCode());
        assertTrue(api(admin,ruta,null).body().contains("CREAR_CLAVE"));
        var invitado=firebase.getUserByEmail(correo);
        String temporal=UUID.randomUUID().toString();
        firebase.updateUser(new com.google.firebase.auth.UserRecord.UpdateRequest(invitado.getUid()).setPassword(temporal));
        String otro=json.readTree(entrar("signInWithPassword",correo,temporal)).get("idToken").asString();
        assertEquals(403,api(otro,"auth/me",null).statusCode());
        // Solo el emulador admite esta identidad simulada del proveedor.
        String idp=json.writeValueAsString(Map.of("sub",UUID.randomUUID().toString(),"email",correo,"email_verified",true));
        String body=json.writeValueAsString(Map.of("postBody","providerId=google.com&id_token="+java.net.URLEncoder.encode(idp,java.nio.charset.StandardCharsets.UTF_8),"requestUri","http://localhost","returnSecureToken",true));
        var google=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=demo")).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,google.statusCode());
        String tokenGoogle=json.readTree(google.body()).get("idToken").asString();
        var acceso=api(tokenGoogle,"auth/me",null);
        assertEquals(200,acceso.statusCode());
        assertEquals("ALMACENERO",json.readTree(acceso.body()).get("rol").asString());
        assertEquals(403,api(tokenGoogle,"obras/2",null).statusCode());
        assertEquals("[]",api(admin,ruta,null).body());
        db.cambiar("update miembros_empresa set activo=false where uid in (select uid from perfiles_firebase where correo=?)",correo);
        assertEquals(403,api(tokenGoogle,"auth/me",null).statusCode());
        String material="""
            {"nombre":"Cemento","codigo":"C","unidad":"bolsas","ubicacion":"A","stockMinimo":2,"stockObjetivo":40,"costoUnitario":31}
            """;
        assertEquals(201,api(admin,"obras/1/materiales",material).statusCode());
        String mov="""
            {"tipo":"%s","materialId":1,"cantidad":%d,"solicitudId":"%s"%s}
            """;
        assertEquals(201,api(alm,"obras/1/movimientos",mov.formatted("INGRESO",20,UUID.randomUUID(),"")).statusCode());
        var salida=mov.formatted("SALIDA",3,UUID.randomUUID(),",\"partida\":\"Muros\",\"zona\":\"A\"");
        assertEquals(403,api(prop,"obras/1/movimientos",salida).statusCode());
        assertEquals(201,api(alm,"obras/1/movimientos",salida).statusCode());
        for(String t:sesiones.values()){
            assertEquals(17,json.readTree(api(t,"obras/1/materiales/1",null).body()).get("stockActual").asInt());
            assertEquals(2,json.readTree(api(t,"obras/1/movimientos",null).body()).size());
        }
    }
}
