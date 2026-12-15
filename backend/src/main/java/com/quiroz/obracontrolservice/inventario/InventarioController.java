package com.quiroz.obracontrolservice.inventario;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;
import java.util.List;

@RestController
@PreAuthorize("@accesos.puedeVer(principal, #obraId)")
@RequestMapping("/api/obras/{obraId}")
@RequiredArgsConstructor
class InventarioController {
    private final InventarioService inventario;
    private final com.quiroz.obracontrolservice.Datos db;

    record EstadoMaterial(@jakarta.validation.constraints.NotNull Boolean activo) {}

    @PatchMapping("/materiales/{id}/estado")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @org.springframework.transaction.annotation.Transactional
    Material estado(
            @PathVariable long obraId,
            @PathVariable long id,
            @Valid @RequestBody EstadoMaterial e) {
        var m = inventario.material(obraId, id, true);
        com.quiroz.obracontrolservice.Datos.exigir(
                e.activo() || m.stockActual().signum() == 0, "Hay existencias");
        db.cambiar(
                "update materiales set activo=? where id=? and obra_id=?", e.activo(), id, obraId);
        return inventario.material(obraId, id, false);
    }

    @GetMapping("/materiales")
    List<Material> listarMateriales(
            @PathVariable long obraId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivos,
            @RequestParam(required = false) Nivel nivel) {
        return inventario.materiales(obraId).stream()
                .filter(
                        m ->
                                (incluirInactivos || m.activo())
                                        && (q == null
                                                || (m.nombre() + " " + m.codigo())
                                                        .toLowerCase(java.util.Locale.ROOT)
                                                        .contains(
                                                                q.toLowerCase(
                                                                        java.util.Locale.ROOT)))
                                        && (categoriaId == null
                                                || categoriaId.equals(m.categoriaId()))
                                        && (nivel == null
                                                || switch (nivel) {
                                                    case AGOTADO -> m.stockActual().signum() == 0;
                                                    case BAJO ->
                                                            m.stockActual().signum() > 0
                                                                    && m.stockActual()
                                                                                    .compareTo(
                                                                                            m
                                                                                                    .stockMinimo())
                                                                            <= 0;
                                                    case DISPONIBLE -> m.stockActual().signum() > 0;
                                                }))
                .toList();
    }

    enum Nivel {
        AGOTADO,
        BAJO,
        DISPONIBLE
    }

    public record Filtro(
            Long materialId,
            MovimientoDatos.Tipo tipo,
            java.time.LocalDate desde,
            java.time.LocalDate hasta,
            String responsable,
            String partida,
            String zona,
            @jakarta.validation.constraints.Min(0) Integer pagina,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(500)
                    Integer limite) {}

    @GetMapping("/materiales/{id}")
    Material material(@PathVariable long obraId, @PathVariable long id) {
        return inventario.material(obraId, id, false);
    }

    @PreAuthorize("principal.adminEmpresa()")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/materiales")
    ResponseEntity<Material> crearMaterial(
            @PathVariable long obraId, @Valid @RequestBody MaterialDatos datos) {
        Material material = inventario.guardarMaterial(obraId, null, datos);
        return ResponseEntity.created(uri(obraId, "materiales", material.id())).body(material);
    }

    @PreAuthorize("principal.adminEmpresa()")
    @PutMapping("/materiales/{id}")
    Material editarMaterial(
            @PathVariable long obraId,
            @PathVariable long id,
            @Valid @RequestBody MaterialDatos datos) {
        return inventario.guardarMaterial(obraId, id, datos);
    }

    @GetMapping("/movimientos")
    List<Movimiento> kardex(
            @PathVariable long obraId,
            @Valid @org.springdoc.core.annotations.ParameterObject Filtro filtro) {
        return inventario.movimientos(obraId, filtro);
    }

    @GetMapping("/movimientos/{id}")
    Movimiento movimiento(@PathVariable long obraId, @PathVariable long id) {
        return inventario.movimiento(obraId, id);
    }

    @PreAuthorize(
            "principal.adminEmpresa() or (hasRole('ALMACENERO') and @accesos.puedeVer(principal, #obraId)"
                    + " and #datos.tipo().name() != 'CONTEO')")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Reintento idéntico",
            useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "Movimiento nuevo",
            useReturnTypeSchema = true)
    @PostMapping("/movimientos")
    ResponseEntity<Movimiento> registrar(
            @PathVariable long obraId,
            @Valid @RequestBody MovimientoDatos datos,
            Principal usuario) {
        var registro = inventario.registrar(obraId, datos, usuario.getName());
        var movimiento = registro.movimiento();
        return registro.nuevo()
                ? ResponseEntity.created(uri(obraId, "movimientos", movimiento.id()))
                        .body(movimiento)
                : ResponseEntity.ok(movimiento);
    }

    private static URI uri(long obraId, String recurso, long id) {
        return URI.create("/api/obras/" + obraId + "/" + recurso + "/" + id);
    }
}
