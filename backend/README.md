# ObraControl Service

API compartida para Android, Flutter y React Native. El acceso móvil usa Firebase y los permisos se consultan en PostgreSQL. Las instrucciones de jefatura son solo para compatibilidad en desarrollo.

[Contrato móvil](CONTRATO_API.md) · [Verificación](ESTADO_BACKEND.md) · [Despliegue](GUIA_DESPLIEGUE_RENDER.md) · [Modelo](MODELO.md)


API del almacén de ObraControl. Java 21, Spring Boot, Gradle y PostgreSQL. La app de Flutter consume JSON mediante HTTP.

## Ejecutar en este PC

1. Desde la raíz del proyecto, ejecuta en PowerShell `./scripts/iniciar-postgres.ps1`. La instancia asignada a este proyecto escucha en `127.0.0.1:55432`. Su base se llama `obracontrol`.
2. En IntelliJ abre el proyecto con JDK 21 y ejecuta `ObracontrolserviceApplication` con el directorio de trabajo en la raíz del proyecto. También puedes ejecutar `./gradlew.bat bootRun`. Usa una sola instancia en el puerto 8080.
3. Abre Flutter e inicia sesión. En este equipo el usuario es `jefatura` y la contraseña de la API está en la propiedad `OBRA_API_PASSWORD` de `data/private/conexion.properties`. Ese archivo tiene acceso restringido y está excluido de Git.

El perfil predeterminado es `postgres`. Para otro servidor crea una base vacía y configura `DB_URL` (URL JDBC), `DB_USERNAME`, `DB_PASSWORD`, `OBRA_API_PASSWORD` y `OBRA_JWT_SECRET` en la ejecución. El rol debe poder crear tablas en el esquema. Flyway aplica las migraciones de `src/main/resources/db/migration` al iniciar. El perfil `local` sigue disponible con H2 si se selecciona expresamente. Los datos locales de Android o H2 son independientes de esta base.

## Autenticación para Flutter

En este PC la URL base es `http://localhost:8080/api`. Desde un emulador Android estándar se usa `http://10.0.2.2:8080/api`. Para un teléfono por USB con depuración autorizada, `adb reverse tcp:8080 tcp:8080` permite usar `http://127.0.0.1:8080/api` en el teléfono. HTTP local está previsto para desarrollo. Usa HTTPS y una dirección de despliegue propia al publicar.

Envía `POST /api/auth/login` con `Content-Type: application/json` y los campos `usuario` y `password`. El usuario configurado es `jefatura`. Una respuesta 200 contiene `token`, `tipo` (Bearer), `usuario` y `expiresIn` (segundos). Flutter guarda el token en memoria y envía `Authorization: Bearer <token>` en las demás peticiones. Una respuesta 401 exige volver a iniciar sesión. La API obtiene el responsable de cada movimiento del token validado.

La firma HS256 usa `OBRA_JWT_SECRET`, una clave aleatoria en Base64 de 32 bytes como mínimo, privada del backend e independiente por entorno. El valor local está en `data/private/conexion.properties`. El token caduca en una hora por defecto (`obra.jwt.vigencia`). Cerrar sesión en Flutter descarta su copia del token.

## Endpoints

Todas las rutas siguientes parten de `/api`. Los identificadores son enteros generados por el servidor.

| Método | Ruta | Resultado |
| --- | --- | --- |
| GET / POST | `/obras` | Listar o crear una obra |
| GET / PUT | `/obras/{obraId}` | Consultar o actualizar nombre y dirección |
| GET / POST | `/obras/{obraId}/materiales` | Listar o crear un material |
| GET / PUT | `/obras/{obraId}/materiales/{id}` | Consultar o actualizar la ficha del material |
| GET / POST | `/obras/{obraId}/movimientos` | Consultar el kardex o registrar un movimiento |
| GET | `/obras/{obraId}/movimientos?materialId={id}` | Filtrar el kardex por material |
| GET | `/obras/{obraId}/movimientos/{id}` | Ver un movimiento y sus saldos |
| POST | `/auth/login` | Autenticar a jefatura y obtener el JWT |

### Crear obra y material

```json
{"nombre":"Residencial Los Algarrobos","direccion":"Santa Victoria, Chiclayo"}
```

```json
{"codigo":"CEM-001","nombre":"Cemento Portland Tipo I","unidad":"bolsas","ubicacion":"Depósito A","costoUnitario":29.50,"stockMinimo":20,"stockObjetivo":80}
```

El material nace con saldo cero. Registra su saldo de apertura como ingreso. El código es único por obra. El costo está en soles y la unidad se mantiene una vez que hay movimientos. Los PUT reciben la ficha completa. La única vía para cambiar existencias es el kardex.

### Registrar un movimiento

```json
{"solicitudId":"900bfac1-5445-4edb-95ec-e96916ab34e2","materialId":1,"tipo":"INGRESO","cantidad":50,"observacion":"Ingreso por guía de remisión"}
```

```json
{"solicitudId":"2fefbf79-b370-4437-bd57-44de575f408d","materialId":1,"tipo":"SALIDA","cantidad":12,"partida":"Asentado de muros","zona":"Bloque A · primer piso"}
```

Genera un UUID por operación y conserva el mismo `solicitudId` cuando Flutter reintente esa operación sobre ese material. Un registro nuevo devuelve **201** y `Location`. Un reintento idéntico devuelve **200** y el mismo movimiento. Si cambia el contenido bajo el mismo identificador, se devuelve **409**.

| Tipo | Datos específicos | Efecto |
| --- | --- | --- |
| INGRESO | Cantidad positiva | Suma existencias |
| SALIDA | Cantidad positiva, partida y zona | Descuenta si hay saldo |
| MERMA | Cantidad positiva y motivo en observacion | Descuenta y registra la causa |
| DEVOLUCION | Cantidad positiva y salidaId | Suma hasta el pendiente de la salida. Hereda partida, zona y costo |
| CONTEO | Cantidad física total y saldoEsperado | Ajusta al total contado. Exige observación si hay diferencia y rechaza un saldo desactualizado |

Cada movimiento devuelve `saldoAnterior`, `saldoPosterior`, `costoUnitario`, fecha y usuario autenticado. Admite cantidades con hasta tres decimales y precios con dos. El registro y la actualización del stock se confirman en una única transacción. Los movimientos son históricos.

### Respuestas de error

**400** indica datos inválidos, **401** requiere credenciales, **403** indica acceso denegado, **404** indica un recurso inexistente en la obra y **409** indica un conflicto de inventario. Para los errores de negocio, muestra el campo JSON `detail`.

## Verificación

`./gradlew.bat build` compila, prueba y empaqueta. Para probar contra PostgreSQL en otra instancia de la API, usa la base de pruebas `obracontrol_pruebas`, `DB_URL=jdbc:postgresql://127.0.0.1:55432/obracontrol_pruebas` y `SERVER_PORT=18181`. El script `scripts/probar-api.py` crea registros en la API indicada. Ejecútalo con Python 3 y las variables `OBRA_TEST_URL=http://127.0.0.1:18181` y `OBRA_TEST_PASSWORD` configuradas para esa instancia.
## Perfiles y catálogos por obra

Los clientes con Firebase envían el ID token como Bearer. GET /api/auth/me devuelve uid, correo, rol y obras. El inicio de sesión local de jefatura sigue disponible durante la transición.

El administrador consulta GET /api/usuarios y asigna o retira usuarios mediante PUT o DELETE /api/obras/{obraId}/asignaciones/{uid}.

Las rutas /api/obras/{obraId}/partidas, /zonas, /categorias y /proveedores usan el mismo formato bajo la obra seleccionada.

- GET lista los registros activos. Con ?incluirInactivos=true devuelve también los archivados.
- POST crea un registro con {"nombre":"Cimentación"}. Devuelve id, obraId, nombre y activo.
- PUT /{id} actualiza el nombre con el mismo formato.
- PUT /{id}/activo?activo=false archiva el registro. Usa true para reactivarlo.
- Un nombre repetido en el mismo catálogo y obra devuelve 409.

El administrador gestiona los cuatro catálogos. El almacenero consulta los catálogos de obras asignadas. El propietario puede consultar partidas, zonas y categorías de su obra. Los movimientos conservan la descripción histórica de partida y zona.
