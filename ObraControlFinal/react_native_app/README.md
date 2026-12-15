# ObraControl en React Native

El cliente Android permite ingresar con jefatura, seleccionar obra, consultar materiales y kardex, y registrar salidas con partida y zona. Comparte la API de Spring Boot y PostgreSQL con Flutter.

## Ejecutar localmente

Con ObraControlService iniciado en el puerto 8080 y el emulador Android en ejecución, desde esta carpeta:

```powershell
npm ci
npx expo start --go --android --localhost
```

El emulador consulta la API de la laptop en `http://10.0.2.2:8080/api`. Si Android pide acceso a la red local, concédelo para la prueba. Inicia sesión con tus credenciales de jefatura. El JWT se guarda en memoria.

Abre la misma obra en Flutter. En React Native elige un material, pulsa **Registrar salida**, indica cantidad, partida y zona y guarda. Al pulsar **Actualizar** en Flutter se consulta el nuevo saldo.

`npm run typecheck` comprueba TypeScript. Para generar el proyecto Android nativo usa `npx expo prebuild --platform android`. Para otro servidor configura `EXPO_PUBLIC_API_URL` con su URL completa, incluida la terminación `/api`, antes de arrancar Expo o compilar.
