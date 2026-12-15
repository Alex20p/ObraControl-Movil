package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.ReportesService.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.time.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/obras/{obraId}/reportes")
@PreAuthorize("@accesos.puedeVer(principal,#obraId)")
class ReportesController {
    private final ReportesService servicio;

    @GetMapping(
            value = "/{tipo}",
            produces = {
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            })
    ResponseEntity<byte[]> generar(
            @PathVariable long obraId,
            @PathVariable Informe tipo,
            @RequestParam(defaultValue = "pdf") Formato formato,
            @RequestParam(required = false) LocalDate desde,
            @RequestParam(required = false) LocalDate hasta,
            @RequestParam(required = false) Long materialId,
            @RequestParam(required = false) String partida,
            @AuthenticationPrincipal Perfil p)
            throws IOException {
        return servicio.generar(obraId, tipo, formato, desde, hasta, materialId, partida, p);
    }
}
