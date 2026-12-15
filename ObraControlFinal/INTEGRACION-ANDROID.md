# ObraControl para Android

Hay tres paquetes instalables. El proyecto Obras contiene la aplicación Kotlin y los componentes Compose compartidos. ObraControlFinal contiene los clientes Flutter y React Native para Android. Conserva ambas carpetas en el mismo directorio.

## Qué ejecuta cada paquete

- Android nativo ejecuta la interfaz Compose completa.
- Flutter ejecuta el selector, la portada por rol, las secciones, la navegación principal y el historial con filtros en Dart. El punto de entrada de Android está en lib/main.dart y la interfaz en lib/panel.dart.
- React Native implementa esas mismas pantallas en TypeScript con componentes React Native. El punto de entrada está en index.ts y la interfaz en src/Panel.tsx.
- Los dos clientes híbridos llaman a PortalActivity en el módulo obra_android por MethodChannel o NativeModules. Comparten el acceso de Firebase, la elección de empresa, la seguridad del perfil, las operaciones de inventario, los formularios de gestión, las consultas y los reportes. El módulo valida la sesión y realiza las llamadas a Render. Las contraseñas y los tokens de Firebase permanecen en la capa nativa. El servidor controla el permiso de cada solicitud.
- Las implementaciones anteriores de escritorio o web quedan fuera del recorrido Android. Los tres APK tienen almacenamiento y sesión independientes.

## Compilación en Windows

Usa Android SDK 37, el JDK de Android Studio y los paquetes definidos en pubspec.lock y package-lock.json. Configura Firebase para los tres identificadores y registra los certificados que se usarán para Google. El acceso de Google depende del certificado con que se firma cada APK.

1. Desde Obras ejecuta `./gradlew.bat :app:testDebugUnitTest :app:assembleCurso :obra_android:publish --no-configuration-cache`. La publicación genera un repositorio Maven local dentro de ObraControlFinal. Repite este paso después de cambiar las pantallas compartidas.
2. Desde ObraControlFinal ejecuta `python generar_panel.py` solo al cambiar el menú o las ilustraciones. El generador necesita Pillow y las fuentes Material del SDK de Flutter. Los recursos ya generados están en los dos clientes.
3. Dentro de flutter_app ejecuta `flutter pub get`, `flutter test` y `flutter build apk --release --target-platform android-arm64,android-x64`.
4. En react_native_app ejecuta `npm ci` y `npx tsc --noEmit`. Desde android ejecuta `./gradlew.bat :app:assembleRelease "-PreactNativeArchitectures=arm64-v8a,x86_64" --max-workers=1 "-Pkotlin.compiler.execution.strategy=in-process"` con NODE_ENV en production.

## Comprobación para clase

Abre cada aplicación e inicia sesión. Selecciona la misma obra y comprueba el nombre de la constructora, el rol y los accesos. Abre Mi perfil, comprueba el tema y vuelve. En el almacén, selecciona Historial y compara el último saldo en los clientes con permiso. Para comparar escrituras, usa una obra separada con cantidades de verificación. Las pruebas de lectura conservan los saldos existentes.

La firma de estas compilaciones es de desarrollo. Antes de distribuir el código, excluye archivos privados, claves de servicio, respaldos, credenciales y carpetas generadas.
