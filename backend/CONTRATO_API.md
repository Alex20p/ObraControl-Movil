# ObraControl para Android, Flutter y React Native

## Conexión

Usa http://10.0.2.2:8080/api en el emulador Android, http://127.0.0.1:8080/api en el PC o tras ejecutar adb reverse tcp:8080 tcp:8080. Reserva HTTP para desarrollo. En producción usa HTTPS. Las rutas de la tabla incluyen /api y se agregan al origen, sin duplicar el prefijo.

Usa Firebase Authentication en el cliente, obtiene el ID token del usuario conectado y envía Authorization con el valor Bearer seguido de un espacio y el token. La API verifica el UID y el perfil activo. No envíes la contraseña de Google. En GET /api/auth/me espera un objeto como este.

~~~json
{"uid":"uid-ejemplo","correo":"persona@example.org","rol":"ALMACENERO","empresaId":1,"empresas":[{"id":1,"nombre":"Chiclayo","rol":"ALMACENERO"}],"obras":[{"id":1,"nombre":"Residencial","direccion":"Chiclayo","estado":"EN_EJECUCION"}]}
~~~

## Selección de constructora

Al entrar con Google o contraseña y el correo verificado, GET /api/auth/me aplica las invitaciones vigentes para ese correo. Devuelve las empresas activas del usuario y las obras visibles en la empresa seleccionada. Sin cabecera se selecciona la primera empresa activa por ID para mantener la compatibilidad con el cliente anterior. Si hay varias, muestra un selector y vuelve a pedir el perfil con X-Empresa-Id. Envía esa cabecera en todas las consultas y escrituras posteriores. Un valor inválido devuelve 400 y una empresa sin acceso devuelve 403.

Al cambiar de empresa, descarta la obra seleccionada y los datos en memoria de la anterior. Separa la caché por cuenta y empresa. Si pierdes el acceso, vuelve a consultar el perfil sin cabecera y permite elegir otra empresa.

Los roles válidos en producción son ADMINISTRADOR, ALMACENERO y PROPIETARIO. Las obras incluyen también codigo, descripcion, ubicacion, ingenieroUid, fechaInicio, fechaFinEstimada y fechaFinReal, que pueden ser nulos. La consulta de asignaciones devuelve los usuarios vinculados y el presupuesto se obtiene en su propia ruta. Un usuario de Firebase sin perfil recibe 403. El ingeniero vincula cuentas existentes mediante POST /api/usuarios. Si el correo no está verificado, confirma el UID en Firebase y envíalo en uidConfirmado. Cambiar el rol retira las asignaciones previas de esa constructora. La baja bloquea el acceso a esa empresa y conserva la identidad en Firebase. Un administrador no puede desactivarse ni cambiar su propio rol.

Usa Content-Type application/json salvo archivos. Para números decimales envía valores numéricos con punto. Las cantidades admiten tres decimales y los precios dos. Las fechas usan AAAA-MM-DD. Los instantes con zona se presentan en America/Lima. Los IDs son enteros de 64 bits salvo uid y los UUID de operación.

## Inventario

Usa partidas, zonas, categorias o proveedores en el segmento {tipo} de catálogos. GET admite incluirInactivos=true. PUT /{id}/activo exige activo=true o false en la consulta. En materiales filtra por q, categoriaId, incluirInactivos y nivel AGOTADO, BAJO o DISPONIBLE. El alta deja saldo cero. Registra un INGRESO por la existencia inicial. Para editar un material envía la ficha completa con descripcion y categoriaId si se usan.

En /movimientos filtra por materialId, tipo, responsable, partida, zona, desde y hasta inclusivos. Con pagina=0&limite=50 se devuelve la primera página en orden descendente, máximo 500 por página. Sin ambos parámetros se mantiene la lista completa.

Para cada operación genera un UUID v4 nuevo en solicitudId. Conserva el UUID durante el reintento. Una SALIDA exige partida y zona. MERMA requiere observacion. DEVOLUCION requiere salidaId y hereda la partida y zona. CONTEO exige saldoEsperado, la cantidad física total y una explicación si hay diferencia. Solo el ingeniero puede confirmar conteos. Un movimiento nuevo responde 201 y un reintento idéntico 200.

~~~json
{"id":15,"materialId":1,"solicitudId":"2fefbf79-b370-4437-bd57-44de575f408d","tipo":"SALIDA","cantidad":2,"saldoAnterior":12,"saldoPosterior":10,"costoUnitario":29.5,"partida":"Cimentación","zona":"A","observacion":"","salidaId":null,"registradoPor":"uid-ejemplo","fecha":"2026-12-14T15:30:00-05:00"}
~~~

Una solicitud admite hasta 100 materiales distintos. Se atiende una línea por llamada usando un UUID por entrega. El detalle devuelve codigo, estado, detalles con materialId, cantidad, atendida y pendiente, y entregas con operacion, movimientoId y materialId. La entrega genera la salida en el servidor. El cliente debe recargar el kardex sin enviar una segunda salida. Cancelar una solicitud parcial conserva las salidas anteriores. Los estados son PENDIENTE, PARCIAL, ATENDIDA, RECHAZADA y CANCELADA.

## Seguimiento

POST o PUT /presupuesto establece el total actualizado en PEN y conserva el inicial. PUT /presupuesto/detalles distribuye un monto por partida. Los gastos registrados alimentan el avance financiero. Una salida de almacén no genera otro gasto. El resumen incluye inicial, actualizado, gastado, saldo, avanceFinanciero, porCategoria y porPartida. Sin presupuesto, el saldo y porcentaje son nulos.

POST /cronograma agrega una actividad. Sus pesos deben sumar exactamente 100 antes del primer avance. POST /avances registra el porcentaje acumulado creciente de la actividad. El plan programado usa días calendario inclusivos y distribución lineal. El resumen pondera cada porcentaje por el peso de la actividad.

~~~json
{"pesoTotal":100,"planCompleto":true,"avanceFisico":40,"programado":50,"desviacion":-10}
~~~

GET /dashboard incluye totalObras, activas y obras con un panel por obra. Los clientes deben tratar como opcionales los bloques inventario, solicitudesPendientes, movimientosHoy, ultimosMovimientos, finanzas, avance, actividades, evidencias, consultasPendientes y alertas según el rol.

## Archivos, consultas y avisos

Envía evidencias por multipart/form-data con archivo JPEG o PNG de hasta 5 MB y 16 megapíxeles, descripcion, avanceId opcional y visible=false por defecto. El alta responde con id. Descarga los bytes con el token en GET /evidencias/{id}. La baja es lógica. El propietario ve solo fotos publicadas. Una consulta solo es visible para su autor y el ingeniero. El detalle incluye respuestas. Para cerrar usa estado CERRADA.

Envía el token de dispositivo FCM en POST /dispositivos después del login y al renovarlo. Conserva el id devuelto para DELETE al cerrar sesión. El token FCM es distinto del ID token de Firebase. El envío incluye obraId y notificacionId como texto. Usa GET /notificaciones/pendientes para obtener la lista sin leer y PATCH para confirmar lectura. Las notificaciones se guardan aun sin dispositivo asociado.

En reportes el segmento {tipo} admite INVENTARIO, KARDEX, INGRESOS, SALIDAS, MERMAS, DEVOLUCIONES, SOLICITUDES, VALORIZACION, PRESUPUESTO, GASTOS, AVANCES y RESUMEN. Usa formato=pdf o formato=xlsx y Accept */*. Aplica desde, hasta, materialId o partida cuando la columna exista. El propietario queda excluido de SOLICITUDES y el almacenero de VALORIZACION, PRESUPUESTO, GASTOS y AVANCES.

## Respuestas y herramientas

Las listas devuelven arreglos JSON. Una alta normalmente responde 201, la lectura 200 y un 204 se procesa sin cuerpo. En 400 revisa la entrada. En 401 renueva el token una vez. En 403 bloquea la operación. Un 404 señala una referencia inexistente y 409 un conflicto. Muestra detail cuando esté disponible. Algunos rechazos de seguridad no incluyen cuerpo. En 503 revisa la configuración externa. Reintenta lecturas de forma controlada y preserva los UUID de los movimientos.

~~~json
{"status":409,"detail":"Stock insuficiente."}
~~~

En el equipo local abre http://localhost:8080/swagger-ui/index.html o importa ObraControl.postman_collection.json. Define token, uid y operacion solo en tu entorno local. Los ejemplos de escritura modifican datos. Dirige Postman a una base de pruebas. Para actualizar el contrato tras cambiar rutas ejecuta python scripts/documentar.py con la API local levantada. Consulta openapi.json para tipos, parámetros y restricciones.

## Dar acceso al equipo

El administrador envía POST /api/obras/{obraId}/invitaciones con correo y rolInvitado (ALMACENERO o PROPIETARIO). Puede incluir nombre, apellido, telefono y obras, una lista de IDs de obras adicionales de la misma empresa. El acceso vence a los siete días. POST /api/obras/{obraId}/invitaciones/{id}/reenviar renueva el plazo con un minuto de espera entre intentos.

La aplicación consulta la lista después de guardar. ENVIADO indica aceptación por Resend, CREAR_CLAVE pide a Android solicitar el enlace de Firebase para cuentas nuevas, SIN_CONFIGURAR indica acceso sin aviso y ERROR permite reintentar. El enlace nunca se entrega al administrador.

GET /api/auth/me verifica el correo del token y vincula el UID a la empresa y a las obras en una transacción. El usuario entra mediante Google o contraseña. El primer administrador de cada empresa requiere el alta previa y Google verificado. Las cuentas existentes mantienen su acceso por UID.

Para cuentas existentes, abre Usuarios y usa Asignar a esta obra. En Equipo asignado puedes retirar una obra. En Usuarios puedes desactivar la cuenta. Una autorización pendiente no sustituye un perfil existente ni concede permisos de administrador.

## Rutas del servidor

I identifica al ingeniero administrador, A al almacenero y P al propietario. El acceso de A y P requiere asignación en la obra.

| Método | Ruta | Rol | Cuerpo | Éxito |
|---|---|---|---|---|
| GET | /api/auditoria | I | — | 200 |
| POST | /api/auth/login | Solo desarrollo | Credenciales | 200 |
| GET | /api/auth/me | I, A, P | — | 200 |
| GET | /api/dashboard | I, A, P | — | 200 |
| POST | /api/dispositivos | I, A, P | Dispositivo | 200 |
| DELETE | /api/dispositivos/{id} | I, A, P | — | 204 |
| GET | /api/notificaciones | I, A, P | — | 200 |
| PATCH | /api/notificaciones/leer-todas | I, A, P | — | 204 |
| GET | /api/notificaciones/pendientes | I, A, P | — | 200 |
| PATCH | /api/notificaciones/{id}/leida | I, A, P | — | 204 |
| GET | /api/obras | I, A, P | — | 200 |
| POST | /api/obras | I | ObraDatos | 201 |
| GET | /api/obras/{id} | I, A, P | — | 200 |
| PUT | /api/obras/{id} | I | ObraDatos | 200 |
| PATCH | /api/obras/{id}/estado | I | Cambio | 200 |
| GET | /api/obras/{obraId}/asignaciones | I | — | 200 |
| PUT | /api/obras/{obraId}/asignaciones/{uid} | I | — | 204 |
| DELETE | /api/obras/{obraId}/asignaciones/{uid} | I | — | 204 |
| GET | /api/obras/{obraId}/avances | I, P | — | 200 |
| POST | /api/obras/{obraId}/avances | I | Avance | 201 |
| GET | /api/obras/{obraId}/consultas | I, P | — | 200 |
| POST | /api/obras/{obraId}/consultas | P | Consulta | 201 |
| GET | /api/obras/{obraId}/consultas/{id} | I, P | — | 200 |
| PATCH | /api/obras/{obraId}/consultas/{id}/estado | I, P | Cierre | 200 |
| POST | /api/obras/{obraId}/consultas/{id}/respuestas | I | Mensaje | 201 |
| GET | /api/obras/{obraId}/cronograma | I, P | — | 200 |
| POST | /api/obras/{obraId}/cronograma | I | Actividad | 201 |
| GET | /api/obras/{obraId}/dashboard | I, A, P | — | 200 |
| GET | /api/obras/{obraId}/evidencias | I, P | — | 200 |
| POST | /api/obras/{obraId}/evidencias | I | multipart | 201 |
| GET | /api/obras/{obraId}/evidencias/{id} | I, P | — | 200 |
| DELETE | /api/obras/{obraId}/evidencias/{id} | I | — | 204 |
| GET | /api/obras/{obraId}/gastos | I, P | — | 200 |
| POST | /api/obras/{obraId}/gastos | I | Gasto | 201 |
| GET | /api/obras/{obraId}/invitaciones | I | — | 200 |
| POST | /api/obras/{obraId}/invitaciones | I | Invitacion | 204 |
| DELETE | /api/obras/{obraId}/invitaciones/{id} | I | — | 204 |
| GET | /api/obras/{obraId}/materiales | I, A, P | — | 200 |
| POST | /api/obras/{obraId}/materiales | I | MaterialDatos | 201 |
| GET | /api/obras/{obraId}/materiales/{id} | I, A, P | — | 200 |
| PUT | /api/obras/{obraId}/materiales/{id} | I | MaterialDatos | 200 |
| PATCH | /api/obras/{obraId}/materiales/{id}/estado | I | EstadoMaterial | 200 |
| GET | /api/obras/{obraId}/movimientos | I, A, P | — | 200 |
| POST | /api/obras/{obraId}/movimientos | I, A salvo conteo | MovimientoDatos | 200,201 |
| GET | /api/obras/{obraId}/movimientos/{id} | I, A, P | — | 200 |
| GET | /api/obras/{obraId}/presupuesto | I, P | — | 200 |
| PUT | /api/obras/{obraId}/presupuesto | I | Monto | 200 |
| POST | /api/obras/{obraId}/presupuesto | I | Monto | 200 |
| GET | /api/obras/{obraId}/presupuesto/detalles | I, P | — | 200 |
| PUT | /api/obras/{obraId}/presupuesto/detalles | I | LineaPresupuesto | 200 |
| GET | /api/obras/{obraId}/reportes/{tipo} | Según informe | — | 200 |
| GET | /api/obras/{obraId}/resumen-avance | I, P | — | 200 |
| GET | /api/obras/{obraId}/resumen-financiero | I, P | — | 200 |
| GET | /api/obras/{obraId}/solicitudes | I, A | — | 200 |
| POST | /api/obras/{obraId}/solicitudes | I | Pedido | 201 |
| GET | /api/obras/{obraId}/solicitudes/{id} | I, A | — | 200 |
| POST | /api/obras/{obraId}/solicitudes/{id}/atender | I, A | Entrega | 200 |
| POST | /api/obras/{obraId}/solicitudes/{id}/cancelar | I | — | 200 |
| POST | /api/obras/{obraId}/solicitudes/{id}/rechazar | I, A | — | 200 |
| GET | /api/obras/{obraId}/{tipo} | I, A, P salvo proveedores | — | 200 |
| POST | /api/obras/{obraId}/{tipo} | I | Datos | 201 |
| GET | /api/obras/{obraId}/{tipo}/{id} | I, A, P salvo proveedores | — | 200 |
| PUT | /api/obras/{obraId}/{tipo}/{id} | I | Datos | 200 |
| PUT | /api/obras/{obraId}/{tipo}/{id}/activo | I | — | 200 |
| GET | /api/usuarios | I | — | 200 |
| POST | /api/usuarios | I | Alta | 201 |
| GET | /api/usuarios/{uid} | I | — | 200 |
| PUT | /api/usuarios/{uid} | I | RolUsuario | 200 |
| PATCH | /api/usuarios/{uid}/estado | I | EstadoUsuario | 200 |

## Ejemplos de entrada

Las variables entre llaves dobles se sustituyen en Postman. Los importes se expresan en soles.

### Invitacion

~~~json
{"correo": "correo@example.org", "rolInvitado": "ALMACENERO"}
~~~

### Monto

~~~json
{"monto": 10000}
~~~

### LineaPresupuesto

~~~json
{"partidaId": 1, "monto": 3000}
~~~

### RolUsuario

~~~json
{"rol": "ALMACENERO"}
~~~

### Datos

~~~json
{"nombre": "Cimentación"}
~~~

### MaterialDatos

~~~json
{"codigo": "CEM-001", "nombre": "Cemento", "unidad": "bolsas", "ubicacion": "Depósito", "costoUnitario": 29.5, "stockMinimo": 10, "stockObjetivo": 50}
~~~

### ObraDatos

~~~json
{"nombre": "Residencial", "direccion": "Chiclayo"}
~~~

### Alta

~~~json
{"correo": "usuario@example.org", "rol": "PROPIETARIO"}
~~~

### Pedido

~~~json
{"partida": "Cimentación", "zona": "A", "prioridad": "ALTA", "detalles": [{"materialId": 1, "cantidad": 4}]}
~~~

### Entrega

~~~json
{"solicitudId": "{{operacion}}", "materialId": 1, "cantidad": 2}
~~~

### MovimientoDatos

~~~json
{"solicitudId": "{{operacion}}", "tipo": "SALIDA", "materialId": 1, "cantidad": 2, "partida": "Cimentación", "zona": "A"}
~~~

### Gasto

~~~json
{"categoria": "MATERIALES", "monto": 295, "fecha": "2026-12-14", "proveedor": "Proveedor", "comprobante": "F001-143"}
~~~

### Actividad

~~~json
{"nombre": "Cimentación", "inicio": "2026-12-01", "fin": "2026-12-30", "responsable": "Ingeniero", "peso": 100}
~~~

### Consulta

~~~json
{"asunto": "Avance", "mensaje": "¿Cuándo termina la cimentación?"}
~~~

### Mensaje

~~~json
{"mensaje": "Esta semana"}
~~~

### Avance

~~~json
{"actividadId": 1, "porcentaje": 25}
~~~

### Dispositivo

~~~json
{"token": "{{fcm}}"}
~~~

### Credenciales

~~~json
{"usuario": "jefatura", "password": "{{claveLocal}}"}
~~~

### EstadoUsuario

~~~json
{"activo": false}
~~~

### EstadoMaterial

~~~json
{"activo": false}
~~~

### Cierre

~~~json
{"estado": "CERRADA"}
~~~

### Cambio

~~~json
{"estado": "EN_EJECUCION"}
~~~

## Datos personales

GET /api/auth/me incluye contacto con nombre, apellido y teléfono cuando se han registrado. PUT /api/auth/me acepta nombre y apellido obligatorios de hasta 100 caracteres y telefono opcional de 6 a 15 dígitos. Omite telefono para borrarlo. La sesión autenticada identifica al usuario y X-Empresa-Id selecciona la constructora. La actualización devuelve 204 y conserva el correo, rol y obras asignadas.

## Nombre de la constructora

PUT /api/empresa/nombre recibe un nombre de hasta 150 caracteres. Solo un administrador activo puede cambiar la empresa seleccionada con X-Empresa-Id. Devuelve 204. El nuevo nombre aparece para todo el equipo en la siguiente consulta a GET /api/auth/me. Los proyectos, direcciones y permisos se conservan.
