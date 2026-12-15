package com.quiroz.obracontrolservice.obras;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/obras/{obraId}/{tipo:partidas|zonas|categorias|proveedores}")
@RequiredArgsConstructor
class CatalogoController {
    private final JdbcClient db;
    private final ObraRepository obras;
    private static final String EDITAR = "principal.adminEmpresa()";

    record Datos(@NotBlank @Size(max = 150) String nombre) {
        String limpio() {
            return nombre.strip().replaceAll("\\s+", " ");
        }

        String clave() {
            return limpio().toLowerCase(Locale.ROOT);
        }
    }

    record Item(long id, long obraId, String nombre, boolean activo) {}

    private void validarObra(long obraId) {
        if (!obras.existsById(obraId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La obra no existe");
        }
    }

    @GetMapping
    @PreAuthorize(
            "@accesos.puedeVer(principal,#obraId) and (#tipo != 'proveedores' or"
                    + " !hasRole('PROPIETARIO'))")
    List<Item> listar(
            @PathVariable long obraId,
            @PathVariable String tipo,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        validarObra(obraId);
        return db.sql(
                        """
                        SELECT id,obra_id,nombre,activo FROM catalogos_obra
                        WHERE obra_id=? AND tipo=? AND (activo OR ?) ORDER BY clave,id
                        """)
                .params(obraId, tipo, incluirInactivos)
                .query(Item.class)
                .list();
    }

    @GetMapping("/{id}")
    @PreAuthorize(
            "@accesos.puedeVer(principal,#obraId) and (#tipo != 'proveedores' or"
                    + " !hasRole('PROPIETARIO'))")
    Item obtener(@PathVariable long obraId, @PathVariable String tipo, @PathVariable long id) {
        return buscar(obraId, tipo, id);
    }

    @PostMapping
    @PreAuthorize(EDITAR)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Item crear(
            @PathVariable long obraId, @PathVariable String tipo, @Valid @RequestBody Datos datos) {
        validarObra(obraId);
        db.sql("INSERT INTO catalogos_obra(obra_id,tipo,nombre,clave) VALUES (?,?,?,?)")
                .params(obraId, tipo, datos.limpio(), datos.clave())
                .update();
        return db.sql(
                        "SELECT id,obra_id,nombre,activo FROM catalogos_obra WHERE obra_id=? AND"
                                + " tipo=? AND clave=?")
                .params(obraId, tipo, datos.clave())
                .query(Item.class)
                .single();
    }

    @PutMapping("/{id}")
    @PreAuthorize(EDITAR)
    @Transactional
    Item editar(
            @PathVariable long obraId,
            @PathVariable String tipo,
            @PathVariable long id,
            @Valid @RequestBody Datos datos) {
        db.sql("UPDATE catalogos_obra SET nombre=?,clave=? WHERE obra_id=? AND tipo=? AND id=?")
                .params(datos.limpio(), datos.clave(), obraId, tipo, id)
                .update();
        return buscar(obraId, tipo, id);
    }

    @PutMapping("/{id}/activo")
    @PreAuthorize(EDITAR)
    @Transactional
    Item activar(
            @PathVariable long obraId,
            @PathVariable String tipo,
            @PathVariable long id,
            @RequestParam boolean activo) {
        db.sql("UPDATE catalogos_obra SET activo=? WHERE obra_id=? AND tipo=? AND id=?")
                .params(activo, obraId, tipo, id)
                .update();
        return buscar(obraId, tipo, id);
    }

    private Item buscar(long obraId, String tipo, long id) {
        return db.sql(
                        "SELECT id,obra_id,nombre,activo FROM catalogos_obra WHERE obra_id=? AND"
                                + " tipo=? AND id=?")
                .params(obraId, tipo, id)
                .query(Item.class)
                .optional()
                .orElseThrow(
                        () ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND, "Registro inexistente en esta obra"));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    org.springframework.http.ProblemDetail duplicado() {
        return org.springframework.http.ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya existe ese nombre en la obra. Revisa también los registros inactivos.");
    }
}
