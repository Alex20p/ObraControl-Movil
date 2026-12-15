package com.quiroz.obracontrolservice.obras;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ObraDatos(
        @NotBlank @Size(max = 150) String nombre,
        @NotBlank @Size(max = 250) String direccion,
        @Size(max = 40) String codigo,
        @Size(max = 1000) String descripcion,
        @Size(max = 250) String ubicacion,
        @Size(max = 128) String ingenieroUid,
        java.time.LocalDate fechaInicio,
        java.time.LocalDate fechaFinEstimada,
        java.time.LocalDate fechaFinReal) {}
