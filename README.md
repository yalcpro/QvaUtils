# QvaUtils

App Android personal (Kotlin + Jetpack Compose) para consultas y operaciones USSD de Cubacel.

## Descargar el APK
Cada push a `main` compila el APK con GitHub Actions y lo publica en **Releases → latest** (`QvaUtils.apk`).

## Compilar localmente
Abre el proyecto en Android Studio, o `gradle assembleDebug` (Gradle 9.3+).

Firma de release opcional: variables `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`.

## Widgets
- **Saldo 4x1:** saldo, datos y voz de la SIM activa.
- **Operación 1x1:** ejecuta la operación que elijas (consulta, tarifa o paquete). Las que cuestan saldo piden confirmación.
- **Datos móviles 1x1 / Modo avión 1x1:** abren el panel del sistema. Android no permite que una app normal los encienda o apague directamente.

Se añaden desde **Ajustes → Añadir widgets** o desde el menú de widgets del launcher.

## Transferencias de saldo
- Se marcan con el marcador del sistema, así la respuesta y las preguntas del operador (por ejemplo, el monto) las muestra el teléfono tal cual.
- El destino se puede elegir de los contactos (se quita el prefijo +53 y se usan solo los 8 dígitos).
- **Ajustes → Seguridad:** exigir huella, rostro o contraseña del dispositivo para transferir (desactivado por defecto). Al activarla se puede guardar la clave de transferencia, cifrada en el dispositivo; al desactivarla se borra.
