package com.quiroz.obracontrolservice.obras;

public record ObraRespuesta(
        long id,
        String nombre,
        String direccion,
        String codigo,
        String descripcion,
        String ubicacion,
        String ingenieroUid,
        java.time.LocalDate fechaInicio,
        java.time.LocalDate fechaFinEstimada,
        java.time.LocalDate fechaFinReal,
        String estado) {}
