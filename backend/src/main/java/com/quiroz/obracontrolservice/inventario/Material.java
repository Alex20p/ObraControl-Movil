package com.quiroz.obracontrolservice.inventario;

import java.math.BigDecimal;

public record Material(
        long id,
        long obraId,
        String codigo,
        String nombre,
        String unidad,
        String ubicacion,
        BigDecimal costoUnitario,
        BigDecimal stockMinimo,
        BigDecimal stockObjetivo,
        BigDecimal stockActual,
        boolean activo,
        String descripcion,
        Long categoriaId) {}
