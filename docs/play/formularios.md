# Formularios de Play Console (borrador de respuestas)

Respuestas sugeridas para **Política > Contenido de la app** en Play Console. Están pensadas para
la versión 0.1.0 (F0–F3 + P1). Si cambia lo que hace la app (por ejemplo, F5 empieza a guardar las
intercepciones), hay que revisarlas, junto con el aviso, la política de privacidad y el video.
Antes de completarlas, **volver a leer las páginas de las fuentes**: cambian seguido.

## Política de privacidad

- URL: `https://pdpuntillo.github.io/ApunteScroll/privacidad` (hay que activar GitHub Pages y
  completar `[CORREO DE CONTACTO]` en `docs/privacidad.md` antes de cargarla).
- La política tiene que estar en una URL pública, activa, sin restricción por país y que no sea un
  PDF, y nombrar a la app. También tiene que haber un enlace dentro de la app: está en Ajustes >
  Acerca de, en Ajustes > Redes y en el aviso de accesibilidad.

## Acceso a la app

**Toda la funcionalidad está disponible sin restricciones** (no hay inicio de sesión). Igual
conviene cargar instrucciones (ver `docs/play/acceso-app.md`): sin ellas el revisor puede ver el
feed vacío o no encontrar la intercepción.

## Anuncios

- ¿Tu app contiene anuncios? **No.**

## ID de publicidad

- ¿Tu app usa el ID de publicidad? **No.** (El manifiesto combinado del release no tiene
  `com.google.android.gms.permission.AD_ID`; revisarlo si se agregan librerías.)

## Clasificación de contenido (cuestionario IARC)

- Correo de contacto: el de la cuenta de desarrollador.
- Categoría: **Referencia, noticias o educación** (no es un juego).
- Violencia, sexualidad, lenguaje ofensivo, sustancias controladas, apuestas, humor crudo, miedo:
  **No** a todo.
- ¿Los usuarios pueden interactuar o intercambiar contenido entre sí? **No.** (Cada uno importa
  sus propios PDFs, que quedan en su teléfono y no se comparten.)
- ¿Comparte la ubicación del usuario con otros usuarios? **No.**
- ¿Permite comprar bienes digitales? **No.**
- ¿Es un navegador o buscador web, o da acceso irrestricto a internet? **No.**
- Resultado esperado: la clasificación más baja en todas las regiones (por ejemplo, "Apto para
  todo público" / PEGI 3 / ESRB Everyone). El público objetivo es otro formulario (abajo).

## Público objetivo y contenido

- Grupos de edad: **solo 18 años o más** (estudiantes universitarios). Así no aplica la política
  de Familias.
- ¿La app podría atraer sin querer a menores? **No**: es una herramienta de estudio, sin
  personajes ni estética infantil.
- Las capturas y la ficha no tienen que tener imágenes que apunten a chicos.

## Seguridad de los datos

Los apuntes no salen del teléfono, pero **ML Kit** (variante de Google Play services) envía datos
a Google desde la app, y el formulario cuenta lo que envían los SDK. Según la
[página de datos de ML Kit](https://developers.google.com/ml-kit/android-data-disclosure)
(modificada por última vez el 14/5/2025): información del dispositivo y de la app, un
identificador del dispositivo e identificadores por instalación (en las funciones "thin", como la
de Play services), métricas de rendimiento, configuración de la API, tamaño de entrada y salida,
versión, tipo de evento y códigos de error, para **diagnóstico y analítica de uso**; cifrados con
HTTPS y **sin transferirlos a terceros**.

| Pregunta | Respuesta |
|---|---|
| ¿La app recopila o comparte alguno de los tipos de datos del usuario requeridos? | **Sí** (por ML Kit). |
| ¿Todos los datos del usuario que recopila la app se encriptan en tránsito? | **Sí** (HTTPS). |
| ¿Ofrecés una forma de pedir que se borren los datos? | **No** (no hay cuentas ni datos en un servidor propio; los diagnósticos los recibe Google). |
| Tipos de datos | **IDs de dispositivo u otros IDs** e **Información y rendimiento de la app > Diagnóstico**. Si Play Console lo pide para los códigos de error, también **Otros datos de rendimiento de la app**. |
| ¿Se recopilan, se comparten o las dos cosas? | **Recopilados.** No compartidos: los recibe Google como proveedor del SDK y, según su página, no los transfiere a terceros. |
| ¿Se procesan de forma efímera? | **No.** |
| ¿La recopilación es obligatoria u opcional? | **Obligatoria** (el usuario no la puede desactivar dentro de la app). |
| Finalidad | **Estadísticas** (Analytics). |

Lo que **no** se declara, porque no sale del teléfono: los PDFs, el texto, las tarjetas, el
progreso y lo que recibe el servicio de accesibilidad (el nombre de la app al frente). "Recopilar"
significa transmitir datos fuera del dispositivo; lo que se procesa solo en el teléfono no se
declara.

## Declaración de la API de accesibilidad

Aparece cuando se sube un bundle con un `AccessibilityService`. La app **no** es una herramienta de
accesibilidad (`isAccessibilityTool="false"`).

- Motivo del uso: **Funcionalidad de la app**.
- ¿Recopila o comparte datos personales o sensibles mediante la API? **No.** Recibe solo el nombre
  del paquete de la app que pasa a primer plano, lo usa en el teléfono y no lo guarda ni lo envía.
- Video: el enlace de YouTube (no listado) del guion de `docs/play/video-declaracion.md`.
- Texto del motivo (si hay un campo para describir el uso, o para una apelación). Va en inglés,
  que es lo que leen los revisores, con la versión en castellano abajo:

> ApunteScroll turns the user's study PDFs into a scrollable feed of flashcards. Its core feature,
> which the user turns on explicitly after an in-app prominent disclosure, is to show that feed on
> top of the social media apps the user chose (Instagram or X) when they open them, so they review
> their notes first. The AccessibilityService only listens to TYPE_WINDOW_STATE_CHANGED events and
> reads only the event's package name, to know when one of those apps comes to the foreground and,
> from the packages of other apps, when the user left it (to end a temporary pass or a reminder
> visit). It keeps only the last foreground package in memory and never builds a list of used
> apps. It does not retrieve window content (canRetrieveWindowContent="false"), does not perform
> gestures or global actions, does not change settings, and does not prevent the user from
> disabling the service or uninstalling the app. Nothing it receives leaves the device. A
> narrower alternative would be polling UsageStatsManager every second, which needs a permanent
> foreground service, sees the same app usage, reacts late and also requires the overlay
> permission; the accessibility event is immediate and only carries the package name.

> ApunteScroll convierte los PDFs de estudio del usuario en un feed de tarjetas para scrollear. Su
> función principal, que el usuario activa después de un aviso destacado dentro de la app, es
> mostrar ese feed encima de las redes sociales que eligió (Instagram o X) cuando las abre, para
> que primero repase sus apuntes. El servicio de accesibilidad solo escucha los eventos
> TYPE_WINDOW_STATE_CHANGED y lee únicamente el nombre del paquete del evento, para saber cuándo
> una de esas apps pasa a primer plano y, con los paquetes de las demás apps, cuándo el usuario
> salió de ella (para terminar un pase o una visita de recordatorio). Solo guarda en memoria el
> último paquete y nunca arma una lista de las apps usadas. No lee el contenido de las ventanas,
> no hace gestos ni acciones globales, no cambia ajustes y no impide apagar el servicio ni
> desinstalar la app. Nada de lo que recibe sale del teléfono. La alternativa más acotada sería
> consultar UsageStatsManager cada segundo, que necesita un servicio en primer plano permanente,
> ve el mismo uso de apps, reacciona tarde y además exige el permiso de superposición; el evento
> de accesibilidad es inmediato y solo trae el nombre del paquete.

Si cambia el uso de la API, hay que volver a enviar la declaración (y subir `VERSION_AVISO`).

## Otros formularios que pueden aparecer

| Formulario | Respuesta |
|---|---|
| Permisos de servicios en primer plano | La app no usa servicios en primer plano (el `FOREGROUND_SERVICE` del manifiesto lo agrega WorkManager; no hay permisos `FOREGROUND_SERVICE_*` de tipo). Si Play Console lo pide igual, responder que no se usan. |
| Apps de noticias, de salud, financieras, gubernamentales, COVID-19 | **No** a todo. |
| Funciones de seguridad infantil (CSAE) | No es una app social ni de citas; no aplica. |
| Estado de comerciante (UE/RU) | **No comerciante** (PLAN.md, sección 10.1). Lo decide el usuario. |

## Fuentes (consultadas el 1/12/2026)

- [Uso de la API AccessibilityService](https://support.google.com/googleplay/android-developer/answer/10964491): aviso destacado separado, consentimiento afirmativo, declaración con motivo, si se recopilan datos y video con el flujo completo.
- [Formulario de Seguridad de los datos](https://support.google.com/googleplay/android-developer/answer/10787469): definiciones de "recopilar" y "compartir", SDK de terceros, tipos y finalidades, cifrado y borrado.
- [Divulgación de datos de ML Kit en Android](https://developers.google.com/ml-kit/android-data-disclosure)
- [Política de Datos del usuario (política de privacidad)](https://support.google.com/googleplay/android-developer/answer/10144311)
- [Público objetivo y contenido](https://support.google.com/googleplay/android-developer/answer/9867159)
- [Acceso a la app e instrucciones para la revisión](https://support.google.com/googleplay/android-developer/answer/15748846)
