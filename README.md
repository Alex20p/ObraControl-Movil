# ObraControl

Proyecto del Taller de Desarrollo de Aplicaciones Móviles. Los tres clientes Android consultan una API común para gestionar obras, materiales, gastos, avances, fotografías y consultas según los permisos de cada cuenta.

| Entrega | Código |
| --- | --- |
| Android nativo · Kotlin y Compose | [Obras](Obras) |
| Flutter · Dart | [flutter_app](ObraControlFinal/flutter_app) |
| React Native · TypeScript | [react_native_app](ObraControlFinal/react_native_app) |
| Backend · Spring Boot | [backend](backend) |
| PostgreSQL · script de instalación | [ObraControl.sql](base_de_datos/ObraControl.sql) |

## Compilación de las aplicaciones

Conserva la estructura de directorios al clonar. [obra_android](ObraControlFinal/obra_android) comparte las pantallas y servicios nativos con Flutter y React Native. Publica primero el módulo en el repositorio Maven local con Gradle desde Obras. Los comandos de compilación y pruebas están en la [guía de integración](ObraControlFinal/INTEGRACION-ANDROID.md).

Antes de compilar, configura Firebase para los identificadores de las tres aplicaciones y registra las huellas de los certificados de firma. Coloca el archivo google-services.json de cada cliente en su módulo correspondiente.

- Obras/app/
- ObraControlFinal/flutter_app/android/app/
- ObraControlFinal/react_native_app/android/app/

Completa CONFIGURAR_API_KEY_FIREBASE en lib/firebase_options.dart de Flutter y src/firebaseConfig.ts de React Native con las claves de cliente de cada plataforma. Si cambias de proyecto, regenera los identificadores y el cliente OAuth. Mantén los archivos de configuración personalizados fuera de los commits. Las compilaciones para el curso emplean firma de desarrollo.

## API y base de datos

Configura las variables del [backend](backend/README.md) a partir de [la plantilla](backend/.env.example). Las credenciales administrativas de Firebase se configuran exclusivamente en el servidor.

Para crear la base puedes iniciar el backend con Flyway sobre una base vacía o importar el script completo en otra base vacía con PostgreSQL 18 y psql. Usa solo uno de esos métodos para la instalación inicial.

```sh
createdb -U postgres obracontrol_curso
psql -X -U postgres -d obracontrol_curso -v ON_ERROR_STOP=1 -1 -f base_de_datos/ObraControl.sql
```

Usa el propietario de la base en lugar de postgres si corresponde. Configura la conexión de la API con ese usuario y la base creada. El script incluye las nueve migraciones aplicadas, la empresa inicial y el historial de Flyway. Se generó con una instancia local vacía y se verificó su restauración en una segunda base. No contiene registros operativos de Render.
