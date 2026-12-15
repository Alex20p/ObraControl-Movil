package com.quiroz.obracontrolservice.inventario;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record MaterialDatos(
        @NotBlank @Size(max = 40) String codigo,
        @NotBlank @Size(max = 150) String nombre,
        @NotBlank @Size(max = 30) String unidad,
        @NotBlank @Size(max = 150) String ubicacion,
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal costoUnitario,
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 3) BigDecimal stockMinimo,
        @NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal stockObjetivo,
        @Size(max = 500) String descripcion,
        @Positive Long categoriaId) {}
