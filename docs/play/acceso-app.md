# Acceso a la app: instrucciones para el revisor (borrador)

Va en Play Console > Política > Contenido de la app > **Acceso a la app**. ApunteScroll no tiene
inicio de sesión, así que se elige "Toda la funcionalidad está disponible sin acceso especial", o,
si Play Console lo permite, se agregan igual estas instrucciones para que el revisor no vea el
feed vacío ni se pierda la intercepción. Google pide que lo necesario para revisar esté **en
inglés**: la app está en castellano, por eso cada botón va con su texto exacto y la traducción.

## Texto para pegar (inglés)

```
No account or sign-in is needed. The app UI is in Spanish; button labels are quoted exactly as they appear.

1. Sample content: on first launch Home is empty. Tap "Probar con un apunte de ejemplo" (Try with a sample note). The app imports a bundled 3-page PDF into the subject "Ejemplo" and processes it on the device in a few seconds; the cards then appear on Home. The icon at the top right switches between the two feed styles (thread and carousel). You can also tap the same button in "Biblioteca" (Library) when it is empty.

2. Accessibility feature (optional, off by default): on Home, the card "Tus apuntes, cuando abrís Instagram o X" > "Ver cómo funciona" opens the prominent disclosure. "Ahora no" (Not now) declines; the app keeps working. "Aceptar y activar" (Accept and turn on) opens Android Accessibility settings: "Installed apps" > "ApunteScroll" > turn it on and confirm the two system dialogs. The disclosure can be reopened at any time from "Ajustes" (Settings) > "Redes" > "Qué lee y qué guarda".

3. Core feature: with the service on, open Instagram or X (no account needed: it triggers when the app comes to the foreground, also on its sign-in screen). ApunteScroll shows the study cards on top. In the default mode ("Pase por tarjetas") reading cards for a few seconds each earns a pass; "Ajustes" > "Redes" lets you switch to "Solo recordatorio" (an "Ir igual" / Go anyway button after 5 seconds) or "Reemplazo total".

4. To turn it off: "Ajustes" > "Redes" > "Apagar y retirar el permiso" (Turn off and withdraw permission), or from Android Accessibility settings.

The service only reads the package name of the app in the foreground. Nothing leaves the device. Privacy policy: https://pdpuntillo.github.io/ApunteScroll/privacidad
```

## Lo mismo, en castellano (para revisar el borrador)

1. **Contenido de ejemplo**: Inicio arranca vacío. "Probar con un apunte de ejemplo" importa un PDF
   de 3 páginas que viene con la app, en la materia "Ejemplo"; se procesa en el teléfono en unos
   segundos y las tarjetas aparecen en Inicio. El ícono de arriba a la derecha cambia entre Hilo y
   Carrusel. El mismo botón está en la Biblioteca vacía.
2. **Accesibilidad** (opcional, apagada de entrada): la tarjeta de Inicio "Tus apuntes, cuando
   abrís Instagram o X" > "Ver cómo funciona" abre el aviso. "Ahora no" lo rechaza y la app sigue
   funcionando. "Aceptar y activar" lleva a Accesibilidad de Android: "Aplicaciones instaladas" >
   "ApunteScroll" > activar y confirmar los dos diálogos. El aviso se vuelve a abrir desde
   Ajustes > Redes > "Qué lee y qué guarda".
3. **Función principal**: con el servicio activo, abrir Instagram o X (no hace falta una cuenta:
   intercepta al pasar al frente, también en la pantalla de inicio de sesión) muestra las tarjetas
   encima. Los modos se cambian en Ajustes > Redes.
4. **Apagarlo**: Ajustes > Redes > "Apagar y retirar el permiso", o desde Accesibilidad de Android.

## Antes de cargarlo

- Confirmar en la S23 con el **release** que los nombres de los botones y el camino de One UI
  ("Aplicaciones instaladas") son exactamente esos (PLAN.md, sección 14).
- Si el revisor no tiene Instagram ni X instalados, no puede ver la intercepción: por eso el video
  de la declaración (`docs/play/video-declaracion.md`) la muestra completa.

## Fuente

- [Acceso a la app e instrucciones para la revisión](https://support.google.com/googleplay/android-developer/answer/15748846) (consultada el 1/12/2026): las instrucciones tienen que permitir "access all app functionality", estar siempre disponibles y en inglés.
