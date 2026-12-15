package com.quiroz.obracontrolservice;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class MigracionChiclayoTest {
    @Test
    void mantieneDatosDeVersionTres() throws Exception {
        boolean pg = "true".equals(System.getenv("OBRA_PG_TEST"));
        String schema = "migracion_" + UUID.randomUUID().toString().replace("-", "");
        var source = pg
                ? new DriverManagerDataSource(
                    "jdbc:postgresql://127.0.0.1:55432/obracontrol_pruebas?currentSchema=" + schema,
                    System.getenv("DB_USERNAME"), System.getenv("DB_PASSWORD"))
                : new DriverManagerDataSource("jdbc:h2:mem:" + schema
                    + ";DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE", "sa", "");
        var config = Flyway.configure().dataSource(source);
        if (pg) config.schemas(schema);
        config.target("3").load().migrate();
        var db = new JdbcTemplate(source);
        db.update("""
                insert into perfiles_firebase values
                ('u1','admin@example.org','ADMINISTRADOR',true),
                ('u2','alm@example.org','ALMACENERO',true),
                ('u3','prop@example.org','PROPIETARIO',false)
                """);
        db.update("""
                insert into obras(id,codigo,nombre,direccion,ingeniero_uid) values
                (11,'CHI-PIM-26','Condominio Brisas de Pimentel','Chiclayo','u1'),
                (22,'CHI-VIC-26','Edificio Alameda de Santa Victoria','Chiclayo','u1')
                """);
        db.update("insert into asignaciones_obra values(11,'u2'),(22,'u2'),(11,'u3')");
        db.update("""
                insert into materiales(id,obra_id,codigo,nombre,unidad,ubicacion,costo_unitario,
                    stock_minimo,stock_objetivo,stock_actual) values
                (17,11,'CEM-MS','Cemento','bolsas','Almacén',31.50,90,180,112),
                (18,22,'CEM-MS','Cemento','bolsas','Almacén',31.50,90,180,85)
                """);
        db.update("""
                insert into movimientos(material_id,solicitud_id,tipo,cantidad,saldo_anterior,
                    saldo_posterior,costo_unitario,observacion,registrado_por)
                values(17,?,'SALIDA',48,160,112,31.50,'Cimentación','u2')
                """,UUID.randomUUID());
        db.update("insert into presupuestos values(11,780000,780000),(22,540000,540000)");
        db.update("insert into auditoria(uid,rol,accion,entidad,obra_id) values('u1','ADMINISTRADOR','POST','obra',11)");
        db.update("""
                insert into invitaciones_google(correo,obra_id,rol,creado_por,vence)
                values('otro@example.org',22,'ALMACENERO','u1',CURRENT_TIMESTAMP)
                """);
        var antes = foto(db);
        var perfiles = db.queryForList("select uid,rol,activo from perfiles_firebase order by uid");
        var actual = Flyway.configure().dataSource(source);
        if (pg) actual.schemas(schema);
        var flyway = actual.load();
        flyway.migrate();
        assertEquals(antes, foto(db));
        assertEquals(perfiles, db.queryForList("select uid,rol,activo from miembros_empresa where empresa_id=1 order by uid"));
        assertEquals(2,db.queryForObject("select count(*) from obras where empresa_id=1",Integer.class));
        assertEquals(1,db.queryForObject("select count(*) from auditoria where empresa_id=1",Integer.class));
        assertEquals(1,db.queryForObject("select count(*) from invitaciones_google where empresa_id=1",Integer.class));
        assertEquals(0,flyway.migrate().migrationsExecuted);
        if (pg) {
            // Sustituye los tres parámetros de psql con datos locales de prueba.
            String alta = java.nio.file.Files.readString(java.nio.file.Path.of("scripts/alta-empresa.sql"))
                    .replace("\\set ON_ERROR_STOP on", "")
                    .replace(":'nombre'", "'Nueva constructora'")
                    .replace(":'ruc'", "'20123456789'")
                    .replace(":'correo'", "'Admin@example.org'");
            db.execute(alta);
            assertEquals("admin@example.org", db.queryForObject(
                    "select correo from altas_empresa where empresa_id=2", String.class));
            assertThrows(org.springframework.dao.DuplicateKeyException.class, () -> db.execute(alta));
            assertEquals(2, db.queryForObject("select count(*) from empresas", Integer.class));
            assertEquals(antes, foto(db));
        }
    }

    private List<List<Map<String,Object>>> foto(JdbcTemplate db) {
        return List.of(
            db.queryForList("select id,codigo,nombre,direccion,ingeniero_uid,estado from obras order by id"),
            db.queryForList("select uid,correo from perfiles_firebase order by uid"),
            db.queryForList("select * from asignaciones_obra order by obra_id,uid"),
            db.queryForList("select * from materiales order by id"),
            db.queryForList("select * from movimientos order by id"),
            db.queryForList("select * from presupuestos order by obra_id"),
            db.queryForList("select id,correo,obra_id,rol,creado_por,vence from invitaciones_google"),
            db.queryForList("select id,uid,rol,accion,entidad,obra_id,fecha from auditoria"));
    }
}
