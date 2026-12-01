# ApunteScroll

App Android que convierte tus PDFs de estudio en un feed para scrollear, con el estilo de
Instagram y X. Cuando abres una de esas redes, ApunteScroll la tapa y te muestra tus apuntes.

- Extrae el texto de los PDFs; las páginas escaneadas pasan por OCR en el teléfono.
- Corta el texto en tarjetas cortas, organizadas por materia y sección.
- "Me gusta" = "ya lo sé": repaso espaciado, preguntas en el feed, racha y estadísticas.
- Tus apuntes quedan en el teléfono: sin cuentas ni servidor propio. (El OCR de Google, ML Kit,
  envía diagnósticos a Google; ver PLAN.md, sección 10.)

Estado: **F4 (repaso y preguntas)**, implementada; F0 a F2 están probadas en una Galaxy S23, y F3
y F4 esperan su prueba manual (ver "Probar la intercepción" y "Probar el repaso y las
preguntas"). De **P1 (publicación)** está hecha la parte local: R8 en el release, firma con la
clave de subida (sin la clave), licencias, "Acerca de", política de privacidad, apunte de ejemplo
y borradores para Play Console (ver "Publicar en Google Play"). Se crean materias, se importan
PDFs, se procesan en segundo plano (texto + OCR) y sus tarjetas se scrollean en Inicio en dos
estilos: Hilo (una tarjeta por publicación) y Carrusel (una sección por publicación, con historias
por materia), con "lo sé", preguntas, "repasar pronto", guardar y el hilo completo de cada sección.
El feed mezcla tarjetas nuevas con repasos (Leitner: vuelven a los 1, 3, 7, 16 y 35 días) y
preguntas, manuales o sacadas de las definiciones del apunte; cuando no queda nada, "Estás al día"
y el repaso libre. Con el servicio de accesibilidad activado (y su aviso aceptado), abrir Instagram
muestra el Carrusel de apuntes y abrir X, el Hilo; para entrar a la red se gana un pase leyendo
tarjetas (o respondiendo preguntas), o se elige "Solo recordatorio" o "Reemplazo total". Ver
[PLAN.md](PLAN.md).

---

## Compilar

### Requisitos

- **JDK 17**. En esta PC está en `%LOCALAPPDATA%\Android\jdk-17`.
- **Android SDK** con:
  - `platforms;android-37.1`: se compila contra la API 37.1 porque las versiones actuales de
    Compose y AndroidX lo exigen. La app igual **apunta a la API 36** (`targetSdk`), que es lo
    que pide Google Play.
  - `build-tools;36.1.0`
  - `platform-tools` (trae `adb`, para instalar en el teléfono)

  Sin Android Studio, se instalan con las
  [herramientas de línea de comandos](https://developer.android.com/studio#command-line-tools-only)
  (`sdkmanager`), con `JAVA_HOME` ya configurado (ver abajo). Primero se aceptan las licencias
  del SDK y después se instalan los paquetes:

  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" --licenses
  ```

  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-37.1" "build-tools;36.1.0" "platform-tools"
  ```
- Un archivo `local.properties` en la raíz (no va al repositorio) con la ruta del SDK, por
  ejemplo:

  ```properties
  sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk
  ```

No hace falta instalar Gradle ni Android Studio: el wrapper (`gradlew.bat`) descarga Gradle 9.9.2
la primera vez.

### Comandos (PowerShell, desde la raíz del repositorio)

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Android\jdk-17"
```

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleRelease
```

El APK queda en `app\build\outputs\apk\debug\app-debug.apk`. Para instalarlo en un teléfono
conectado por USB (con la depuración USB activada):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

Instalada así (no desde Google Play), el modelo de OCR se descarga la primera vez que se procesa
una página escaneada: esa vez el teléfono necesita internet. Mientras tanto el PDF queda "Leyendo
páginas" y el worker reintenta solo durante unos 18 minutos; si el modelo no llegó, el PDF queda
en error y **Reintentar** (en el menú del PDF) sigue desde la página donde había quedado.

### Versiones

| Pieza | Versión |
|---|---|
| Gradle | 9.9.2 |
| Android Gradle Plugin | 9.5.2 (con Kotlin incorporado: no se aplica `org.jetbrains.kotlin.android`) |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Compose BOM | 2026.11.01 |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 26 |

---

## Estructura

```
app/src/main/java/com/apuntescroll/
├── ApunteScrollApp.kt   Application y contenedor de dependencias
├── datos/               ajustes, repositorio y base de datos Room (bd/)
├── pdf/                 copia de PDFs, texto (PdfBox), OCR (ML Kit), worker de procesamiento, rearmado
├── dominio/             limpieza del texto, corte en tarjetas, repaso (Leitner) y preguntas automáticas (Kotlin puro, con pruebas)
├── feed/                orden y mezcla del feed, preguntas, publicaciones y lectura en foco (Kotlin puro, con pruebas)
├── intercepcion/        servicio de accesibilidad, detector, coordinador y pantalla interceptada
│   ├── reglas/          clasificación, reglas, freno, motor, pase y estados (Kotlin puro, con pruebas)
│   └── ui/              pantalla interceptada, aviso y consentimiento, tarjeta de Inicio, Ajustes > Redes
└── ui/                  MainActivity, navegación, biblioteca, feed, pantallas y tema
app/src/main/assets/     apunte de ejemplo (apunte-ejemplo.pdf) y licencias (licencias/)
app/src/debug/           manifiesto solo de debug (la red de prueba)
app/src/test/            pruebas locales (JUnit) de dominio/, feed/, intercepcion/, del rearmado (con
                         preguntas), del apunte de ejemplo, de los esquemas de la base y de las licencias
app/schemas/             esquemas de la base (Room), para las migraciones (va por la 3)
tools/apunte-ejemplo/    texto y generador del apunte de ejemplo (Python, sin librerías)
tools/licencias/         generador de la lista de licencias (Python, lee la caché de Gradle)
docs/                    política de privacidad (GitHub Pages) y borradores para Play Console (play/)
```

Si se cambia el armado de tarjetas (`dominio/`), hay que subir `ArmadorTarjetas.VERSION`: al
abrir la app, los PDFs ya procesados se rearman con el texto guardado y conservan el progreso de
las tarjetas que no cambiaron, y sus preguntas (PLAN.md, sección 3.4). Si se cambia el generador
de preguntas automáticas, se sube `GeneradorPreguntas.VERSION`: se regeneran las de todos los PDFs,
conservando el repaso de las que no cambiaron y sin revivir las borradas.

Cada cambio de la base lleva su versión y su migración (`BaseDeDatos`), y el esquema nuevo queda
en `app/schemas` al compilar. `EsquemaBaseTest` falla si una versión saca o cambia algo, o si
agrega una columna obligatoria sin valor por defecto.

`PoliticaIntercepcionTest` revisa el XML del servicio de accesibilidad, el manifiesto y el código
del servicio: si falla, antes de cambiarla hay que revisar el aviso, la declaración de Play
Console y el video (PLAN.md, sección 10).

---

## Probar la intercepción

### Preparación (PowerShell)

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Android\jdk-17"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell pm list packages | Select-String "calculator|instagram|twitter"
& $adb logcat -c
& $adb logcat -s Intercepcion:D ActivityTaskManager:I StrictMode:D
```

La última línea va en otra terminal: en debug, el log `Intercepcion` anota cada paquete que pasa
al frente y lo que decidió el motor (en release no se anota nada), y `StrictMode` anota cada
pantalla que Android no deja abrir desde segundo plano.

### El flujo normal

Inicio (o Ajustes > Redes) → "Ver cómo funciona" → el aviso → **Aceptar y activar**. Se abre
Accesibilidad de Android: en One UI, "Aplicaciones instaladas" → ApunteScroll → activar el
interruptor (Android muestra dos diálogos). Al volver, Ajustes > Redes dice "Funcionando". Para
apagarlo: Ajustes > Redes > "Apagar y retirar el permiso".

### Activar por adb (solo para pruebas repetidas)

Esto saltea el aviso, así que de paso prueba el estado "activado sin aviso" (la app abre el
aviso sola y, sin aceptarlo, el servicio no hace nada). La lista de servicios se **amplía**: si
se la reemplaza, se apaga el servicio del Bloqueador.

```powershell
$antes = (& $adb shell settings get secure enabled_accessibility_services).Trim()
$propio = "com.apuntescroll/com.apuntescroll.intercepcion.ServicioIntercepcion"
$nuevo = if ($antes -and $antes -ne "null") { "$($antes):$propio" } else { $propio }
& $adb shell settings put secure enabled_accessibility_services "$nuevo"
& $adb shell settings put secure accessibility_enabled 1
# Para volver como estaba:
& $adb shell settings put secure enabled_accessibility_services "$antes"
```

### Solo en debug

- **Red de prueba**: la calculadora de Samsung (`com.sec.android.app.popupcalculator`) y la de
  Google se interceptan con el estilo Hilo, para probar sin sesión en Instagram o en el
  emulador. Arrancan **apagadas**: se prenden en Ajustes > Redes.
- **Pase de 1 minuto**: en "Minutos que dura" aparece la opción 1, para probar el vencimiento.

### Comandos útiles

```powershell
& $adb shell dumpsys accessibility | Select-String apuntescroll -Context 0,6
& $adb shell dumpsys activity activities | Select-String "interceptado|instagram|twitter|Task\{"
& $adb shell dumpsys activity recents | Select-String apuntescroll
& $adb shell dumpsys package com.apuntescroll | Select-String "ADVANCED_PROTECTION"
& $adb shell monkey -p com.instagram.android -c android.intent.category.LAUNCHER 1
& $adb shell monkey -p com.twitter.android -c android.intent.category.LAUNCHER 1
& $adb logcat -d -s ActivityTaskManager:I | Select-String "Displayed com.apuntescroll"
& $adb logcat -d | Select-String "Background activity launch blocked|Abort background activity|BlockedBackgroundActivityLaunch"
& $adb shell dumpsys audio | Select-String "mode"
& $adb shell settings get global boot_count
& $adb shell input keyevent KEYCODE_SLEEP; & $adb shell input keyevent KEYCODE_WAKEUP
& $adb shell settings put system accelerometer_rotation 0; & $adb shell settings put system user_rotation 1
& $adb shell cmd uimode night yes
& $adb shell settings put system font_scale 2.0
$proc = (& $adb shell pidof com.apuntescroll).Trim(); & $adb shell run-as com.apuntescroll kill -9 $proc
& $adb shell am force-stop com.apuntescroll
& $adb reboot
```

(`dumpsys accessibility` muestra si el servicio está vinculado y sus capacidades: no tiene que
aparecer "retrieve window content". La tarea interceptada no tiene que aparecer en `recents`.
`ADVANCED_PROTECTION` tiene que decir `granted=true`. `$pid` es una variable reservada de
PowerShell: por eso `$proc`.)

**Versión release** (escenario 37): se instala como dice "Probar el release" (más abajo) y se
mira `& $adb logcat -s Intercepcion:D`.

### Escenarios

Anotar el resultado de cada uno en PLAN.md, sección 14.

| # | Escenario | Se espera |
|---|---|---|
| 1 | Consentimiento completo: tarjeta de Inicio → aviso → "Aceptar y activar" → One UI → activar → volver | Anotar el camino exacto en One UI 8.5, si resalta el servicio y las palabras de los dos diálogos de Android (para `aviso_android`). El estado pasa a "Funcionando". |
| 2 | "Ahora no", la flecha y el gesto atrás sobre el aviso; 3 rechazos | No se guarda el consentimiento. La tarjeta se oculta y, con 3 rechazos, deja de ofrecerse; queda el acceso "Mostrar mis apuntes al abrir Instagram o X" en Inicio y la sección de Ajustes. |
| 3 | Activado por adb sin consentimiento → abrir la app | El aviso se abre solo, una vez. Instagram no intercepta. "Ahora no" → `dumpsys accessibility` muestra el servicio apagado. |
| 4 | Instalación nueva sin PDFs | La tarjeta del aviso se ve arriba del estado vacío de Inicio. |
| 5 | Instagram desde el launcher, Recientes, una notificación y un enlace de instagram.com en WhatsApp | Carrusel en menos de 1 s ("Displayed"), sin destello ni "blocked". `affinity=com.apuntescroll.interceptado`, fuera de Recientes. |
| 6 | X con un video en curso | Hilo y "Abriste X". X no pasa a PiP. |
| 7 | Atrás, ✕ y "Volver al inicio" | Siempre el launcher. Atrás dentro del hilo vuelve al feed. |
| 8 | Inicio o Recientes con el feed abierto y volver a Instagram | El feed se cerró. Al volver a Instagram, intercepta de nuevo. |
| 9 | Pase con N=5 y M=1 (debug): pasar el dedo rápido, leer unos 5 s, "Lo sé" después de 1,5 s, ♥ de un carrusel | Pasar el dedo no suma. Leer y "Lo sé" después de verla, sí. El ♥ suma solo las diapositivas vistas. |
| 10 | "Entrar" | Toast con la hora. Instagram vuelve a la pantalla en que estaba (un DM abierto). Se puede salir y volver sin que lo frene. |
| 11 | Esperar a que el pase venza **scrolleando Reels** | Toast del último minuto y después "Se terminó tu pase de redes.". Anotar la demora. |
| 12 | Pase compartido, con X en Pase y con X en Reemplazo | En Pase entra sin feed. En Reemplazo, intercepta. |
| 13 | Recordatorio: "Ir igual" a los 5 s; teclado en un DM, cortina, permiso de cámara, compartir; WhatsApp 10 s y 40 s; apagar la pantalla | Sin recordatorio hasta los 40 s o el apagado. Desde ahí, con recordatorio. |
| 14 | Reemplazo total | No se puede entrar. "Cambiar modo" abre Ajustes > Redes. |
| 15 | Sin PDFs, procesando y todo sabido | Los textos de la puerta. "Entrar" activo en Pase. |
| 16 | Rotar en el feed y en la cuenta de 5 s | Se conservan la posición, la cuenta y el progreso. No se cuenta dos veces. |
| 16 bis | Rotar con el hilo abierto en la pantalla interceptada | Sigue en el hilo (no vuelve al feed). |
| 17 | Feed de Instagram abierto: una notificación de X, y una de Instagram | X: cambia a Hilo. Instagram: vuelve a aparecer (revisión). |
| 18 | Videollamada y llamada entrante de Instagram (con otra cuenta); llamada de WhatsApp y después abrir Instagram | No intercepta. Anotar el modo de `dumpsys audio`. Si intercepta, ajustar y corregir el aviso (`aviso_no_hace`). |
| 19 | Fijar Instagram en pantalla | No intercepta y no aparece el aviso del sistema. |
| 20 | Bloquear dentro de Instagram con el pase vencido y desbloquear | Aparece al desbloquear. Anotar si fue por evento o por la revisión. Comprobar que `USER_PRESENT` llega. |
| 21 | Feed abierto → apagar la pantalla → desbloquear | ¿Sigue el feed? (`noHistory` mientras duerme). El progreso queda. |
| 22 | Pantalla dividida y vista emergente con Instagram | Sin bucle ni parpadeo, con la franja de aviso. Anotar dónde se abre. |
| 23 | Matar el proceso (`run-as kill`) con un pase activo | El servicio se reconecta. El pase sigue y vence en vivo. |
| 24 | `am force-stop` | "Se apagó" en Inicio y Ajustes. "Activar de nuevo" funciona. |
| 25 | Reiniciar con un pase activo | El pase terminó. El servicio se conecta después del primer desbloqueo. |
| 26 | **Calibración**: con el log de debug, recorrer Instagram (feed, Reels, historias, comentarios, DMs, perfil, compartir, cámara) y X (timeline, detalle, video, perfil); además el teclado de Samsung, los paneles Edge, la captura, Samsung Pass, Bixby y la hoja de compartir de Samsung | Anotar cada cuánto llegan eventos dentro de cada red y los paquetes de ruido de One UI (sumarlos a `TRANSITORIOS`). Decide `VENCER_EN_VIVO`. Medir el arranque en frío y el tiempo hasta la primera tarjeta ("Displayed"). |
| 27 | Cambiar la hora a mano (± 1 día) con un pase activo | Lo que queda no cambia. |
| 28 | Bloqueador activo con Instagram en su lista | Anotar quién gana. Aparece la tarjeta "Otra app tapó tus apuntes" (o la del bucle). |
| 29 | "Apagar y retirar el permiso" | `disableSelf` lo saca de `settings get secure enabled_accessibility_services`. El estado pasa a "Apagada". |
| 30 | Ajustes de Android > Accesibilidad > ApunteScroll > "Ajustes" | Abre Ajustes > Redes. Anotar cómo muestra One UI el resumen y la introducción. |
| 31 | APK copiado y abierto desde Mis archivos: antes `& $adb uninstall com.apuntescroll` (borra los datos de la app; si no, se actualiza sobre la instalación de adb) y `& $adb push app\build\outputs\apk\debug\app-debug.apk /sdcard/Download/` | ¿El interruptor sale gris? Aparece la pista de "ajustes restringidos". |
| 32 | Al día siguiente | La notificación de Android de las 24 h. Anotar el texto. |
| 33 | TalkBack en la pantalla interceptada y en el aviso; letra 2.0; modo oscuro | Se anuncia el panel. El progreso se lee sin repetirse. "¡Listo!" se anuncia una vez. Los botones bajan y no hay destello. |
| 34 | `adb install -r` de una versión nueva con el servicio activo | Sigue activo y el pase sigue. Si cambió `ArmadorTarjetas.VERSION`, aparece "Preparando tus tarjetas…". |
| 35 | Emulador API 37 con la calculadora de prueba: activar la Protección avanzada (si hay imagen) | El servicio se apaga y aparece el texto de la Protección avanzada. Sin "blocked" en logcat. |
| 36 | Emulador API 30: Inicio dentro de la red de prueba y volver por Recientes | La demora de unos 5 s no se cuenta como fallo. |
| 37 | Versión release (ver arriba) con `logcat -s Intercepcion` | No aparece ningún paquete. |

### Límites conocidos

- En **pantalla dividida** o en una **vista emergente**, la red sigue a la vista en su parte.
- Un video de X que ya estaba en **PiP** sigue flotando.
- **Compartir hacia Instagram** desde la galería también intercepta.
- Durante cualquier **llamada por internet** (WhatsApp, Meet…) no se intercepta.
- Algunas pantallas de Android 14+ no avisan a la accesibilidad: al vencer el pase, el feed
  puede aparecer encima de otra app (✕ lleva al inicio).
- El pase **termina al reiniciar** el teléfono.
- En **Xiaomi, Redmi o POCO** hace falta el permiso "Mostrar ventanas emergentes mientras se
  ejecuta en segundo plano" (la app lo avisa).
- Quien instala el APK a mano (no desde Google Play) en Android 13 o más tiene que "Permitir
  ajustes restringidos" antes de poder activar el servicio.

---

## Probar el repaso y las preguntas (F4)

Con la versión **debug** (la release no trae estas ayudas). Anotar el resultado de cada escenario
en PLAN.md, sección 14.

### Adelantar el reloj

- **Ajustes > Reloj del repaso (solo debug)**: "+1", "+7", "−1" y "Hoy" mueven el reloj que usa
  el repaso, sin tocar la hora del teléfono (el pase no se entera). Después de cambiarlo, deslizar
  hacia abajo en Inicio para que el feed se arme con la hora nueva. Los días empiezan a las 4 de la
  mañana: lo que vuelve "mañana" aparece con "+1" a cualquier hora. Volver a "Hoy" no deshace lo
  que se marcó adelantado (esas fechas quedan en el futuro).
- En debug, cada tarjeta y cada pregunta muestran abajo, en chiquito, **"caja N · dd/MM HH:mm"**
  (cuándo vuelve) o "nueva". Muestra lo marcado en esta sesión al instante.
- Otra forma, sin la debug: cambiar la fecha del teléfono (Ajustes > Administración general >
  Fecha y hora, sin "automática") y deslizar hacia abajo en Inicio.
- Para mirar la base (caja y próximo repaso de cada tarjeta), en PowerShell y con Python (`$adb`
  como en "Probar la intercepción"):

  ```powershell
  $copia = "$env:TEMP\apuntescroll-bd"; New-Item -ItemType Directory -Force $copia | Out-Null
  foreach ($f in "apuntescroll.db", "apuntescroll.db-wal", "apuntescroll.db-shm") { Start-Process $adb -ArgumentList "exec-out run-as com.apuntescroll cat databases/$f" -RedirectStandardOutput "$copia\$f" -NoNewWindow -Wait }
  python -c "import sqlite3,datetime,sys; c=sqlite3.connect(sys.argv[1]); [print(i, caja, p and datetime.datetime.fromtimestamp(p/1000), t[:60]) for i,caja,p,t in c.execute('select id, caja, proximoRepaso, texto from tarjetas where vecesVista > 0 or caja > 0 order by proximoRepaso')]" "$copia\apuntescroll.db"
  ```

  (`Start-Process` guarda los bytes tal cual: redirigir con `>` en PowerShell 5.1 rompe el archivo.
  Con `pregunta` en lugar de `texto` y `from preguntas`, lo mismo para las preguntas.)

### Escenarios

En orden de importancia.

| # | Escenario | Se espera |
|---|---|---|
| 1 | **Actualizar sobre la versión anterior** (`adb install -r`, sin desinstalar), con progreso de F2: tarjetas con "lo sé", vistas y guardadas | La app abre sin perder nada (migración 2 → 3). "Actualizando tus tarjetas…" un momento (se generan las preguntas). Las vistas sin marcar salen como repasos; las "lo sé" de hace más de un día, también; las guardadas siguen en Guardadas. |
| 2 | Leitner con el reloj: "Lo sé" en una nueva → "+1" y actualizar → aparece como repaso → "Lo sé" → la etiqueta dice caja 2 y la fecha de 3 días después. Seguir hasta la caja 5 ("+1" hasta la fecha de cada etiqueta) | Vuelve en 1, 3, 7, 16 y 35 días; antes de esa fecha no aparece, ese día sí. En la caja 5 queda en la 5. |
| 3 | Pasar de largo un repaso (verlo 2 s sin marcar) y actualizar | No vuelve hoy; con "+1" vuelve, en la misma caja. |
| 4 | Deshacer: en un repaso de la caja 3, ♥ y ♥ otra vez; ♥ tres veces | Vuelve a la caja 3 con su fecha; tres veces = caja 4 (no 6). En Guardadas, ♥ sobre una sabida la desmarca (caja 0) y otra vez la recupera. |
| 5 | 🔁 en el Hilo y en una diapositiva del Carrusel; 🔁 otra vez; 🔁 desde el hilo completo; ♥ en la copia | Toast; la tarjeta reaparece unas 10 publicaciones más abajo (lo de arriba no se mueve) y la etiqueta dice caja 0. Otra vez: vuelve como estaba y la copia se va. Desde el hilo, la copia aparece en el feed. ♥ en la copia: caja 1. |
| 6 | Mezcla: con muchas nuevas y muchos repasos (reloj "+7") | Unas 6 nuevas (secciones enteras, sin partir un carrusel) y unos 4 repasos, alternados; cada 5 publicaciones una ❓. |
| 7 | 💬 en una tarjeta (Hilo, Carrusel, hilo completo): con respuesta y sin respuesta; vacía | Toast; la ❓ aparece unas 10 publicaciones más abajo. Sin respuesta, "Ver respuesta" muestra la tarjeta. Vacía: "Escribí la pregunta." |
| 8 | ❓: "Ver respuesta" → "La sabía" → "No la sabía" → "No la sabía" otra vez; ⋮ > Editar; ⋮ > Borrar | Dice cuándo vuelve ("Vuelve mañana", "Vuelve en 3 días"). Cambiar y deshacer no acumula cajas. Editar cambia el texto en el lugar. Borrar pide confirmación y la saca. |
| 9 | Preguntas automáticas en los dos PDFs reales: después de leer tarjetas, actualizar | Salen ❓ de definiciones de tarjetas ya vistas (una por tarjeta). Anotar cuántas salen y cuántas no son definiciones (falsos positivos) o están mal cortadas. Borrar una: no vuelve al actualizar ni al reabrir. |
| 10 | Ajustes > Preguntas automáticas: apagar y volver a Inicio | Desaparecen las automáticas (las manuales siguen). Prender: vuelven, con su repaso. |
| 11 | "Estás al día": con un filtro sin pendientes, y al final del feed | "Estás al día ✓" con "Repaso libre". En el repaso libre: franja arriba con "Salir", tarjetas ya vistas al azar; ver no cambia la etiqueta, "Lo sé" sí. "Volver al feed", "Salir" y cambiar de filtro salen. |
| 12 | Historias del Carrusel con una materia que solo tiene repasos | Tiene anillo; con TalkBack dice "con repasos pendientes". |
| 13 | Pantalla interceptada (calculadora de prueba): responder una ❓; todo al día | La pregunta suma 1 al progreso del pase. Al día: "Estás al día con tus apuntes: podés entrar". El repaso libre no sube la meta. |
| 14 | TalkBack: ♥ sin texto en el Hilo, 💬, 🔁 (estado), la ❓ (título, "Ver respuesta", la respuesta se anuncia, estado de los botones), el diálogo | Todo se lee y se puede usar. |
| 15 | Letra 2.0 y horizontal: Hilo, Carrusel y la ❓ | El ♥ pierde el texto si no entra; los botones de la ❓ bajan de renglón; nada se superpone. |
| 16 | Rotar con el diálogo de pregunta a medio escribir y con una respuesta a la vista | Se conserva el texto y la respuesta sigue a la vista. |
| 17 | Rearmado con preguntas: en una compilación de prueba, subir `ArmadorTarjetas.VERSION` y cambiar algo del armado; instalar encima | Las manuales siguen en su tarjeta si no cambió, o sueltas con la respuesta (o el texto de la tarjeta) si cambió. Las automáticas de tarjetas que no cambiaron conservan su caja. |
| 18 | Versión release: crear una pregunta, responderla, repaso libre | Igual que en debug (sin la etiqueta de caja ni el reloj). |

---

## Publicar en Google Play (P1)

Lo que falta y solo puede hacer el usuario está en PLAN.md, sección 11 (P1).

### Versión release (R8)

El release se arma con R8 (`isMinifyEnabled` e `isShrinkResources`): el APK pasó de unos 20 MB a
unos 8,6 MB. Las reglas propias están en `app/proguard-rules.pro`; las de Room, WorkManager,
kotlinx.serialization, ML Kit y PdfBox vienen con cada librería, y las activities y el servicio de
accesibilidad los conserva AAPT. Después de cambiar dependencias, `assembleRelease` tiene que
seguir sin advertencias de R8 y sin `app\build\outputs\mapping\release\missing_rules.txt`.
`mapping.txt` (en la misma carpeta) sirve para leer los errores del release; el `.aab` lo lleva
adentro y Play Console lo usa solo.

### Probar el release en la S23

R8 puede sacar algo que solo se usa por reflexión, y eso no lo ven las pruebas locales: hay que
probar el release en el teléfono antes de cada subida. Sin `keystore.properties`, el APK sale sin
firmar y se firma con la clave de debug de esta PC (con la clave de subida, ver abajo, sale ya
firmado como `app-release.apk`):

```powershell
.\gradlew.bat assembleRelease
$bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0"
& "$bt\apksigner.bat" sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android --key-pass pass:android --out app\build\outputs\apk\release\app-release-prueba.apk app\build\outputs\apk\release\app-release-unsigned.apk
& $adb uninstall com.apuntescroll
& $adb install app\build\outputs\apk\release\app-release-prueba.apk
& $adb logcat -c
& $adb logcat *:E AndroidRuntime:E
```

(Desinstalar no es obligatorio, porque debug y release tienen el mismo paquete y aquí la misma
clave, pero así se ve Inicio vacío como lo ve el revisor. Borra los apuntes de la debug.)

1. **Apunte de ejemplo**: Inicio vacío > "Probar con un apunte de ejemplo". En unos segundos
   aparecen las tarjetas de "Cómo estudiar mejor (ejemplo)", con sus 7 secciones; el Hilo, el
   Carrusel, "Lo sé", guardar, el hilo de una sección y "p. 2" (la página original) funcionan.
   Borrar la materia "Ejemplo" desde la Biblioteca y tocar el botón dos veces seguidas: se importa
   una sola vez.
2. **PDF digital**: importar el de 65 páginas de la prueba de F1 a una materia nueva. Que pase por
   "Leyendo páginas" y "Armando tarjetas" y quede con unas 423 tarjetas, como en debug.
3. **PDF escaneado**: importar el libro de 176 páginas. Que se lea con OCR (la primera vez, el
   modelo se descarga: con internet) y quede con unas 3102 tarjetas. Reintentar en un PDF en
   error, si aparece, sigue desde donde quedó.
4. **Navegación**: cambiar de pestaña con un hilo abierto, rotar, volver; Ajustes > Acerca de >
   Licencias de código abierto > abrir la Apache 2.0, una licencia de Google (abre el navegador) y
   "Avisos de componentes de Google"; la política de privacidad (abre el navegador; hasta que se
   active GitHub Pages da 404).
5. **Intercepción**: el escenario 37 (más arriba) y un pase completo con Instagram.
6. **Cerrar la app a la fuerza** (`& $adb shell am force-stop com.apuntescroll`) mientras procesa un
   PDF y volver a abrirla: el worker sigue.

Si algo falla solo en release, el error de `logcat` viene ofuscado: se traduce con
`retrace` (en `cmdline-tools\latest\bin`) y `mapping.txt`. La regla que falte va en
`proguard-rules.pro`, con un comentario de por qué.

### Firmar para Google Play (clave de subida)

Google firma la versión final (Play App Signing); nosotros firmamos cada subida con una **clave de
subida** propia. Si se pierde, Google la puede cambiar, pero tarda: hay que guardarla bien.

1. Crear la clave **fuera del repo** (por ejemplo, en `%USERPROFILE%\claves`), con el `keytool`
   del JDK. Pide una contraseña (en PKCS12, la del almacén y la de la clave son la misma) y los
   datos del certificado (alcanza con el nombre):

   ```powershell
   New-Item -ItemType Directory -Force "$env:USERPROFILE\claves"
   & "$env:LOCALAPPDATA\Android\jdk-17\bin\keytool.exe" -genkeypair -v -keystore "$env:USERPROFILE\claves\apuntescroll-subida.jks" -alias subida -keyalg RSA -keysize 2048 -validity 10000
   ```

2. **Copia de seguridad**: el `.jks` y la contraseña, en dos lugares distintos fuera de la PC (por
   ejemplo, un gestor de contraseñas y un pendrive o una nube personal). Nunca en el repositorio:
   `.gitignore` ya ignora `*.jks`, `*.keystore` y `keystore.properties`.
3. Crear `keystore.properties` en la raíz del repo (no se sube), con barras `/` en la ruta:

   ```properties
   storeFile=C:/Users/<usuario>/claves/apuntescroll-subida.jks
   storePassword=<contraseña>
   keyAlias=subida
   keyPassword=<contraseña>
   ```

   Si el archivo existe, `app/build.gradle.kts` firma el release con esa clave (y falla con un
   mensaje claro si falta un dato); si no existe, el release sale sin firmar, como antes.
4. Armar el bundle para subir:

   ```powershell
   .\gradlew.bat bundleRelease
   ```

   Queda en `app\build\outputs\bundle\release\app-release.aab`. Antes de cada subida, subir
   `versionCode` (y `versionName`) en `app/build.gradle.kts`.

### Apunte de ejemplo

`app/src/main/assets/apunte-ejemplo.pdf` (3 páginas) se genera desde
`tools/apunte-ejemplo/apunte-ejemplo.txt` con un script que escribe el PDF a mano (Helvetica
estándar, WinAnsi para los acentos):

```powershell
python tools\apunte-ejemplo\generar.py
```

`ApunteEjemploTest` falla si el PDF no está al día con el texto, y comprueba que el armado lo
convierta en una sección por título, sin el encabezado ni el pie. Si se cambia el título
(`RepositorioApuntes.TITULO_EJEMPLO`), los que ya lo tenían lo podrían importar dos veces.

### Licencias de código abierto

Ajustes > Acerca de > Licencias muestra `app/src/main/assets/licencias/`. La lista
(`dependencias.tsv`) y los avisos de los componentes de Google (`avisos-google.txt`, lo mismo que
junta el plugin oss-licenses) se generan con:

```powershell
python tools\licencias\generar.py
```

(con `JAVA_HOME` configurado y después de compilar, porque lee la caché de Gradle). Hay que
correrlo después de cambiar dependencias o versiones: `LicenciasTest` falla si una dependencia de
`app/build.gradle.kts` no está en la lista o tiene otra versión. Los textos de las licencias
(`apache-2.0.txt`, `bouncy-castle.txt`) están escritos aparte y no cambian.

### Política de privacidad (GitHub Pages)

`docs/privacidad.md` se publica en `https://pdpuntillo.github.io/ApunteScroll/privacidad` cuando se
activa GitHub Pages en el repo: Settings > Pages > "Deploy from a branch", rama `main`, carpeta
`/docs` (el repo tiene que ser público, o la cuenta tener un plan que permita Pages en privados).
`docs/_config.yml` deja afuera `docs/play/`. Antes de publicarla hay que completar
`[CORREO DE CONTACTO]`. La app la enlaza con `url_privacidad` (strings.xml): en el aviso de
accesibilidad, en Ajustes > Redes y en Acerca de. Si cambia lo que guarda la app, se actualiza la
política junto con el aviso (`VERSION_AVISO`).

### Borradores para Play Console

En `docs/play/`: la ficha (`ficha.md`), las respuestas de los formularios (`formularios.md`), las
instrucciones de "Acceso a la app" para el revisor (`acceso-app.md`) y el guion del video de la
declaración de accesibilidad (`video-declaracion.md`).
