package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.Datos.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class AvancesService {
    private final Datos db;
    private final Avisos avisos;

    record Actividad(
            @NotBlank @Size(max = 150) String nombre,
            @Size(max = 500) String descripcion,
            Long partidaId,
            @NotNull LocalDate inicio,
            @NotNull LocalDate fin,
            @NotBlank @Size(max = 150) String responsable,
            @NotNull @Positive @DecimalMax("100") @Digits(integer = 3, fraction = 2)
                    BigDecimal peso) {}

    record Avance(
            @Positive long actividadId,
            @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2)
                    BigDecimal porcentaje,
            @Size(max = 500) String descripcion) {}

    List<Map<String, Object>> actividades(long obraId) {
        LocalDate hoy = LocalDate.now(LIMA);
        return db.filas(
                """
                select c.*,case when ejecutado=100 then 'COMPLETADA' when fin<? then 'RETRASADA'
                when ejecutado>0 then 'EN_PROCESO' else 'PENDIENTE' end estado
                from cronogramas c where obra_id=? order by inicio,id
                """,
                hoy,
                obraId);
    }

    Map<String, Object> crear(long obraId, Actividad a) {
        db.obra(obraId);
        db.partida(obraId, a.partidaId());
        exigir(!a.fin().isBefore(a.inicio()), "Fechas incompatibles");
        exigir(
                db.numero("select sum(peso) from cronogramas where obra_id=?", obraId)
                                .add(a.peso())
                                .compareTo(BigDecimal.valueOf(100))
                        <= 0,
                "El peso total supera 100%");
        long id =
                db.insertar(
                        """
insert into cronogramas(obra_id,nombre,descripcion,partida_id,inicio,fin,responsable,peso)
values(?,?,?,?,?,?,?,?)
""",
                        obraId,
                        a.nombre(),
                        a.descripcion(),
                        a.partidaId(),
                        a.inicio(),
                        a.fin(),
                        a.responsable(),
                        a.peso());
        return db.uno("select * from cronogramas where id=?", id);
    }

    List<Map<String, Object>> historial(long obraId) {
        return db.filas(
                "select a.* from avances a join cronogramas c on c.id=a.actividad_id where"
                        + " c.obra_id=? order by a.id desc",
                obraId);
    }

    Map<String, Object> registrar(long obraId, Avance a, Perfil usuario) {
        db.obra(obraId);
        exigir(
                db.numero("select sum(peso) from cronogramas where obra_id=?", obraId)
                                .compareTo(BigDecimal.valueOf(100))
                        == 0,
                "Completa el 100% de los pesos antes de registrar avances");
        var actividad =
                db.uno(
                        "select * from cronogramas where obra_id=? and id=? for update",
                        obraId,
                        a.actividadId());
        exigir(
                a.porcentaje().compareTo((BigDecimal) actividad.get("ejecutado")) > 0,
                "El avance debe aumentar");
        db.cambiar(
                "update cronogramas set ejecutado=?,fin_real=? where id=?",
                a.porcentaje(),
                a.porcentaje().intValue() == 100 ? LocalDate.now(LIMA) : null,
                a.actividadId());
        long id =
                db.insertar(
                        "insert into avances(actividad_id,porcentaje,descripcion,responsable)"
                                + " values(?,?,?,?)",
                        a.actividadId(),
                        a.porcentaje(),
                        a.descripcion(),
                        usuario.uid());
        avisos.emitir(obraId, "Nuevo avance de " + actividad.get("nombre"), "PROPIETARIO", null);
        return db.uno("select * from avances where id=?", id);
    }

    Map<String, Object> resumen(long obraId) {
        BigDecimal real = BigDecimal.ZERO, programado = BigDecimal.ZERO, pesos = BigDecimal.ZERO;
        LocalDate hoy = LocalDate.now(LIMA);
        for (var a : actividades(obraId)) {
            var peso = (BigDecimal) a.get("peso");
            pesos = pesos.add(peso);
            real = real.add(peso.multiply((BigDecimal) a.get("ejecutado")).movePointLeft(2));
            var inicio = (LocalDate) a.get("inicio");
            var fin = (LocalDate) a.get("fin");
            long dias = fin.toEpochDay() - inicio.toEpochDay() + 1;
            long transcurridos = Math.clamp(hoy.toEpochDay() - inicio.toEpochDay() + 1, 0L, dias);
            programado =
                    programado.add(
                            peso.multiply(BigDecimal.valueOf(transcurridos))
                                    .divide(
                                            BigDecimal.valueOf(dias),
                                            8,
                                            java.math.RoundingMode.HALF_UP));
        }
        return Map.of(
                "pesoTotal",
                pesos,
                "planCompleto",
                pesos.intValue() == 100,
                "avanceFisico",
                real,
                "programado",
                programado,
                "desviacion",
                real.subtract(programado));
    }
}
