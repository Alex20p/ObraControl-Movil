# ObraControl

Cliente Flutter de ObraControlService para Android, Windows y web. Jefatura consulta el almacén de cada obra y registra ingresos, salidas, devoluciones, mermas y conteos físicos. La API conserva el inventario en PostgreSQL.

## Ejecutar

Arranca PostgreSQL y ObraControlService en el puerto 8080. Desde esta carpeta ejecuta `flutter pub get` y elige la plataforma.

| Plataforma | Comando | Conexión con la API |
| --- | --- | --- |
| Web | `flutter run -d chrome` | Abre localhost en el puerto 8765. El proxy de Flutter reenvía /api al backend local |
| Windows | `flutter run -d windows` | 127.0.0.1 en el puerto 8080 |
| Emulador Android | `flutter run -d emulator-5554` | 10.0.2.2 en el puerto 8080 |
| Android físico por USB | `adb reverse tcp:8080 tcp:8080` y luego `flutter run -d ID --dart-define=API_BASE_URL=http://127.0.0.1:8080/api` | Usa el identificador mostrado por `flutter devices` |

Ingresa con el usuario de la API y su contraseña local. La sesión se conserva en memoria hasta cerrar sesión o reiniciar la app. Flutter obtiene un JWT con POST /api/auth/login y lo envía como Bearer en las consultas y registros. Al vencer el token, la siguiente operación pide iniciar sesión. En el navegador, /api usa el mismo origen. Para publicar la compilación web configura ese enrutamiento en el servidor que aloje los estáticos. Android admite HTTP local para el emulador y el túnel USB. Para otro servidor usa una URL HTTPS con `--dart-define=API_BASE_URL=https://tu-servidor/api`.

## Recorrido

Elige la obra en **Mis obras**. Pulsa **Stock bajo** para revisar los materiales en el mínimo o por debajo. Desde **Materiales**, abre **Ver kardex** en una ficha para consultar sus movimientos. Al expandir una fila aparecen los saldos anterior y posterior, fecha, responsable y destino cuando corresponde.

**Nueva obra**, **Nuevo material** y **Registrar movimiento** guardan los cambios en la API. El material empieza con saldo cero. Una salida requiere partida y zona, una merma requiere motivo y una devolución recupera existencias de una salida anterior. Un conteo usa el saldo consultado como referencia.

## Verificar y compilar

```powershell
flutter analyze
flutter test
flutter build web --release --no-web-resources-cdn
flutter build windows --release
flutter build apk --debug
```
