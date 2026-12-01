# Video para la declaración de accesibilidad (guion)

Guion de la grabación que pide la declaración de la API de accesibilidad en Play Console (PLAN.md,
sección 10.2). Según la política vigente, el video tiene que mostrar: la app abriéndose en el
dispositivo; cómo se llega al aviso y su texto completo (desplazándolo despacio); el flujo de
consentimiento, incluido el permiso de accesibilidad; el flujo **sin** consentimiento y cómo se
vuelve a llegar al aviso; y una función principal que use la accesibilidad, con voz o subtítulos si
la pantalla sola no lo deja claro.

## Preparación

- Galaxy S23 con la versión **release** instalada desde la prueba interna (o el APK release firmado
  con la clave de debug, README > "Probar el release"). **Instalación limpia**: desinstalar antes,
  así no hay consentimiento ni apuntes.
- Instagram instalado (con sesión o sin ella). Sin notificaciones a la vista: modo No molestar.
- Grabación de pantalla de One UI con los toques visibles (Opciones de desarrollador > Mostrar
  toques) y sin audio del micrófono.
- Pase en 15 tarjetas y 10 minutos (lo de fábrica) o "Solo recordatorio" para el paso 8.
- Subirlo a YouTube como **no listado**, sin restricción de edad ni inicio de sesión. Subtítulos:
  quemados en el video (más seguro) o como pista de subtítulos de YouTube, en inglés con la
  versión en castellano abajo.

## Escenas y subtítulos sugeridos

| # | Qué se graba | Subtítulo (inglés) | Subtítulo (castellano) |
|---|---|---|---|
| 1 | Abrir ApunteScroll desde el launcher. Inicio vacío, con la tarjeta "Tus apuntes, cuando abrís Instagram o X". | ApunteScroll, fresh install. The accessibility service is off. | ApunteScroll recién instalada. El servicio de accesibilidad está apagado. |
| 2 | Tocar "Probar con un apunte de ejemplo"; esperar a que aparezcan las tarjetas y scrollear un poco. | The app turns study PDFs into a feed of cards. Here, a bundled sample note. | La app convierte PDFs de estudio en un feed de tarjetas. Acá, un apunte de ejemplo. |
| 3 | Tocar "Ver cómo funciona" en la tarjeta de Inicio. Se abre el aviso. Desplazarlo **despacio**, con cada sección a la vista unos segundos, hasta "Cómo apagarlo" y el enlace a la política de privacidad. | Prominent disclosure, shown before any permission is requested. It explains what the service reads, why, what it stores, and how to turn it off. | Aviso destacado, antes de pedir cualquier permiso: qué lee el servicio, para qué, qué guarda y cómo apagarlo. |
| 4 | Tocar **"Ahora no"**. Volver a Inicio y mostrar que el feed sigue funcionando. | The user declines. The app keeps working without the service. | El usuario rechaza. La app sigue funcionando sin el servicio. |
| 5 | Ir a Ajustes > Redes y tocar "Ver cómo funciona" (o "Qué lee y qué guarda"). Se abre el mismo aviso. | The disclosure can be opened again at any time from Settings. | El aviso se puede volver a abrir cuando quieras desde Ajustes. |
| 6 | Tocar **"Aceptar y activar"**. Se abre Accesibilidad de Android: "Aplicaciones instaladas" > "ApunteScroll" > activar el interruptor y aceptar los dos diálogos de Android. Volver a la app: Ajustes > Redes dice "Funcionando". | The user accepts and turns the service on in Android settings. Android shows its standard warning for any accessibility service. | El usuario acepta y lo activa en los ajustes de Android, que muestran su aviso estándar para cualquier servicio de accesibilidad. |
| 7 | Ir al launcher y abrir **Instagram**. Aparece encima el Carrusel de apuntes de ApunteScroll, con su nombre y logo. | Core feature: when Instagram opens, ApunteScroll shows the user's notes first. The service only receives the package name of the app in the foreground. | Función principal: al abrir Instagram, ApunteScroll muestra primero tus apuntes. El servicio solo recibe el nombre del paquete de la app al frente. |
| 8 | Leer algunas tarjetas hasta ganar el pase y tocar "Entrar" (o, en "Solo recordatorio", esperar 5 s y tocar "Ir igual"). Se abre Instagram. | After reading some cards, the user can continue to Instagram. | Después de leer algunas tarjetas, se puede seguir a Instagram. |
| 9 | Ajustes > Redes > "Apagar y retirar el permiso" > "Apagar". El estado pasa a "Apagada". Abrir Instagram: ya no aparece nada. | The user can turn the service off at any time. | El servicio se puede apagar cuando quieras. |

Duración orientativa: 2 a 3 minutos. No mostrar contenido personal de Instagram (si hay sesión,
cortar apenas se abre la red en el paso 8).

## Comprobaciones antes de subirlo

- Que se lea **todo** el texto del aviso (si hace falta, pausas en la edición).
- Que en el paso 6 se vea el nombre "ApunteScroll" en la lista de Android.
- Que en ninguna escena se vean otros datos personales (notificaciones, nombres de contactos).
- Si cambia el aviso (`VERSION_AVISO`), el video se graba de nuevo.

## Fuente

- [Uso de la API AccessibilityService](https://support.google.com/googleplay/android-developer/answer/10964491) (consultada el 1/12/2026), requisitos del video de la declaración.
