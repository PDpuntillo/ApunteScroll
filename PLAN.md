# ApunteScroll: plan del proyecto

App Android que convierte tus PDFs de estudio en un feed para scrollear, con el formato de las
redes sociales. Cuando abres Instagram o X, ApunteScroll se pone encima y te muestra tus
apuntes en vez del feed real. Se publica en **Google Play**.

> Estado: **F0 (base), F1 (PDF → tarjetas) y F2 (feed) implementadas y probadas en la S23**
> con un PDF digital (65 páginas) y un libro escaneado (176 páginas). **F3 (intercepción)
> implementada**, con sus pruebas locales; falta la prueba manual en la S23 (sección 14). De
> **P1** está hecha la parte local (sección 11); falta lo que depende de ti y de la S23. **F4
> (repaso y preguntas) implementada**, con sus pruebas locales; falta probarla en la S23 (sección
> 14). Lo demás es el plan para las fases siguientes.

---

## 1. Decisiones tomadas

| Tema | Decisión |
|---|---|
| Plataforma | App Android nativa en Kotlin + Jetpack Compose, Android 8.0 o más nuevo. Mismo stack que el Bloqueador, actualizado a lo que pide Google Play. |
| "Reemplazar" a IG/X | App propia con feeds al estilo de cada red **más** un servicio de accesibilidad que detecta cuando se abre Instagram o X y la tapa con el feed de apuntes. |
| Contenido | El **texto** de los PDFs, mostrado como texto (no capturas de páginas). Si una página es escaneada, se pasa por **OCR en el teléfono**. |
| Manuscritos | Fuera de alcance por ahora. El OCR apunta a texto impreso. |
| IA | **No** por ahora. Queda como idea futura (sección 12). |
| Datos | Tus apuntes (PDFs, texto y tarjetas) no salen del teléfono. Sin cuentas ni servidor propio. ML Kit (el OCR de Google) sí envía diagnósticos a Google (ver sección 10). |
| Funciones de estudio | Repaso espaciado, preguntas en el feed, materias y filtros, racha y estadísticas. |
| Pase | Para entrar a la red real, lees 15 tarjetas en la pantalla de apuntes (cada una unos segundos, o "lo sé" después de verla; responder una pregunta también cuenta) y ganas 10 minutos de redes, compartidos entre las redes en modo Pase (configurable). |
| Tarjetas | ~450 caracteres por defecto (configurable: 300 / 450 / 600). |
| Paquete | `com.apuntescroll` |
| Distribución | **Google Play** con cuenta de desarrollador **personal** (ver sección 10). |

---

## 2. Cómo se usa (flujo)

1. **Importar**: eliges uno o varios PDFs (selector de archivos de Android) y los asignas a una
   materia (nueva o existente).
2. **Procesar**: la app extrae el texto de cada página en segundo plano. Las páginas sin texto
   (escaneadas) pasan por OCR. Se ve el avance ("Leyendo páginas: 12 de 40").
3. **Tarjetas**: el texto se limpia y se corta en *tarjetas* (fragmentos cortos, legibles en el
   celular), agrupadas por sección del apunte.
4. **Scrollear**: el feed muestra las tarjetas con el estilo *Hilo* (tipo X) o *Carrusel*
   (tipo Instagram). "Me gusta" significa **"ya lo sé"**.
5. **Interceptar**: al abrir Instagram o X, aparece el feed de apuntes con el estilo de esa red.
   Para entrar a la red real hay que ganarse un *pase*.

---

## 3. De PDF a tarjetas

### 3.1 Extracción, página por página

| Paso | Cómo |
|---|---|
| Texto digital | [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) (`PDFTextStripper`, de a una página para no llenar la memoria). Licencia Apache 2.0, Java puro (sin librerías nativas). |
| ¿Es escaneada? | Si la página da menos de ~40 caracteres alfanuméricos, se considera imagen. |
| OCR | Se renderiza la página con `PdfRenderer` de Android (~2000 px de ancho) y se pasa por **ML Kit Text Recognition** (alfabeto latino). Se usa el orden de lectura que da ML Kit (bloques y renglones), que respeta columnas. Se usa la variante que el teléfono descarga por **Google Play services** (APK más chico, y menos riesgo con el requisito de 16 KB de la sección 10). Google Play services baja el modelo al instalar desde Play, o la primera vez que se usa (por ejemplo, después de `adb install`): esa vez necesita internet. El worker reintenta unos 18 minutos sin guardar la página; si el modelo no llegó, el PDF queda en error con "Tocá Reintentar", y Reintentar sigue desde esa página. Solo pasan por OCR las páginas con poco texto que tienen imágenes, y si una página falla se sigue con las demás. |
| Resultado | Texto por página, con su origen (`TEXTO` u `OCR`). |

Corre en WorkManager, en pasadas de hasta 8 minutos (WorkManager corta a los 10), **sin servicio
en primer plano** (cada tipo de servicio en primer plano exige una declaración aparte en Play
Console). Sigue aunque cierres la app. Tiene dos etapas:

1. **Leyendo páginas** (`EXTRAYENDO`): el texto de cada página se guarda apenas sale, así una
   pasada cortada sigue donde quedó. La pantalla de la materia muestra "Leyendo páginas: 12
   de 40" (y la Biblioteca, "Procesando 1 PDF…").
2. **Armando tarjetas** (`ARMANDO`): limpieza y corte de todo el documento junto, porque
   detectar encabezados y pies repetidos necesita ver todas las páginas. Por eso las tarjetas
   aparecen todas juntas al final, no de a una.

Los PDFs se copian a la carpeta privada apenas se eligen (el permiso para leer lo que devuelve
el selector de archivos puede vencer). PdfBox trae BouncyCastle; se excluye `bcpkix`, que
incluye un `X509TrustManager` que acepta cualquier certificado y Google Play rechaza. Solo lo
usan los PDFs cifrados con certificado, que PdfBox rechaza de entrada: quedan en error con un
mensaje claro ("tipo de protección que la app no puede abrir"). Los PDFs con contraseña de
propietario (los que solo bloquean imprimir o copiar) se abren normalmente.

### 3.2 Limpieza (Kotlin puro, con pruebas)

- Normalizar espacios, ligaduras (`ﬁ` → `fi`) y comillas.
- Quitar **encabezados y pies repetidos**: líneas (sin contar números) que aparecen arriba o
  abajo en al menos el 40 % de las páginas. Quitar números de página sueltos.
- Unir palabras cortadas con guion al final de línea (`pala-` + `bra` → `palabra`).
- Unir líneas en **párrafos**: un párrafo termina en línea vacía, en `.` `:` `?` `!` seguido de
  mayúscula o viñeta, o en una línea mucho más corta que el resto.
- Detectar **títulos**: líneas cortas sin punto final que estén numeradas (`1.`, `2.3`), empiecen
  con "Unidad", "Capítulo" o "Tema", o vayan en MAYÚSCULAS.
- Mantener las **listas** (`•`, `-`, `a)`, `1)`) como listas.

### 3.3 Corte en tarjetas

- Una **tarjeta** tiene como mucho ~450 caracteres (unas 3 oraciones, ~20 segundos de lectura).
  El largo se puede cambiar en Ajustes: corta (300), media (450) o larga (600).
- Se corta siempre entre oraciones; solo una oración más larga que el máximo se corta en `;`,
  `,` o entre palabras.
- Los fragmentos de menos de ~80 caracteres se juntan con el vecino.
- Una lista entra entera si cabe; si no, se reparte por ítems.
- Cada tarjeta pertenece a una **sección** (el último título detectado o, si no hay títulos,
  "Página N") y guarda su número de página.
- En cada tarjeta, tocar "p. 12" abre la **página original** renderizada, para tablas, fórmulas
  o gráficos que el texto no captura bien.

### 3.4 Cómo quedó el armado (F1) y sus límites

El código está en `dominio/` (Kotlin puro, ~240 pruebas). Pasó tres rondas de revisión
adversarial con apuntes de texto corrido, libros (también hechos con LaTeX) y diapositivas
exportadas a PDF, y una cuarta con los dos PDFs reales de la prueba en la S23. Además de lo de
3.2 y 3.3, maneja:

- Contadores de página en cualquier parte del encabezado o pie ("Página 5 de 8 · Economía I",
  "Clase 3 | 5 / 20"), numeraciones impresas distintas de las del PDF (también dos en un mismo
  cuadernillo) y encabezados alternados de páginas pares e impares, sin borrar etiquetas reales
  como "Ejercicio 3" o "Unidad 2" ni números que son datos (una respuesta "80", celdas de tablas).
- Notas al pie (con número volado, con `*`, o con número común si el texto las llama): quedan
  después del párrafo, aunque el párrafo siga en la página siguiente.
- Títulos de diapositiva repetidos en varias diapositivas seguidas (se dejan una vez por tanda),
  también con encabezado de plantilla arriba, con viñetas largas o sin viñetas.
- Títulos tipo "Unidad Nº 3", "Unidad Temática 2", "Módulo Introductorio", títulos numerados
  largos pegados al texto, y abreviaturas argentinas (Bs. As., Cód. Civ., Cám. Nac., Expte.).

**Rearmado.** Cada cambio en `dominio/` que cambie las tarjetas sube `ArmadorTarjetas.VERSION`.
Al abrir la app, los PDFs ya listos con una versión anterior se rearman con el texto guardado de
sus páginas (sin volver a leer el PDF ni pasar el OCR) y con el largo con que se armaron. Las
tarjetas cuyo texto no cambió conservan su id y su progreso (lo sé, vistas, guardadas), y las
secciones con el mismo título y página, su id. Mientras tanto Inicio muestra "Actualizando tus
tarjetas…" y no lee el feed, para no mostrar tarjetas que están por reemplazarse. En la S23, el
libro escaneado de 176 páginas se rearma en unos 6 s.

**Preguntas al rearmar (F4).** Las tarjetas viejas se borran antes de insertar las nuevas, así que
las preguntas no cuelgan de ellas con una clave foránea (solo del documento, en cascada): guardan
el id de su tarjeta, y como las tarjetas que no cambiaron conservan su id, sus preguntas siguen
en su lugar. Una **manual** cuya tarjeta desaparece no se pierde: queda suelta, con su respuesta
escrita o, si no tenía, con el texto de la tarjeta copiado como respuesta. Las **automáticas** se
regeneran: las que salen iguales (misma tarjeta, tipo y pregunta) conservan su repaso y, si se
habían borrado, siguen borradas; las demás se reemplazan (`pdf/PreguntasPrevias.kt`). Lo mismo
pasa al subir `GeneradorPreguntas.VERSION` (con `versiónPreguntas` en cada documento): al abrir
la app, junto con el rearmado, se regeneran las automáticas de los PDFs con una versión anterior.
Así se generaron también las de los PDFs procesados antes de F4.

Limitaciones conocidas:

- Los títulos en MAYÚSCULAS pasan a minúscula inicial y pierden mayúsculas de nombres propios
  ("Facultad de ciencias económicas").
- Un contador en medio de una línea sin palabra de página ni total ("Economía I 5 FCE") no se
  reconoce como contador.
- Un encabezado de unidad que empieza con la etiqueta ("Unidad 3 – Elasticidad") no se quita si
  cada unidad dura menos de 3 páginas.
- Encabezados de capítulo sin número de página: solo se detectan en 5 o más páginas alternadas.
- Notas con número común que el texto no llama, o bloques de notas de número común de más de 6
  renglones, pueden quedar mezclados con el texto.
- Diapositivas muy cargadas (15 renglones o 700 caracteres) se tratan como páginas de texto.
- Fuera de alcance: columnas múltiples, estructura de tablas, fórmulas y apuntes manuscritos.

---

## 4. Estilos de feed ("pieles")

Los mismos datos se muestran de dos formas, **con identidad propia**: nombres, íconos (Material)
y colores de ApunteScroll, sin logos, colores ni nombres de Instagram o X (ver "Marcas" en la
sección 10). La pantalla que aparece al interceptar muestra siempre el nombre y el logo de
ApunteScroll, para que nadie la confunda con la red real.

### Hilo (estilo X)

- Cada publicación es **una tarjeta**. Avatar = color e iniciales o emoji de la materia;
  nombre = materia; `@documento · p. 12`. Donde el feed entra en una sección, la publicación
  lleva el título de la sección.
- Si la sección tiene varias tarjetas, la publicación muestra un botón `3/12` (posición en la
  sección completa); al tocarlo se abre el hilo completo de la sección en esa tarjeta.
- Acciones: ♥ lo sé · 💬 crear pregunta · 🔁 repasar pronto · 🔖 guardar. En una pantalla angosta
  (como la S23) el ♥ va sin el texto "Lo sé", para que entren las cuatro y el `3/12`; TalkBack lo
  lee igual.
- Entre las tarjetas, cada tanto, una pregunta ❓ (sección 6).
- Al interceptar **X**, se abre este estilo.

### Carrusel (estilo Instagram)

- Cada publicación es **una sección**: hasta 10 tarjetas que se deslizan de costado, con puntitos
  abajo, sobre el color de la materia (4:5, sin pasar del 80 % del alto de la pantalla). La
  primera diapositiva de una sección lleva el título arriba del texto. El texto se achica para
  entrar; si ni así entra, se corta y aparece "Seguir leyendo", que abre el hilo en esa tarjeta.
- Arriba, una fila de **historias = materias** (más "Todas" y "Guardadas"). Tocar una filtra el
  feed. Un anillo de color indica que le quedan tarjetas nuevas o repasos vencidos (TalkBack dice
  cuál de las dos).
- Acciones: doble toque = "lo sé" en la diapositiva visible (con TalkBack, es una acción de la
  diapositiva); ♥ = toda la publicación; 💬 crear pregunta y 🔁 repasar pronto = la diapositiva
  visible; 🔖 guardar. ↗ compartir el texto, más adelante.
- Las preguntas ❓ son una publicación aparte, igual que en el Hilo.
- Al interceptar **Instagram**, se abre este estilo.

### Vertical (estilo TikTok), más adelante

Una tarjeta por pantalla completa, letra grande, se pasa deslizando hacia arriba.

---

## 5. Repaso espaciado y armado del feed

### Estados de una tarjeta (Leitner simplificado)

Va en `dominio/Repaso.kt` (Kotlin puro, con un reloj inyectable). Las fechas son **días de
estudio**: un día empieza a las 4 de la mañana, así "en 1 día" quiere decir "mañana" (una tarjeta
vista a las 23 vuelve en la sesión de la tarde siguiente, no 24 horas después) y lo que se estudia
a la 1 de la mañana cuenta para el día anterior.

| Evento | Efecto |
|---|---|
| Se ve en el feed (≥ 1,5 s a la vista) una nueva o una vencida | Misma caja (las nuevas, caja 0). Vuelve mañana. Si no le tocaba (Guardadas, el hilo, el repaso libre), no cambia nada. |
| ♥ "Lo sé" | Sube una caja. Próximo repaso en 1, 3, 7, 16 y 35 días (cajas 1 a 5). |
| Pasa de largo una tarjeta vencida | Sin castigo: es lo mismo que verla, se repite al día siguiente, en la misma caja. |
| 🔁 "Repasar pronto" | Vuelve a la caja 0 (vence ya) y reaparece unas 10 publicaciones más abajo. |
| ♥ en una que ya se sabía (Guardadas, el hilo, el repaso libre) | "Ya no la sé": caja 0, vence ya. |
| Caja 5 | Cuenta como **dominada** en las estadísticas (consultas listas para F5: `TarjetaDao.observarDominadasPorMateria`, `PreguntaDao.observarDominadas`). |

**Deshacer.** Cada tarjeta tocada tiene una sesión mientras vive el feed (`SesionRepaso`): guarda
cómo estaba antes de la primera acción (con la vista de esta sesión ya aplicada) y cada acción se
calcula desde ahí. Por eso deshacer un "Lo sé" vuelve exactamente a la caja y la fecha de antes,
aunque fuera la caja 3 (y "Lo sé" tres veces seguidas no sube tres cajas). 🔁 reemplaza a un "Lo
sé"; ♥ después de 🔁 (cuando la tarjeta reaparece) es "Lo sé" desde la caja 0, y desmarcarlo
vuelve a 🔁; 🔁 otra vez deshace todo. Lo que deshace es la sesión del feed: si se cierra la app,
lo marcado queda como está.

### Armado del feed

1. Se toman las tarjetas de las materias activas (todas o la del filtro; el modo parcial es de F5).
2. **Nuevas** en orden de lectura (documento en el orden en que se importó, sección, tarjeta),
   alternando materias de a una sección, y **repasos vencidos**, el más atrasado primero (los
   vencidos el mismo día quedan casi en orden de lectura y forman carruseles).
3. Se mezclan unas **6 nuevas por cada 4 repasos**, según lo que haya: las nuevas van de a tramos
   enteros (una sección, hasta 10 tarjetas: así un carrusel no queda partido), los repasos se
   reparten para mantener la proporción y, cuando se terminan las nuevas, siguen todos los
   repasos.
4. Cada **5 publicaciones, una pregunta** pendiente si hay (sección 6); las que sobran van al
   final.
5. Las sabidas que todavía no vencen no salen, salvo en Guardadas (sin preguntas) y en el repaso
   libre.
6. Si no queda nada: "Estás al día ✓" con **Repaso libre**: las tarjetas ya vistas del filtro (no
   las nuevas, para no sacarlas de su orden), al azar, con sus preguntas. No toca el repaso salvo
   lo que se marque (ver una tarjeta que no vence no la cambia). Una franja arriba lo explica, con
   "Salir"; cambiar de filtro o actualizar también sale.

### Cómo funciona ahora (F4)

- El feed es una **foto**: se arma al abrir, al cambiar de filtro o de piel, al entrar o salir del
  repaso libre y al actualizar (deslizar hacia abajo, "Actualizar" o "Hay tarjetas nuevas"), y no
  se reacomoda mientras se scrollea. Lo que se marca se ve al instante y se guarda en la base (en
  fila: las escrituras llegan en el orden en que se hicieron). Las únicas excepciones van siempre
  más abajo de lo que se está leyendo: 🔁 y una pregunta recién creada reaparecen unas 10
  publicaciones más abajo, y una pregunta borrada se va.
- Una tarjeta cuenta como **vista** cuando está al menos al 60 % en pantalla durante 1,5 s, con la
  app en primer plano; se cuenta una vez por sesión (también si se vio en el hilo), salvo después
  de 🔁, para que la copia de más abajo cuente. La consulta de la vista solo mueve la fecha si la
  tarjeta vencía, así no pisa un "Lo sé" guardado antes.
- El ♥ se ve lleno si la tarjeta se sabe ("Lo sé" vigente) o si se marcó en esta sesión. En el
  feed normal todas empiezan vacías (las que salen son nuevas o vencidas); en Guardadas, el hilo y
  el repaso libre, las sabidas aparecen llenas.
- Si se terminan de procesar PDFs con el feed abierto aparece "Hay tarjetas nuevas"; si se borra
  un PDF, el feed se recarga solo. Cada vez que se lee la base, la lista vuelve arriba (lo visto ya
  no está, así que arriba está lo próximo por estudiar).
- Lo que se marca en el hilo se ve en el feed. Al cambiar de pestaña, un hilo abierto en Inicio se
  cierra: al volver se ve el feed donde estaba.
- Si otra pantalla (la interceptada) cambió una tarjeta que Inicio tenía tocada, al recargar vale
  la base y la sesión de Inicio se descarta.
- La hora sale de un `Reloj` (en el `Contenedor`). En **debug**, Ajustes > "Reloj del repaso"
  lo adelanta de a un día (o de a siete) para probar los vencimientos sin cambiar la hora del
  teléfono (después hay que deslizar hacia abajo en Inicio), y cada tarjeta y pregunta muestra
  "caja N · cuándo vuelve". En release es la hora del sistema y no hay nada de eso.

---

## 6. Preguntas en el feed (sin IA)

- **Manuales**: 💬 en una tarjeta (Hilo, Carrusel o hilo completo) → escribes la pregunta y, si
  quieres, la respuesta (si no, la respuesta es la tarjeta). Aparece unas publicaciones más abajo
  para responderla al rato, y desde ahí sigue el repaso como cualquier otra. Se editan y borran
  desde el ⋮ de la pregunta.
- **Automáticas** (`dominio/GeneradorPreguntas.kt`, Kotlin puro): se generan al armar las tarjetas
  (también al rearmar, sección 3.4), de a una oración, y como mucho dos definiciones por tarjeta:
  - *Definición*: "El X es / Los X son el / un / lo …" → "¿Qué es el X?"; "Se denomina / llama /
    define como / conoce como X a …" → "¿A qué se denomina X?"; "El X se define como …" → "¿Cómo
    se define el X?"; "El X consiste en …" → "¿En qué consiste el X?"; "X: …" al comienzo de un
    renglón (un glosario, también con viñeta) → "¿Qué significa «X»?" (sin artículo seguro, "¿Qué
    es X?" sonaría mal con "Costos fijos"). La respuesta es la oración entera.
  - *Completar*: la misma oración con el término tapado ("El _____ es el aumento…", con el artículo
    a la vista); la respuesta es el término.
  - Contra los falsos positivos: el término va al comienzo de la oración, con artículo (salvo en el
    glosario y en "se denomina"), hasta 6 palabras, sin puntuación ni palabras que delatan otra
    estructura (que, no, cuando, demostrativos, verbos comunes) y sin ser una palabra genérica ("El
    resultado"); lo que sigue a "es" empieza con un determinante (así "es importante", "es mayor
    que" o "es igual a" no cuentan); se descartan preguntas, exclamaciones, oraciones cortadas o de
    más de 320 caracteres, y en el glosario los rótulos ("Nota:", "Para pensar:", "Ejemplos de…:"),
    las citas ("Keynes sostiene:"), lo que va en mayúsculas salvo una sigla corta ("UNIDAD 3:") y lo
    que lleva números. En los apuntes de ejemplo de las pruebas salen justo las tres definiciones
    que hay. Límite conocido: un nombre propio solo ("Ricardo: …") pasa.
  - Se pueden **apagar** en Ajustes > Preguntas (se siguen generando, solo no se muestran) y
    **borrar de a una** desde el ⋮ (quedan descartadas, para que el rearmado no las reviva).
- En el feed: publicación ❓ (igual en las dos pieles y en la pantalla interceptada) con la
  respuesta oculta → "Ver respuesta" → **La sabía** (sube una caja) / **No la sabía** (caja 0,
  vuelve mañana), con el mismo repaso espaciado que las tarjetas y su propio estado. Tocar otra vez
  la respuesta elegida la deshace; cambiarla vale desde cómo estaba. Debajo dice cuándo vuelve.
- Qué preguntas salen: las vencidas (la más atrasada primero) y después las nuevas en orden de
  lectura. Una automática nueva sale solo si su tarjeta ya se vio (preguntar por lo que ya se
  leyó); las manuales, siempre. Una sola por tarjeta en cada armado (la definición y su
  "completar" no salen juntas).
- En la pantalla interceptada, **responder una pregunta cuenta para el pase** como una tarjeta
  leída (se guarda en el progreso con el id negativo). Es estudiar, y la puerta las muestra entre
  las tarjetas; las pendientes también cuentan en la meta.

---

## 7. Interceptar Instagram y X

| Pieza | Detalle |
|---|---|
| Servicio | `ServicioIntercepcion`, un `AccessibilityService` que escucha solo `typeWindowStateChanged`, con `canRetrieveWindowContent="false"`, `flagDefault` y `isAccessibilityTool="false"`. Recibe el nombre de paquete de **cada** app que pasa a primer plano: no usa `packageNames`, porque sin los eventos del launcher y de las demás apps no se sabría cuándo sales de la red (la visita de "Ir igual", el vencimiento del pase, las llamadas y el corte de bucles dependen de eso). Del evento usa **solo** `packageName`; nunca su texto, clase, ventana, nodos ni `toString()`. Solo recuerda, en memoria, cuál fue la última app al frente. No hace gestos, no pulsa inicio y no hace acciones globales; lo único que hace sobre sí mismo es `disableSelf()`, a pedido del usuario. Sin consentimiento vigente no hace **nada**, aunque Android lo tenga activado. |
| Apps | `com.instagram.android` → Carrusel; `com.twitter.android` (X) → Hilo. Se declaran en `<queries>` solo para mostrar en Ajustes si están instaladas (no se usa `QUERY_ALL_PACKAGES`). La lista va en el código (`Redes.CONOCIDAS`); ampliarla (Instagram Lite, Threads, TikTok) es una versión nueva, con aviso y declaración actualizados. En debug hay una red de prueba (la calculadora), apagada por defecto. |
| Al detectarla | Abre `FeedInterceptadoActivity` directamente encima de la app (sin pulsar inicio antes, por lo aprendido en el Bloqueador), en su propia tarea (`taskAffinity`), `singleTask`, `noHistory`, fuera de Recientes y con `NO_USER_ACTION` (X no pasa a PiP). Un **freno** no descarta eventos: lo que frena lo revisa más tarde. Corta los **rebotes** (la red vuelve encima de la pantalla 3 veces en menos de 2 s, sin pasar por otra app y con la pantalla visible menos de 1 s) con una pausa de 30 s y un aviso. Un **vigía** comprueba a los 1,5 s que la pantalla apareció, reintenta una vez y, con 2 fallos, avisa en Inicio (con el atajo a los permisos de Xiaomi); mientras tanto, los eventos de esa red no relanzan. No se lanza con el teléfono bloqueado o la pantalla apagada (se vuelve a mirar al desbloquear), con una app fijada ni durante una llamada. |
| Al salir | Atrás o cerrar → el inicio del teléfono, nunca de vuelta a la red. Atrás dentro del hilo vuelve al feed. |
| Detector intercambiable | La detección va detrás de interfaces (`DetectorDeApps`, `ReceptorPrimerPlano` y `LanzadorPantalla`): el detector avisa cada paquete al coordinador y le entrega quién puede abrir pantallas. El plan B (sección 10.3) es otra implementación de esas interfaces, sin tocar el coordinador, el motor ni la UI. La lógica (clasificación, reglas, freno, motor, pase, puerta y estados) es Kotlin puro y probado (`intercepcion/reglas/`). |

### Aviso y consentimiento (lo exige Google Play)

Antes de mandar al usuario a Ajustes de accesibilidad, una **pantalla propia y separada** de
cualquier otro aviso explica con exactitud:

- qué lee: **solo el nombre interno de cada app que pasa a la pantalla**, nada de lo que se ve
  ni de lo que se escribe en ella;
- para qué: darse cuenta de que abriste Instagram o X y, con el nombre de las demás apps, saber
  cuándo saliste (para "Ir igual" y para que tus apuntes vuelvan al terminar el pase). Solo
  recuerda la última app y nunca arma una lista de las apps que usas;
- qué guarda: **no guarda qué apps usas**; solo tus elecciones, el progreso y el vencimiento del
  pase, y avisos de funcionamiento. Nada sale del teléfono;
- qué no hace, lo que va a decir Android al activarlo, cómo activarlo y cómo apagarlo;

y pide aceptar con un botón explícito ("Aceptar y activar") o rechazar ("Ahora no"). Si
rechazas, la app sigue funcionando (el feed dentro de la app). Si el servicio ya estaba activado
desde Android sin aceptar el aviso, "Ahora no" lo apaga (`disableSelf()`), y el aviso se abre
solo una vez por proceso. El aviso se puede volver a abrir siempre desde Ajustes > Redes y desde
Inicio: una tarjeta que deja de ofrecerse después de 3 rechazos, y un acceso mínimo y permanente
("Mostrar mis apuntes al abrir Instagram o X") en el estado vacío y al pie del feed. La tarjeta
de Inicio se ve también con Inicio vacío, que es lo que ve el revisor de Google Play. El aviso
tiene versión (`VERSION_AVISO`): si cambia lo que el servicio lee o guarda, se sube y el
consentimiento anterior deja de valer. "Apagar y retirar el permiso", en Ajustes, borra el
consentimiento, el pase y el progreso, y apaga el servicio.

### Modos (en Ajustes, por app)

1. **Pase por tarjetas** (por defecto): para entrar a la red real, lees N tarjetas (15) y ganas
   M minutos (10). Una tarjeta cuenta una vez si estuvo **en foco** (la publicación más visible;
   en el Carrusel, la diapositiva actual con el carrusel quieto) su tiempo de lectura
   (12 ms por carácter, entre 2,5 y 6 s), o si la marcas "lo sé" después de haberla visto. Solo
   cuenta en la pantalla interceptada; el feed de Inicio no suma. Desde F4, responder una pregunta
   también suma una. Con un pase vigente no suma nada. La meta es `min(N, progreso + disponibles)`,
   donde disponibles es lo que queda por estudiar hoy: tarjetas nuevas o vencidas y preguntas
   pendientes (si queda menos, se puede entrar igual, y con todo al día, enseguida; ver o marcar
   "lo sé" sin leer no baja la meta: lo que estaba pendiente al tocarlo sigue contando). El pase es **uno solo,
   compartido** por todas las redes en este modo. Se mide con `elapsedRealtime` (cambiar la hora
   no lo estira) y **termina si reinicias el teléfono**. Cuando vence con la red abierta, el feed
   vuelve enseguida (un temporizador, `VENCER_EN_VIVO`), y un minuto antes aparece un mensaje
   corto ("Te queda 1 minuto de pase").
2. **Reemplazo total**: nunca deja pasar a esa red.
3. **Solo recordatorio**: muestra el feed primero, con un botón "Ir igual" que se activa a los
   5 segundos. Vale por la **visita**: no se pierde por la cortina, el teclado, un permiso o la
   hoja de compartir, y aguanta hasta 30 s en otra app (contestar un WhatsApp y volver). Termina
   si otra app queda más de 30 s al frente, si se apaga la pantalla o si abres ApunteScroll.

Durante una llamada (también de WhatsApp o de Instagram) no se intercepta, y la red queda libre
hasta que salgas de ella, en cualquier modo.

Lo que la app **no** hace, porque Google Play lo prohíbe con la accesibilidad: cambiar ajustes,
impedir que se desactive el servicio o se desinstale la app (nada de "modo estricto" como el del
Bloqueador), ni saltarse controles de seguridad de Android.

### A tener en cuenta

- **Otra app de bloqueo** (como el Bloqueador) con Instagram o X en su lista: las dos apps se
  pelean por la pantalla. Ajustes lo explica con un texto genérico, y si el Bloqueador pasa al
  frente justo después de abrir la pantalla de apuntes, Inicio lo avisa. No se leen las listas
  de servicios de otras apps ni se nombra al Bloqueador en la app. Integrarlas, más adelante.
- En Android 17, con la **Protección avanzada**, Android le quita la accesibilidad a las apps que
  no son herramientas de accesibilidad. La app lo detecta (`AdvancedProtectionManager`, con el
  permiso normal `QUERY_ADVANCED_PROTECTION_MODE`) y lo explica.
- **Pantalla dividida y vista emergente**: la red sigue a la vista en su parte; no se relanza
  (sería un bucle) y se avisa con una franja.
- Un video de X que ya estaba en **PiP** sigue flotando.
- **Compartir hacia Instagram** desde la galería también intercepta (no se distingue sin leer la
  clase de la ventana, que no se lee).
- Durante cualquier **llamada de voz o video por internet** no se intercepta.
- Android 14 o más oculta algunas pantallas a la accesibilidad: si se pasa a una sin pasar por el
  launcher, la "última app" queda vieja y, al vencer el pase, el feed puede aparecer encima (✕
  lleva al inicio). Se mide.
- **Plan C**, si Google pidiera achicar el alcance: `packageNames` con las redes, SystemUI y los
  launchers, perdiendo parte de lo anterior.

---

## 8. Materias, racha y estadísticas

- **Materia**: nombre, color, emoji y fecha de parcial opcional (muestra cuenta regresiva).
- **Filtros**: las historias del Carrusel, un selector en el Hilo y un **modo parcial** en
  Ajustes que deja una sola materia fija.
- **Registro diario**: tarjetas vistas, "lo sé", preguntas respondidas, tiempo en el feed y
  veces que se interceptó una red.
- **Racha** 🔥: días seguidos en que cumples la meta (20 tarjetas por defecto).
- **Perfil** (con aspecto de perfil de red social): racha, tarjetas dominadas, progreso (%) por
  materia y un gráfico de los últimos 14 días.

---

## 9. Arquitectura técnica

### Stack

| Pieza | Versión / elección |
|---|---|
| compileSdk / targetSdk / minSdk | **37.1** / **36** / 26. Google Play exige apuntar a la API 36 desde el 31/8/2026; se compila contra 37.1 porque las versiones actuales de Compose, core, lifecycle y navigation lo exigen (no cambia el comportamiento de la app). |
| Gradle / AGP / Kotlin / KSP | 9.9.2 / 9.5.2 (con Kotlin incorporado: no se aplica `org.jetbrains.kotlin.android`) / 2.4.21 / 2.3.14 |
| UI | Jetpack Compose + Material 3, **edge-to-edge** (obligatorio con target 36) y "atrás predictivo". |
| Base de datos | Room + KSP |
| Trabajo en segundo plano | WorkManager (sin servicio en primer plano) |
| Navegación | Navigation Compose 2.10 con rutas con tipos (`@Serializable`). Cada sección de la barra de abajo es un grafo, así guarda su propia pila de pantallas. |
| PDF → texto | PdfBox-Android |
| OCR | ML Kit Text Recognition (vía Google Play services) |
| Ajustes | SharedPreferences (como el Bloqueador) |
| Publicación | Android App Bundle (`.aab`) firmado con clave de subida + Play App Signing |

En esta PC ya están instaladas las plataformas 36 y 37.1 y build-tools 36.1.0. No hay Android
Studio: se compila con el wrapper de Gradle (ver README).

Un solo módulo `app`, con inyección de dependencias manual (un contenedor en `Application`),
igual que el Bloqueador.

### Paquetes

```
com.apuntescroll
├── datos/         Room: entidades, DAOs, base; ajustes
├── pdf/           extracción (PdfBox), OCR (PdfRenderer + ML Kit), worker de procesamiento, rearmado (con preguntas)
├── dominio/       Kotlin puro y probado: limpieza y corte en tarjetas, repaso (Leitner) y preguntas automáticas
├── feed/          Kotlin puro y probado: orden y mezcla del feed, preguntas y publicaciones de Hilo y Carrusel
├── intercepcion/  servicio de accesibilidad, detector, coordinador y pantalla interceptada
│   ├── reglas/    Kotlin puro y probado: clasificación, reglas, freno, motor, pase, puerta, estados
│   └── ui/        pantalla interceptada, aviso y consentimiento, tarjeta de Inicio, Ajustes > Redes
└── ui/            MainActivity, navegación, biblioteca, feed (Hilo/Carrusel), perfil, ajustes, acerca de y licencias
```

### Modelo de datos (Room)

| Entidad | Campos principales |
|---|---|
| `Materia` | id, nombre, color, emoji, fechaParcial?, creada |
| `Documento` | id, materiaId, título, archivo, páginas, estado (`PENDIENTE`/`EXTRAYENDO`/`ARMANDO`/`LISTO`/`ERROR`), páginasProcesadas, páginasOcr, error, creado, versiónArmado, largoArmado (para rearmar, 3.4), versiónPreguntas (para regenerar las automáticas) |
| `PaginaTexto` | documentoId + número, texto crudo, origen (`TEXTO`/`OCR`). Permite retomar el procesamiento y rearmar las tarjetas. |
| `Seccion` | id, documentoId, orden, título, páginaInicio |
| `Tarjeta` | id, documentoId, seccionId, orden, texto, página, origen (`TEXTO`/`OCR`), caja, próximoRepaso?, vecesVista, últimaVista?, guardada, editada |
| `Pregunta` | id, documentoId (clave foránea, en cascada), tarjetaId? (sin clave foránea, 3.4), tipo (`MANUAL`/`DEFINICION`/`COMPLETAR`), pregunta, respuesta?, caja, próximoRepaso?, descartada (automática borrada), creada |
| `RegistroDia` | fecha, tarjetasVistas, loSe, preguntas, segundosEnFeed, intercepciones |

Los PDFs se copian a la carpeta privada de la app, así siguen disponibles aunque se borre el
original.

La base va por la versión 3, con migraciones automáticas de Room: la 1 → 2 agrega `versiónArmado`
y `largoArmado`; la 2 → 3 agrega la tabla `preguntas` y `versiónPreguntas` (F4). Las dos solo
agregan. Los esquemas quedan en `app/schemas`; `EsquemaBaseTest` revisa que cada versión solo
agregue tablas, columnas e índices, y que las columnas nuevas obligatorias tengan valor por
defecto (no hay pruebas instrumentadas para correr la migración en sí). Antes de publicar se saca
el borrado de la base como red de seguridad y cada cambio lleva su migración.

### Pruebas

- Pruebas locales (JUnit) de `dominio/` y `feed/` (limpieza, corte, orden y mezcla del feed,
  publicaciones, Leitner con reloj fijo, deshacer, preguntas automáticas con sus falsos
  positivos), con textos de ejemplo de apuntes reales, del traspaso de progreso y de preguntas al
  rearmar, y de los esquemas de la base.
- Intercepción: el motor se prueba con secuencias de eventos con reloj (`Escenario`), además de
  la clasificación, las reglas, el freno, el pase, la puerta y los estados del servicio.
- `PoliticaIntercepcionTest` lee el XML del servicio, el manifiesto y el código, y falla si se
  pide de más (contenido de ventanas, gestos, `packageNames`, permisos), si el servicio usa algo
  del evento además del paquete o si se renombra: si falla, hay que revisar el aviso, la
  declaración y el video.
- P1: `ApunteEjemploTest` lee el PDF de ejemplo (sin PdfBox) y lo pasa por el armado;
  `LicenciasTest` compara la lista de licencias con `app/build.gradle.kts`.
- Extracción, OCR y pantallas: pruebas a mano en la S23 con un PDF digital y uno escaneado.

---

## 10. Publicación en Google Play

### 10.1 Requisitos y cómo los cumplimos

| Requisito | Qué implica para ApunteScroll |
|---|---|
| **Cuenta de desarrollador** | **Personal** (ver 10.5). Pago único de US$25 con tarjeta de crédito o débito (no prepaga); si los datos de identidad no son válidos, no se devuelve. Hay que ser mayor de 18. Verificación: DNI (o pasaporte), comprobante de domicilio de los últimos 90 días que coincida exacto con el perfil de pagos, correo y teléfono de contacto y correo de desarrollador. |
| **Verificación de dispositivo** (cuentas personales) | Probar que tienes un Android físico, sin root, con Android 10 o más, desde la app Play Console. La S23 sirve. |
| **Estado de comerciante** ("trader", desde nov. 2026) | Toda cuenta nueva declara al crearse si es comerciante según las leyes de la UE y el Reino Unido. Una app gratis, sin anuncios ni compras, y hecha como estudiante es en principio **no comerciante**. Si te declaras comerciante, tu dirección y tu teléfono pasan a ser públicos. |
| **Cuenta inactiva** | Una cuenta con más de un año que nunca envió una app a revisión se cierra, sin devolver los US$25. Conviene crearla cuando falte poco para F3, no mucho antes. |
| **Prueba cerrada** (cuentas personales creadas después del 13/11/2023) | Antes de poder publicar en producción: una prueba cerrada con **al menos 12 testers** inscritos **14 días seguidos** al momento de pedir el acceso. Un tester que sale antes de los 14 días no cuenta, y si vuelve a entrar, empieza de cero. La prueba interna **no** cuenta. Después se pide el acceso a producción con un formulario (cómo fue reclutar, si usaron todas las funciones, qué opinaron, qué cambiaste); la revisión suele tardar hasta 7 días y puede pedir más prueba si hubo "poco uso". Ver 10.6. |
| **API objetivo 36** (desde el 31/8/2026) | `targetSdk = 36`, con sus cambios: edge-to-edge obligatorio y "atrás predictivo". |
| **Formato** | Android App Bundle (`.aab`), firmado con una clave de subida que se guarda **fuera del repo**; Google firma la versión final (Play App Signing). |
| **Páginas de memoria de 16 KB** | Las apps con target 35 o más tienen que soportarlas en dispositivos de 64 bits. PdfBox es Java puro; para ML Kit se usa la variante de Play services. Se comprueba en el *App Bundle Explorer* de Play Console ("Supports 16 KB"). |
| **Accesibilidad** (no es una herramienta de accesibilidad) | No se puede marcar `isAccessibilityTool`. Hace falta: (1) **declaración en Play Console**: se marca "Funcionalidades de la app" y se responde **No** a recopilar o compartir datos con la API (nada sale del teléfono), más un **video** (10.2); (2) mencionar el uso de accesibilidad en la **ficha** de Play, nombrando las redes solo de forma descriptiva: "ApunteScroll usa la API de servicios de accesibilidad solo para detectar cuándo abres las redes sociales que elegiste y mostrarte tus apuntes en su lugar. No lee el contenido de la pantalla y esa información no sale de tu teléfono. ApunteScroll no está afiliada a esas redes.", con el mensaje del último minuto de pase en la descripción; (3) el **aviso y consentimiento** dentro de la app (sección 7); (4) explicar por qué no alcanza una API más acotada (10.3): el formulario de una app que no es herramienta no tiene un campo para eso, así que el argumento va en la ficha y, si hace falta, en una apelación. Si cambia el uso, se vuelve a declarar. |
| **Política de privacidad** | URL pública. Se publica desde este repo con GitHub Pages (`docs/privacidad.md`, `https://pdpuntillo.github.io/ApunteScroll/privacidad`), con una sección de accesibilidad que dice lo mismo que el aviso, y un enlace dentro de la app (`url_privacidad`): en el aviso, en Ajustes > Redes y en Ajustes > Acerca de. Tiene que nombrar a la app y dar un contacto (`[CORREO DE CONTACTO]`, a completar). |
| **Seguridad de los datos** | Formulario en Play Console. Los apuntes no salen del teléfono, pero **ML Kit (variante de Play services) envía a Google** información del dispositivo y de la app, métricas de rendimiento y códigos de error, con identificadores del dispositivo y de la instalación, para diagnóstico y analítica ([divulgación de ML Kit](https://developers.google.com/ml-kit/android-data-disclosure)). Respuestas: recopila datos **sí** (por el SDK); tipos "ID del dispositivo u otros" y "Información y rendimiento de la app > Diagnóstico"; se comparten **no**; finalidad analítica; cifrados en tránsito; no opcionales. Revisar la página de ML Kit al completar el formulario, porque cambia con cada versión. La política de privacidad tiene que decir lo mismo. |
| **Contenido de la app** | Cuestionario de clasificación por edad, público objetivo **mayores de 18** (universitarios; evita la política de Familias), sin anuncios. |
| **Marcas y suplantación** | Nombre e ícono propios. Sin logos, colores ni capturas de Instagram o X. En la ficha, las redes se nombran solo de forma descriptiva ("cuando abres tus redes sociales…"), nunca como si fuera una app oficial. |
| **Ficha de la tienda** | Ícono de 512×512, gráfico destacado de 1024×500, al menos 2 capturas de teléfono, descripción corta (80 caracteres) y completa (4000). |

Aparte: la **verificación de desarrolladores de Android** (empieza el 30/9/2026 en cuatro países
y llega a todo el mundo en 2027) afecta a las apps que se instalan por APK, como el Bloqueador.
Para ApunteScroll alcanza con la verificación de la cuenta de Play Console.

### 10.2 Video para la declaración de accesibilidad

Grabación de pantalla en la S23 (subida a YouTube como "no listado", sin pedir inicio de sesión
y con subtítulos que expliquen cada paso, por ejemplo "el servicio solo lee el nombre de la app
en primer plano"), en este orden:

1. Instalación limpia: abrir la app.
2. La tarjeta de Inicio → el aviso (desplazarlo despacio, con todo el texto visible) → **Ahora no**.
3. Mostrar que la app funciona igual (el feed dentro de la app).
4. Ajustes > Redes > "Ver cómo funciona" → el aviso de nuevo → **Aceptar y activar** → el
   interruptor de Accesibilidad de Android.
5. La función principal: abrir Instagram y que aparezca el Carrusel de apuntes.

(El rechazo va antes de aceptar: con el consentimiento ya dado, el aviso muestra solo
"Entendido". Otra forma: grabar "Apagar y retirar el permiso" y volver a abrir el aviso.)

### 10.3 Por qué accesibilidad, y plan B

La política pide usar APIs más acotadas cuando alcancen. La alternativa sería consultar
`UsageStatsManager` cada segundo para saber qué app está en primer plano. Eso ve todas las apps,
necesita un servicio en primer plano corriendo todo el tiempo (con su propia declaración,
`specialUse`, y su video), gasta batería, reacciona con retraso y, además, para abrir la
pantalla encima hace falta el permiso de superposición. La accesibilidad avisa al instante, con
solo el nombre del paquete y sin servicio extra. Ese es el argumento para la declaración.

Si Google rechaza la declaración, se cambia la implementación de `DetectorDeApps` y
`LanzadorPantalla` por la de `UsageStatsManager` + superposición, sin tocar el resto de la app.
Antes de quitar la declaración hay que publicar un bundle **sin el servicio en todas las
pistas**. Plan C, antes del B: `packageNames` con las redes, SystemUI y los launchers.

### 10.4 Calendario de publicación

1. Al terminar **F3** (MVP): crear la cuenta (si no existe), completar la configuración de la
   app (ficha, política de privacidad, clasificación, seguridad de los datos, declaración de
   accesibilidad y video). Google exige completar la configuración antes de abrir la prueba
   cerrada.
2. Prueba **interna** solo con tu propia cuenta, para revisar que todo funcione. Los testers
   **no** entran acá: quien se inscribe en una prueba interna deja de poder entrar a la cerrada.
3. **Prueba cerrada** con 15–20 testers durante al menos 14 días. Mientras tanto se desarrollan
   F4 y F5, y se suben actualizaciones a la misma prueba.
4. Solicitud de acceso a **producción**, con lo aprendido en la prueba.

Las versiones de prueba cerrada también pasan por revisión, así que lo más probable es que la
declaración de accesibilidad se revise ahí. Hay que tenerla lista antes del paso 3.

### 10.5 Cuenta personal u organización

| | Personal | Organización |
|---|---|---|
| Para quién (según Google) | Uso personal: estudiantes, aficionados, desarrolladores amateurs. | Empresas u organizaciones con actividad comercial, profesional o de gobierno. |
| Obligatoria para | — | Apps financieras, de salud, que usan `VpnService` o de gobierno. ApunteScroll no entra en ninguna. |
| Costo y funciones | US$25 una vez. Mismas funciones; puede cobrar o vender. | Igual. |
| Requisitos extra | DNI + comprobante de domicilio; verificación de dispositivo. | **Número D-U-N-S** (gratis, hasta ~30 días; en Argentina lo gestiona CIAL D&B y no está claro si se lo dan a un monotributista), documento de la organización (Constancia de inscripción de CUIT, certificado de vigencia o extracto del registro), **sitio web verificado** y teléfono verificado. |
| Prueba de 12 testers × 14 días | **Sí.** | No (Google la limita a cuentas personales). |
| Qué se ve en Google Play | Nombre legal, país y correo de desarrollador. La dirección completa solo si cobras en Play o te declaras comerciante. | Nombre legal, D-U-N-S, dirección legal, correo y **teléfono** de desarrollador. |
| Cambiar después | Se puede pasar a organización (cuenta verificada, web verificada y D-U-N-S). | No se puede volver a personal. |

**Decisión: cuenta personal.** Eres justo el caso para el que Google la pensó, no necesitas
empresa ni D-U-N-S, y muestra menos datos tuyos. Si en el futuro ApunteScroll se convierte en
un emprendimiento, la cuenta se puede pasar a organización. El costo es la prueba con 12
testers (10.6).

### 10.6 Cómo conseguir los testers

Lo que dice Google: los testers necesitan una cuenta de Google (la misma que usan en Play Store),
se agregan por lista de correos o por un Google Group (`@googlegroups.com`) y cada uno se
inscribe con un enlace. La app tiene que estar disponible en su país (Argentina). Google
recomienda reclutar entre conocidos (nombra a los compañeros de estudio), pedir que usen
muchas funciones, dar un canal de opiniones y avisarles que tienen que quedarse 14 días.

Plan:

1. **Reclutar 15–20 personas**, no 12, para tener margen: compañeros de cursada, grupos de
   WhatsApp de las materias, el centro de estudiantes, amigos y familia con Android. La app les
   sirve de verdad para estudiar, así que el uso va a ser real (es lo que Google mira).
2. Juntar sus correos de Google mientras se desarrolla F1–F3 (hay tiempo).
3. Crear un **Google Group** (`apuntescroll-testers@googlegroups.com`) y un **grupo de
   WhatsApp** para avisos y opiniones. En la prueba cerrada se configura un formulario de
   opiniones (Google Forms) que aparece en la página de inscripción.
4. Instrucciones para cada tester: inscribirse con la misma cuenta de Play Store, instalar,
   **no salir de la prueba**, subir al menos un apunte de una materia y usarla varias veces por
   semana.
5. Revisar cada tanto que el número de inscritos no baje de 12.

No conviene usar los grupos de "intercambio de testers" ni pagar servicios de testers: Google no
tiene una postura publicada, pero castiga la actividad falsa, y una cuenta cerrada no se
recupera.

---

## 11. Fases

Cada fase termina con una versión que se puede instalar y probar en la S23.

| Fase | Qué incluye | Lista cuando… |
|---|---|---|
| **F0. Base** ✅ | Proyecto Android con target 36, edge-to-edge, tema, barra de navegación con secciones vacías, Ajustes con el largo de tarjeta, README con cómo compilar. | La versión debug abre en la S23 ✓. |
| **F1. PDF → tarjetas** ✅ | Materias, importar PDFs, worker con texto + OCR, limpieza y corte, biblioteca con progreso, lista de tarjetas por documento, ver la página original. | Un PDF digital y uno escaneado tuyos quedan en tarjetas legibles ✓ (65 páginas → 423 tarjetas; libro escaneado de 176 páginas → 3102 tarjetas, OCR en unos 2 min). |
| **F2. Feed** ✅ | Pieles Hilo y Carrusel, "lo sé", guardar, marcar vistas, historias/filtro por materia, hilo completo de una sección, rearmado cuando cambia el armado. | Scrolleas tus apuntes en los dos estilos ✓. |
| **F3. Intercepción** | Servicio de accesibilidad, aviso y consentimiento, pantalla interceptada, modos y pases. Implementada (falta la prueba en la S23). | Abrir Instagram muestra el Carrusel y abrir X muestra el Hilo, y los escenarios de la prueba manual (README, "Probar la intercepción") están anotados en la sección 14. |
| **P1. Publicación (prueba)** | Clave de subida, activar R8 en la versión release (y probarla con un PDF digital y uno escaneado), pantalla de licencias de código abierto, política de privacidad (y su URL en la app, `url_privacidad`), ficha, formularios de Play Console, declaración y video, prueba cerrada. Además, **antes de la primera subida**: un **apunte de ejemplo** (un PDF propio en `assets/`, importado por el flujo normal desde "Probar con un apunte de ejemplo" en Inicio y Biblioteca vacías, con `ArchivosPdf.copiarAsset` y `RepositorioApuntes.importarEjemplo()`), para que el revisor y el video no vean el feed vacío; las instrucciones en "Acceso a la app" de Play Console; y la aclaración de que ApunteScroll no está afiliada a Instagram ni a X en un "Acerca de" dentro de la app. **Hecho (parte local)**: ver "P1: qué quedó hecho" abajo. | La prueba cerrada está abierta con 12+ testers. |
| **F4. Repaso y preguntas** | Leitner, mezcla del feed, preguntas manuales y automáticas, "Estás al día" con repaso libre. Implementada (falta la prueba en la S23). | Las tarjetas que marcas vuelven en las fechas correctas. |
| **F5. Racha y estadísticas** | Registro diario, metas, perfil, gráfico. Las intercepciones se cuentan con `CoordinadorIntercepcion.alInterceptar` (solo los lanzamientos que no son reintentos, sin repetir la misma red dentro de 3 s). Guardarlas cambia lo que guarda la intercepción: subir `VERSION_AVISO` a 2, actualizar el aviso y la política, y revisar la declaración. | La racha y el progreso por materia se ven bien después de unos días de uso. |
| **F6. Pulido** | Editar tarjetas (corregir OCR), copia de seguridad (exportar e importar un .zip), modo oscuro, ícono final. | — |
| **P2. Producción** | Solicitud de acceso a producción y lanzamiento. | ApunteScroll está en Google Play. |

**MVP = F0 a F3**: ya reemplaza a Instagram y X con tus apuntes. F4 y F5 se hacen mientras
corre la prueba cerrada.

### P1: qué quedó hecho

- **R8** en el release (`isMinifyEnabled` e `isShrinkResources`): sin advertencias ni
  `missing_rules.txt`; el APK pasó de 20,1 MB a 8,6 MB. Las reglas propias son pocas
  (`proguard-rules.pro`): las librerías traen las suyas. Falta probarlo en la S23 (sección 14).
- **Firma**: `signingConfig` "subida" que lee `keystore.properties` (en la raíz, ignorado por git)
  solo si existe; si no, el release sale sin firmar. Probado con la clave de debug. La clave no se
  creó: los pasos están en el README ("Firmar para Google Play").
- **Licencias de código abierto** (Ajustes > Acerca de): lista generada de la caché de Gradle
  (`tools/licencias/generar.py` → `assets/licencias/`), con versión y licencia de cada librería
  del release (también las transitivas, como PdfBox y Bouncy Castle), los textos de Apache 2.0 y
  de Bouncy Castle, enlaces a los términos de Google (Play services, ML Kit) y los avisos de
  terceros que traen adentro los AAR de Google. Sin plugins: el oss-licenses de Google agrega una
  activity con AppCompat y textos en inglés, y AboutLibraries un plugin más; alcanza con un
  generador propio, y `LicenciasTest` avisa si la lista queda vieja.
- **Acerca de**: versión, qué es, qué pasa con los datos, la aclaración de marcas (no afiliada a
  Instagram, Meta, X ni Twitter) y los enlaces a la política y a las licencias.
- **Política de privacidad** en `docs/privacidad.md` (más `docs/_config.yml`), con lo mismo que
  el aviso y lo que envía ML Kit; `url_privacidad` ya tiene la URL.
- **Apunte de ejemplo**: `assets/apunte-ejemplo.pdf` (3 páginas, "Cómo estudiar mejor", con 7
  títulos numerados), generado por `tools/apunte-ejemplo/generar.py`. "Probar con un apunte de
  ejemplo" en Inicio vacío y Biblioteca vacía lo importa en la materia "Ejemplo" (💡, ámbar) por el
  flujo normal; no se importa dos veces (título + candado). `ApunteEjemploTest` lo pasa por el
  armado.
- **Borradores para Play Console** en `docs/play/` (no se publican): ficha, formularios (seguridad
  de los datos, clasificación, público, anuncios, declaración de accesibilidad con el motivo),
  acceso a la app y guion del video.

### P1: qué falta (solo lo puedes hacer tú)

1. Probar el **release** en la S23 (README, "Probar el release en la S23") y anotar el resultado en
   la sección 14.
2. Crear la **clave de subida** con `keytool`, guardarla fuera del repo con copia de seguridad, y
   crear `keystore.properties` (README, "Firmar para Google Play").
3. Completar `[CORREO DE CONTACTO]` en `docs/privacidad.md` (y revisar la fecha de vigencia), y
   **activar GitHub Pages** (Settings > Pages > rama `main`, carpeta `/docs`). Comprobar que
   `https://pdpuntillo.github.io/ApunteScroll/privacidad` abre.
4. Crear la **cuenta personal** de Google Play (US$25), verificar identidad y dispositivo, y
   declararte no comerciante (10.1, 10.5).
5. Crear la app en Play Console, completar la ficha (con ícono, gráfico destacado y capturas con
   el apunte de ejemplo) y los formularios con los borradores de `docs/play/`, revisando antes las
   páginas de Google, que cambian.
6. Grabar el **video** (`docs/play/video-declaracion.md`), subirlo a YouTube como no listado y
   cargar la declaración de accesibilidad.
7. `bundleRelease`, subir el `.aab` a la **prueba interna**, probarla, y después abrir la **prueba
   cerrada** con los testers (10.4, 10.6).

### Qué tienes que hacer tú (en paralelo)

- Ir juntando **15–20 testers** con Android (sección 10.6).
- Hacia el final de F3: crear la **cuenta personal** de Google Play (US$25), verificar identidad
  y dispositivo, y declararte no comerciante.

---

## 12. Ideas para después (fuera de alcance ahora)

- Piel **Vertical** (TikTok) e interceptar TikTok.
- **IA opcional** con la API de Claude y la API key de cada usuario: resúmenes, hilos y
  preguntas generados. Costo estimado por cada 100 páginas: ~US$0,08 con Haiku 5.5,
  ~US$1,60 con Sonnet 5.5 y ~US$3,20 con Opus 5.5 (la mitad con Batch).
- Soporte para **apuntes manuscritos**.
- **Nube y compartir** apuntes con compañeros (cuentas + backend). Implicaría la política de
  contenido generado por usuarios de Google Play.
- Integración con el **Bloqueador**.
- Versión para PC (extensión de navegador que reemplaza el feed de instagram.com y x.com).

---

## 13. Riesgos y limitaciones conocidas

| Riesgo | Mitigación |
|---|---|
| Google Play **rechaza la declaración de accesibilidad**. | Aviso y video bien hechos, alcance mínimo (solo el paquete); plan B con `UsageStatsManager` (10.3). |
| La prueba cerrada no llega a 12 testers o Google la considera con **poco uso**. | Reclutar de más (15–20) y pedirles que usen la app de verdad durante los 14 días. |
| PDFs con columnas, tablas o fórmulas: el texto sale desordenado o con símbolos sueltos. | Botón para ver la página original; editar tarjetas (F6). |
| OCR lento en documentos largos (~0,5–1,5 s por página). | Worker en segundo plano por tandas, con el avance a la vista ("Leyendo páginas: 12 de 40"). |
| Instagram o X cambian de paquete o de comportamiento. | La lista va en el código (`Redes.CONOCIDAS`): se amplía con una versión nueva (aviso, `<queries>` y declaración). |
| Android sigue restringiendo la accesibilidad (por ejemplo, la Protección avanzada de Android 17). | Detectar el servicio apagado y explicarlo; el feed dentro de la app sigue funcionando. Si el permiso `QUERY_ADVANCED_PROTECTION_MODE` diera problemas, se saca y queda el texto genérico de "se apagó". |
| Instagram y X mandan pocos eventos al navegar por dentro (Reels): el pase no se corta a tiempo. | Vencimiento en vivo con un temporizador (`VENCER_EN_VIVO`). Se mide en la calibración (14). |
| El vencimiento en vivo abre el feed encima de otra app porque la "última app" quedó vieja (pantallas que Android 14+ oculta a la accesibilidad). | Pasa por las mismas reglas y ✕ lleva al inicio. Si aparece en la calibración o lo reportan testers, `VENCER_EN_VIVO = false`. |
| Google Play cuestiona que el servicio reciba los eventos de todas las apps, o pide "una API más acotada". | Aviso exacto y visible con Inicio vacío, video completo y alcance mínimo vigilado por `PoliticaIntercepcionTest`. Plan C (`packageNames`) y plan B detrás de `DetectorDeApps`. |
| `AudioManager.mode` no refleja una llamada de Instagram, o una app lo deja trabado en "comunicación": la intercepción dejaría de actuar sin avisar. | Prueba en la S23 (14). Si falla, se saca la frase del aviso y se acepta el límite. |
| El aviso de desbloqueo (`USER_PRESENT`) no llega o llega tarde. | Se revisa cada 500 ms durante 10 s después de encender la pantalla. |
| Lista de transitorios (ventanas que no son "salir de la red") incompleta en One UI. | El error solo agrega recordatorios de más. Se ajusta con la calibración. |
| Xiaomi, Redmi o POCO no dejan abrir la pantalla encima. | Vigía, reintento y aviso con el atajo a sus permisos. Lo tienen que confirmar testers con esas marcas. |
| Pelea con el Bloqueador sin detección (si pulsa inicio sin llegar a mostrarse). | Texto fijo en Ajustes. La prueba manual dice qué pasa en realidad. |
| El Toast del último minuto no aparece desde segundo plano en algún Android. | El pase funciona igual. |
| One UI no resalta el servicio en Accesibilidad, o el camino tiene otro nombre. | Pasos escritos en el aviso; se ajustan con lo que dé la prueba. |
| La primera intercepción después de una actualización espera el rearmado de las tarjetas. | La puerta muestra "Preparando tus tarjetas…" con "Cerrar" disponible. Se mide. |
| Cada intercepción relee todas las tarjetas (hoy unas 3500) en un `FeedViewModel` nuevo. | Se mide el tiempo hasta la primera tarjeta ("Displayed"); si pasa de ~500 ms, se cachea la última lectura en el Contenedor. |
| `noHistory` cierra el feed con la pantalla apagada (no es lo esperado en AOSP). | El progreso queda guardado; solo se reinicia la cuenta de 5 s. |
| La pausa contra bucles deja 30 s libres si un fabricante devuelve la red arriba una y otra vez. | Solo cuenta sin otra app en el medio y con la pantalla visible menos de 1 s, y se avisa en Inicio. No es una medida antitrampa: el servicio siempre se puede apagar. |
| El revisor o el video ven el feed vacío. | La puerta deja entrar con meta 0. "Probar con un apunte de ejemplo" en Inicio y Biblioteca vacías, y las instrucciones de `docs/play/acceso-app.md`. |
| R8 saca algo que se usa por reflexión y el release falla donde el debug anda. | Las librerías traen sus reglas y el build no deja advertencias; igual, prueba del release en la S23 antes de cada subida, y `mapping.txt` para leer los errores. |
| Se renombra `ServicioIntercepcion` después de publicar: se apagaría en todos los teléfonos. | Comentario en el manifiesto y una prueba de política que lo nombra. |
| La notificación de Android de las 24 h asusta al usuario. | Se anticipa en el aviso. |
| Compartir hacia Instagram desde la galería intercepta. | Se acepta. La única salida sería leer la clase de la ventana, que cambia el aviso y la declaración. |
| Las preguntas automáticas sacan algo que no es una definición, o se pierden definiciones con otra forma. | Reglas estrictas con pruebas de falsos positivos; se borran de a una o se apagan en Ajustes. Con lo que se vea en la S23 y en la prueba cerrada se ajustan las listas y se sube `GeneradorPreguntas.VERSION`. |
| Demasiadas preguntas o repasos tapan lo nuevo. | Proporción 6 a 4, una pregunta cada 5 publicaciones y una por tarjeta; las automáticas solo de tarjetas ya vistas. Se ajusta con el uso. |
| Si se cambia la hora del teléfono, el repaso se adelanta o se atrasa. | Se acepta (como en cualquier app de repaso). El pase no se ve afectado (`elapsedRealtime`). |

---

## 14. Pendientes

- Probar el feed con letra grande y con TalkBack ("Seguir leyendo", acciones de las
  diapositivas y de las historias).
- Rearmar las tarjetas al cambiar el largo en Ajustes (hoy vale solo para los PDFs nuevos); el
  progreso de las tarjetas se perdería casi todo, así que pediría confirmación.
- Reclutar testers (10.6).
- **P1 en la S23**: probar la versión release (con R8) según el README ("Probar el release en la
  S23"): apunte de ejemplo, un PDF digital y uno escaneado, Acerca de y licencias, y el escenario
  37 de la intercepción. Anotar acá si algo falla solo en release.
- **F4 en la S23**: correr los escenarios de "Probar el repaso y las preguntas" (README) y anotar
  acá cada resultado, en especial: que las fechas de vuelta sean las de la tabla de la sección 5
  (con el reloj de debug), deshacer en cajas altas, 🔁 en las dos pieles y desde el hilo, las
  preguntas automáticas de los dos PDFs reales (cuántas salen y cuántas sobran), TalkBack en la
  pregunta ❓ y el ♥ sin texto en la S23.
- **F3 en la S23**: correr los escenarios de "Probar la intercepción" (README) y anotar acá cada
  resultado, en especial la **calibración** (cada cuánto mandan eventos Instagram y X por dentro,
  y qué paquetes de One UI hay que sumar a `ClasificadorPaquetes.TRANSITORIOS`; decide
  `VENCER_EN_VIVO`) y lo marcado **[verificar en la S23]** en el código y los textos: el paquete
  de la calculadora de Samsung, el camino exacto en One UI 8.5 y si resalta el servicio, las
  palabras de los diálogos de Android (`aviso_android`), el modo de audio en llamadas y
  videollamadas de Instagram (`aviso_no_hace`), que `USER_PRESENT` llegue con
  `RECEIVER_EXPORTED`, el Toast desde segundo plano (también en la API 37), que `noHistory` no
  cierre el feed con la pantalla apagada, que `QUERY_ADVANCED_PROTECTION_MODE` quede concedido y
  el texto de la notificación de las 24 h.

---

## Fuentes (Google Play, consultadas el 23/11/2026)

- [Uso de la API AccessibilityService](https://support.google.com/googleplay/android-developer/answer/10964491)
- [Permisos y APIs que acceden a información sensible](https://support.google.com/googleplay/android-developer/answer/16909972) (vista previa de la política de 2027)
- [Permisos y APIs que acceden a información sensible, texto vigente](https://support.google.com/googleplay/android-developer/answer/16558241)
- [Políticas del Programa para Desarrolladores](https://support.google.com/googleplay/android-developer/answer/17190352)
- [Requisitos de prueba para cuentas personales nuevas](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Elegir el tipo de cuenta de desarrollador](https://support.google.com/googleplay/android-developer/answer/13634885)
- [Información requerida por tipo de cuenta](https://support.google.com/googleplay/android-developer/answer/13628312)
- [Verificación de identidad y documentos (Argentina)](https://support.google.com/googleplay/android-developer/answer/15633622?co=GENIE.CountryCode%3DAR)
- [Verificación de dispositivo](https://support.google.com/googleplay/android-developer/answer/14316361)
- [Cambiar de cuenta personal a organización](https://support.google.com/googleplay/android-developer/answer/16260648)
- [Estado de comerciante (trader)](https://support.google.com/googleplay/android-developer/answer/17594752)
- [Cuentas inactivas](https://support.google.com/googleplay/android-developer/answer/11605267)
- [Configurar pruebas abiertas, cerradas e internas](https://support.google.com/googleplay/android-developer/answer/9845334)
- [Requisitos de nivel de API objetivo](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Compatibilidad con páginas de 16 KB](https://developer.android.com/guide/practices/page-sizes)
- [Restricciones para abrir actividades desde segundo plano](https://developer.android.com/guide/components/activities/background-starts)
- [Verificación de desarrolladores de Android](https://developer.android.com/blog/posts/android-developer-verification-rolling-out-to-all-developers-on-play-console-and-android-developer-console)

Consultadas el 1/12/2026 para los borradores de P1 (`docs/play/`):

- [Formulario de Seguridad de los datos](https://support.google.com/googleplay/android-developer/answer/10787469)
- [Divulgación de datos de ML Kit en Android](https://developers.google.com/ml-kit/android-data-disclosure) (modificada el 14/5/2025)
- [Política de Datos del usuario](https://support.google.com/googleplay/android-developer/answer/10144311)
- [Política de metadatos](https://support.google.com/googleplay/android-developer/answer/9898842)
- [Crear la ficha de la tienda](https://support.google.com/googleplay/android-developer/answer/9859152)
- [Acceso a la app para la revisión](https://support.google.com/googleplay/android-developer/answer/15748846)
- [Público objetivo y contenido](https://support.google.com/googleplay/android-developer/answer/9867159)
