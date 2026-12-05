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

## Accesibilidad y herramientas
- **Ajustes → Accesibilidad:** bloquear la app en vertical (apagado por defecto), ignorar el tamaño de letra del sistema, y escalar por separado la letra y los elementos de la app.
- **Herramientas:** llamadas normales, con `*99` (cobro revertido a otro móvil nacional), privadas (`#31#`) y de emergencia (104 ambulancia, 105 bomberos, 106 policía).

## Firma del APK
El repo incluye `debug.keystore` (alias `androiddebugkey`, contraseña `android`). Todos los APK compilados se firman con esa misma llave, así cada versión se instala como actualización de la anterior. Si Android dice que hay un conflicto con el paquete instalado, es que la versión instalada se firmó con otra llave: desinstálala una sola vez.

## Medidor de velocidad (v1.8)
Ajustes → Medidor de velocidad (apagado por defecto). Muestra un botón flotante con la velocidad de los datos móviles.
- Requiere el permiso «Mostrar sobre otras apps» y usa un servicio en primer plano con notificación mínima (sin botón; se apaga desde Ajustes).
- Se quita 5 s después de apagar los datos móviles y reaparece al volver a conectarse.
- Siempre visible mientras haya datos móviles (sin rango mínimo de velocidad).
- Arrástralo hasta la zona inferior central para quitarlo (vuelve en la próxima conexión de datos).

## Nauta (v1.9)
QvaNauta quedó integrada: Herramientas → Nauta (cuentas Wi-Fi, conectar, cerrar sesión, tiempo transcurrido y restante) y Ajustes → Nauta (botón flotante: transcurrido, restante, salir, medidor Wi-Fi; widgets de cuenta 3x1/4x1 y de tiempo restante).
- Las cuentas se guardan cifradas con el Android Keystore (sin dependencias extra).
- Los endpoints del portal (`secure.etecsa.net:8443`) están sin verificar en una red NAUTA real.
- Tras 15 s sin Wi-Fi la sesión se detiene; si falla el cierre, el contador se detiene a los 3 s.

## v1.9.1
- Medidores de velocidad (datos móviles y Wi-Fi/Nauta) juntos en Ajustes; sin rango mínimo.
- Widgets de Nauta junto al resto en «Añadir widgets»; sin tamaños en los nombres.
- Widgets 1x1: cuadro visible de 56 dp, como un icono del launcher.
- Nauta: botón de volver, ver/ocultar contraseña, sin autocorrección, espacios recortados, autenticación opcional para editar cuentas (Seguridad).
- Tema: Predeterminado del dispositivo / Claro / Oscuro (al final de Ajustes).

## v1.9.2
- Tema con tarjetas (Dispositivo / Claro / Oscuro); los widgets siguen el tema (en «Dispositivo», el del sistema).
- Tipo de letra en Accesibilidad: Predeterminada, Poppins, Nunito, Outfit y Lora (incluidas en el APK, sin internet).
- Clave de transferencia independiente por SIM (la SIM 1 conserva la clave anterior).
- Medidor flotante de Wi-Fi para cualquier red (independiente del de datos móviles y de Nauta).
- Al abrir la app con una sesión Nauta activa, abre directamente en Herramientas → Nauta; tocar «Desconectado» abre los ajustes de Wi-Fi.
- Widgets nuevos: llamada directa / *99 / privada (1x1) y llamadas de emergencia (3x1). Menú de widgets numerado 1–7.
- CI: se publica el APK release optimizado (R8) como `QvaUtils.apk` y el debug como `QvaUtils-debug.apk`.
