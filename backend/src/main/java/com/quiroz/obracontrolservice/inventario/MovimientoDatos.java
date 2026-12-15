package com.quiroz.obracontrolservice.inventario;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record MovimientoDatos(
        @NotNull UUID solicitudId,
        @Positive long materialId,
        @NotNull Tipo tipo,
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 3) BigDecimal cantidad,
        @Size(max = 150) String partida,
        @Size(max = 150) String zona,
        @Size(max = 500) String observacion,
        @Positive Long salidaId,
        @PositiveOrZero @Digits(integer = 12, fraction = 3) BigDecimal saldoEsperado) {

    public enum Tipo {
        INGRESO,
        SALIDA,
        MERMA,
        DEVOLUCION,
        CONTEO
    }
}
