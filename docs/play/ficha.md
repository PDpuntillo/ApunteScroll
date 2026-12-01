# Ficha de Google Play (borrador)

Borrador de la ficha principal (Play Console > Crecimiento > Presencia en la tienda > Ficha
principal de la tienda). Idioma predeterminado sugerido: **español (Latinoamérica), es-419**.
No se publica en GitHub Pages (`docs/_config.yml` excluye `docs/play/`).

Reglas que sigue (PLAN.md, sección 10.1, y la política de metadatos de Google Play):

- Las redes se nombran **solo de forma descriptiva** ("tus redes sociales"), nunca "Instagram" ni
  "X", y sin logos, colores ni capturas de esas apps. Tampoco en las capturas de la ficha.
- Se menciona el uso de la **API de accesibilidad** y que la app no está afiliada a esas redes.
- Sin palabras clave repetidas, sin "el mejor", "#1", precios ni testimonios.
- Límites: nombre ≤ 30, descripción breve ≤ 80 y completa ≤ 4000 caracteres.

## Nombre de la app (≤ 30)

```
ApunteScroll
```

## Descripción breve (≤ 80)

```
Convertí tus PDFs de estudio en un feed de tarjetas para scrollear y repasar.
```

(77 caracteres.)

## Descripción completa (≤ 4000)

```
¿Abrís tus redes "un ratito" y se te pasa la tarde? ApunteScroll convierte tus apuntes en un feed para scrollear, y puede mostrártelo cuando abrís tus redes sociales.

CÓMO FUNCIONA
• Importás tus PDFs de estudio y los organizás por materia.
• La app lee el texto de cada página. Las páginas escaneadas se leen con reconocimiento de texto en el mismo teléfono.
• El texto se limpia y se corta en tarjetas cortas, agrupadas por sección del apunte.
• Scrolleás tus tarjetas en dos estilos: Hilo, con una tarjeta por publicación, y Carrusel, con una sección por publicación que se desliza de costado.
• "Lo sé" marca lo que ya sabés: esas tarjetas tardan más en volver. También podés guardar tarjetas y abrir la página original del PDF para ver tablas, fórmulas o gráficos.

TUS APUNTES ANTES QUE TUS REDES (OPCIONAL)
Si lo activás, cuando abrís las redes sociales que elegiste ApunteScroll aparece primero con tus tarjetas. Vos decidís qué pasa después:
• Pase por tarjetas: leés algunas tarjetas y ganás unos minutos de redes. Cuando te queda un minuto de pase, la app te avisa con un mensaje corto.
• Solo recordatorio: primero ves tus apuntes y a los pocos segundos podés entrar igual.
• Reemplazo total: ves tus apuntes en lugar de la red.
Lo podés apagar cuando quieras desde Ajustes.

USO DE LA ACCESIBILIDAD
ApunteScroll usa la API de servicios de accesibilidad de Android solo para detectar cuándo abrís las redes sociales que elegiste y mostrarte tus apuntes en su lugar. Solo recibe el nombre de la app que pasa a la pantalla: no lee el contenido de la pantalla ni lo que escribís, no toca nada por vos y esa información no sale de tu teléfono. Antes de activarlo, la app te muestra un aviso con todo lo que lee y lo que guarda, y te pide que lo aceptes. Sin activarlo, el feed de apuntes funciona igual dentro de la app.

PRIVACIDAD
• Tus PDFs, el texto y las tarjetas quedan en tu teléfono. No hay cuentas, ni servidor propio, ni publicidad.
• El reconocimiento de texto de Google (ML Kit) envía a Google datos de diagnóstico, como el modelo del teléfono y códigos de error; nunca el contenido de tus apuntes. Los detalles están en la política de privacidad.

PARA PROBARLA
Si todavía no tenés un PDF a mano, tocá "Probar con un apunte de ejemplo" y vas a ver cómo queda un apunte convertido en tarjetas.

ApunteScroll es una app independiente y no está afiliada a ninguna red social ni cuenta con su respaldo.
```

(2420 caracteres.)

## Recursos gráficos (los hace el usuario)

- Ícono de 512 × 512 (PNG de 32 bits), gráfico destacado de 1024 × 500 y entre 2 y 8 capturas de
  teléfono. Las capturas, **con el apunte de ejemplo** (Inicio en Hilo, en Carrusel, la
  Biblioteca y el aviso de accesibilidad); **nunca** con Instagram o X a la vista.
- Categoría: **Educación**. Etiquetas: estudio, tarjetas, productividad.
- Datos de contacto: el correo de desarrollador de la cuenta (y opcionalmente un sitio web:
  `https://pdpuntillo.github.io/ApunteScroll/`).

## Recuento

Medido con Python (`len()` del texto de cada bloque): nombre 12, breve 77, completa 2420. Si se
edita, volver a medir.

## Fuentes (consultadas el 1/12/2026)

- [Política de metadatos](https://support.google.com/googleplay/android-developer/answer/9898842)
- [Crear la ficha de la tienda (límites de 30, 80 y 4000 caracteres; capturas)](https://support.google.com/googleplay/android-developer/answer/9859152)
- [Uso de la API AccessibilityService](https://support.google.com/googleplay/android-developer/answer/10964491)
