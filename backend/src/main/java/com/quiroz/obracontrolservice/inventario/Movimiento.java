package com.quiroz.obracontrolservice.inventario;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record Movimiento(
        long id,
        long materialId,
        UUID solicitudId,
        MovimientoDatos.Tipo tipo,
        BigDecimal cantidad,
        BigDecimal saldoAnterior,
        BigDecimal saldoPosterior,
        BigDecimal costoUnitario,
        String partida,
        String zona,
        String observacion,
        Long salidaId,
        String registradoPor,
        OffsetDateTime fecha) {}
