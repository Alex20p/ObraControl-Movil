package com.quiroz.obracontrolservice.obras;

import jakarta.persistence.*;

@Entity
@Table(name = "obras")
class Obra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false, length = 250)
    private String direccion;

    @Column(nullable = false, updatable = false)
    long empresaId;

    private String codigo;
    private String descripcion;
    private String ubicacion;
    private String ingenieroUid;
    private java.time.LocalDate fechaInicio;
    private java.time.LocalDate fechaFinEstimada;
    private java.time.LocalDate fechaFinReal;
    String estado = "PLANIFICADA";

    protected Obra() {}

    void actualizar(ObraDatos datos) {
        nombre = datos.nombre().strip();
        direccion = datos.direccion().strip();
        if (datos.codigo() != null) codigo = datos.codigo();
        if (datos.descripcion() != null) descripcion = datos.descripcion();
        if (datos.ubicacion() != null) ubicacion = datos.ubicacion();
        if (datos.ingenieroUid() != null) ingenieroUid = datos.ingenieroUid();
        if (datos.fechaInicio() != null) fechaInicio = datos.fechaInicio();
        if (datos.fechaFinEstimada() != null) fechaFinEstimada = datos.fechaFinEstimada();
        if (datos.fechaFinReal() != null) fechaFinReal = datos.fechaFinReal();
        if (fechaInicio != null
                && ((fechaFinEstimada != null && fechaFinEstimada.isBefore(fechaInicio))
                        || (fechaFinReal != null && fechaFinReal.isBefore(fechaInicio))))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Fechas incompatibles");
    }

    ObraRespuesta respuesta() {
        return new ObraRespuesta(
                id,
                nombre,
                direccion,
                codigo,
                descripcion,
                ubicacion,
                ingenieroUid,
                fechaInicio,
                fechaFinEstimada,
                fechaFinReal,
                estado);
    }
}
