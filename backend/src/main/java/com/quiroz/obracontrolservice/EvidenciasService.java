package com.quiroz.obracontrolservice;

import static com.quiroz.obracontrolservice.Datos.*;

import static org.springframework.http.HttpStatus.*;

import com.quiroz.obracontrolservice.Accesos.Perfil;

import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
class EvidenciasService {
    private final Datos db;
    private final Avisos avisos;

    private final org.springframework.beans.factory.ObjectProvider<com.google.firebase.FirebaseApp>
            firebase;

    @org.springframework.beans.factory.annotation.Value("${OBRA_BUCKET:}")
    private String bucket;

    private com.google.cloud.storage.Bucket almacen() {
        var app = firebase.getIfAvailable();
        if (app == null || bucket.isBlank())
            throw new ResponseStatusException(
                    SERVICE_UNAVAILABLE, "Falta configurar el almacenamiento privado");
        return com.google.firebase.cloud.StorageClient.getInstance(app).bucket(bucket);
    }

    List<Map<String, Object>> listar(long obraId, Perfil p) {
        return db.filas(
                """
select id,obra_id,avance_id,descripcion,responsable,fecha,visible,tipo from evidencias
where obra_id=? and activo and (visible or ?) order by id desc
""",
                obraId,
                p.adminEmpresa());
    }

    org.springframework.http.ResponseEntity<byte[]> descargar(long obraId, long id, Perfil p) {
        var e =
                db.uno(
                        "select ruta,tipo,contenido from evidencias where obra_id=? and id=? and activo and"
                                + " (visible or ?)",
                        obraId,
                        id,
                        p.adminEmpresa());
        byte[] contenido = (byte[]) e.get("contenido");
        if (contenido == null) {
            var blob = almacen().get((String) e.get("ruta"));
            if (blob == null) throw new ResponseStatusException(NOT_FOUND);
            contenido = blob.getContent();
        }
        return org.springframework.http.ResponseEntity.ok()
                .header("Cache-Control", "private, no-store")
                .header("Content-Type", (String) e.get("tipo"))
                .body(contenido);
    }

    Map<String, Object> subir(
            long obraId,
            org.springframework.web.multipart.MultipartFile archivo,
            String descripcion,
            Long avanceId,
            boolean visible,
            Perfil p) {
        db.uno("select id from obras where id=?", obraId);
        if (avanceId != null)
            db.uno(
                    "select a.id from avances a join cronogramas c on c.id=a.actividad_id where"
                            + " a.id=? and c.obra_id=?",
                    avanceId,
                    obraId);
        String tipo;
        byte[] contenido;
        try (var flujo = archivo.getInputStream();
                var entrada = javax.imageio.ImageIO.createImageInputStream(flujo);
                var salida = new java.io.ByteArrayOutputStream()) {
            var lectores = javax.imageio.ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) throw new ResponseStatusException(UNSUPPORTED_MEDIA_TYPE);
            var lector = lectores.next();
            try {
                lector.setInput(entrada);
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "png").contains(formato)
                        || !("image/" + formato).equals(archivo.getContentType()))
                    throw new ResponseStatusException(UNSUPPORTED_MEDIA_TYPE, "Usa JPEG o PNG");
                if ((long) lector.getWidth(0) * lector.getHeight(0) > 16000000L)
                    throw new ResponseStatusException(BAD_REQUEST, "Imagen demasiado grande");
                tipo = "image/" + formato;
                javax.imageio.ImageIO.write(lector.read(0), formato, salida);
                contenido = salida.toByteArray();
                if (contenido.length > 5242880)
                    throw new ResponseStatusException(BAD_REQUEST, "Imagen superior a 5 MB");
            } finally {
                lector.dispose();
            }
        } catch (java.io.IOException e) {
            throw new ResponseStatusException(BAD_REQUEST, "Imagen inválida");
        }
        String ruta = "obras/" + obraId + "/" + UUID.randomUUID();
        long id =
                db.insertar(
                        "insert into"
                            + " evidencias(obra_id,avance_id,descripcion,responsable,ruta,tipo,visible)"
                            + " values(?,?,?,?,?,?,?)",
                        obraId,
                        avanceId,
                        descripcion,
                        p.uid(),
                        ruta,
                        tipo,
                        visible);
        if (visible) avisos.emitir(obraId, "Nueva evidencia " + id, "PROPIETARIO", null);
        if (bucket.isBlank()) {
            db.cambiar("update evidencias set contenido=? where id=?", contenido, id);
            return Map.of("id", id);
        }
        var blob = almacen().create(ruta, contenido, tipo);
        org.springframework.transaction.support.TransactionSynchronizationManager
                .registerSynchronization(
                        new org.springframework.transaction.support.TransactionSynchronization() {
                            @Override
                            public void afterCompletion(int status) {
                                if (status == STATUS_ROLLED_BACK) blob.delete();
                            }
                        });
        return Map.of("id", id);
    }

    void ocultar(long obraId, long id) {
        if (db.cambiar(
                        "update evidencias set activo=false where obra_id=? and id=? and activo",
                        obraId,
                        id)
                == 0) throw new ResponseStatusException(NOT_FOUND);
    }
}
