# Despliegue de ObraControl

La API y PostgreSQL son dos servicios. Las tres apps llaman al mismo servidor HTTPS. El despliegue sigue pendiente.

1. Comprueba el costo y la disponibilidad del plan antes de crear servicios. Usa PostgreSQL y un servicio web Docker en la misma región. Respalda la base existente antes de migrarla.
2. Publica solo el código del backend con el wrapper de Gradle. Excluye data, archivos de cuentas de servicio y secretos. El Dockerfile compila con Java 21 y arranca con el perfil prod.
3. Usa las variables de .env.example. Convierte los datos de conexión a JDBC conservando el nombre de la base. Usa sslmode=require en conexiones TLS y verify-full con la CA del servidor cuando esté disponible. No pongas la contraseña en la URL. PORT lo inyecta Render.
4. Carga firebase-admin.json como archivo secreto de Render, montado en /etc/secrets/firebase-admin.json. Configura GOOGLE_APPLICATION_CREDENTIALS con esa ruta y FIREBASE_PROJECT_ID con el proyecto que emitirá los tokens. Usa una cuenta con los permisos mínimos necesarios. En producción no configures el usuario ni el secreto de jefatura.
5. CORS_ORIGINS admite orígenes web separados por coma, sin rutas. OBRA_BUCKET es opcional y corresponde al nombre del bucket privado sin gs://. Requiere permisos de lectura y escritura. Sin bucket la carga devuelve 503. No actives facturación sin revisarla.
6. Usa /actuator/health como comprobación. Verifica que /api/obras sin token devuelva 401 y que el acceso heredado esté inhabilitado. Flyway crea tablas en una base nueva. No transfiere los datos locales.
7. Antes de publicar, detén las escrituras, respalda PostgreSQL con pg_dump y verifica la restauración en una base aislada. Ensaya allí la actualización. Flyway V4 vincula todos los datos anteriores a Chiclayo (empresa 1) y V5 limita códigos e invitaciones a cada empresa. No ejecutes la carga de demostración sobre producción. Compara obras, saldos, historial y asignaciones con el respaldo. Para volver a la versión anterior, restaura también el respaldo antes de reabrir las escrituras.
8. Prueba /api/auth/me y las restricciones de cada rol antes de cambiar la URL móvil. Sustituye la dirección local por https://NOMBRE.onrender.com/api/ en los tres clientes.

La primera versión de la cola FCM está pensada para una sola instancia. No compartas la base de pruebas ni ejecutes scripts de carga en producción.

## Primera cuenta de una constructora nueva

El operador valida el RUC y el correo Google del representante y ejecuta desde psql con la conexión administrativa configurada.

~~~sh
psql -v nombre="Constructora de ejemplo" -v ruc="20123456789" -v correo="representante@example.org" -f scripts/alta-empresa.sql
~~~

El alta solo crea una empresa nueva y reserva el primer acceso durante siete días. Avisa al representante por un canal acordado. Al iniciar con ese correo verificado de Google y consultar el perfil, obtiene el rol de administrador si la empresa sigue vacía. El script no envía correo. No lo uses para migrar Chiclayo. Su equipo conserva sus permisos anteriores. Si caduca el alta, verifica de nuevo al representante antes de renovar el vencimiento en altas_empresa.

## Invitaciones de equipo en Android 1.9

Flyway aplica V6 al iniciar. Habilita Google y correo con contraseña en Firebase Authentication. La cuenta de servicio necesita consultar y crear usuarios de Authentication y generar enlaces. Sin remitente, Android solicita el correo estándar de Firebase para crear la clave de una cuenta nueva. Una cuenta existente conserva su contraseña.

Para el aviso con nombre, empresa, rol y obras, configura RESEND_API_KEY y RESEND_FROM en Render con un remitente verificado en Resend. APK_DOWNLOAD_URL es opcional y admite un enlace HTTPS de drive.google.com. Reinicia el servicio después de configurar las variables. Comprueba con un destinatario autorizado la entrega y la creación de contraseña. Evita compartir claves, enlaces de acceso o contraseñas.
