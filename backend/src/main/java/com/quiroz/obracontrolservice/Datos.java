package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Component
@RequiredArgsConstructor
public class Datos {
    private final JdbcTemplate jdbc;
    public static final ZoneId LIMA = ZoneId.of("America/Lima");

    public static void exigir(boolean ok, String motivo) {
        if (!ok) throw new ResponseStatusException(CONFLICT, motivo);
    }

    public int cambiar(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public long insertar(String sql, Object... args) {
        var key = new GeneratedKeyHolder();
        jdbc.update(
                c -> {
                    var st = c.prepareStatement(sql, new String[] {"id"});
                    for (int i = 0; i < args.length; i++) st.setObject(i + 1, args[i]);
                    return st;
                },
                key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    public List<Map<String, Object>> filas(String sql, Object... args) {
        return jdbc.query(
                sql,
                (rs, n) -> {
                    var fila = new LinkedHashMap<String, Object>();
                    var meta = rs.getMetaData();
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        String[] partes =
                                meta.getColumnLabel(i).toLowerCase(Locale.ROOT).split("_");
                        StringBuilder nombre = new StringBuilder(partes[0]);
                        for (int k = 1; k < partes.length; k++)
                            nombre.append(Character.toUpperCase(partes[k].charAt(0)))
                                    .append(partes[k].substring(1));
                        Object v = rs.getObject(i);
                        if (v instanceof java.sql.Date d) v = d.toLocalDate();
                        if (v instanceof java.sql.Timestamp t) v = t.toInstant();
                        fila.put(nombre.toString(), v);
                    }
                    return fila;
                },
                args);
    }

    public Map<String, Object> uno(String sql, Object... args) {
        return filas(sql, args).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Registro inexistente"));
    }

    public void obra(long id) {
        uno("select id from obras where id=? for update", id);
    }

    public void partida(long obra, Long id) {
        if (id != null)
            uno(
                    "select id from catalogos_obra where obra_id=? and id=? and tipo='partidas' and"
                            + " activo",
                    obra,
                    id);
    }

    public BigDecimal numero(String sql, Object... args) {
        return Objects.requireNonNullElse(
                jdbc.queryForObject(sql, BigDecimal.class, args), BigDecimal.ZERO);
    }
}
