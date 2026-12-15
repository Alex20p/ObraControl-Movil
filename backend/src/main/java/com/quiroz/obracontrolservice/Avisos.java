package com.quiroz.obracontrolservice;

import static org.springframework.http.HttpStatus.*;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class Avisos {
    private final Datos db;

    public void emitir(long obra, String mensaje, String rol, String destinatario) {
        db.cambiar(
                """
                insert into notificaciones(uid,obra_id,mensaje)
                select p.uid,?,? from miembros_empresa p join obras o on o.empresa_id=p.empresa_id where o.id=? and p.activo and
                (p.rol='ADMINISTRADOR' or ((p.rol=? or p.uid=?) and exists
                (select 1 from asignaciones_obra a where a.obra_id=? and a.uid=p.uid)))
                """,
                obra,
                mensaje,
                obra,
                rol,
                destinatario,
                obra);
    }
}
