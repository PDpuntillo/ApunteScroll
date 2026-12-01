---
title: Política de privacidad de ApunteScroll
lang: es-AR
---

# Política de privacidad de ApunteScroll

**Vigente desde el 1 de diciembre de 2026.**

ApunteScroll es una app para Android que convierte tus PDFs de estudio en tarjetas para scrollear
y, si vos lo activás, te muestra tus apuntes cuando abrís Instagram o X. Esta política explica qué
datos usa la app, dónde quedan y qué podés hacer con ellos. La publica el desarrollador de
ApunteScroll, el mismo que figura en su ficha de Google Play.

## En pocas palabras

- **Tus apuntes no salen de tu teléfono.** Los PDFs que importás, su texto, las tarjetas y lo que
  marcás en ellas se guardan solo en la carpeta privada de la app.
- **No hay cuentas ni servidor propio.** La app no te pide registrarte, no tiene publicidad y no
  usa servicios de analítica propios.
- **El servicio de accesibilidad es opcional** y solo recibe el nombre de la app que pasa a la
  pantalla. No lee lo que ves ni lo que escribís.
- **La única información que sale del teléfono** son los datos de diagnóstico que envía a Google
  el reconocimiento de texto (ML Kit), que se explican más abajo.

## 1. Tus apuntes y tu progreso

Cuando importás un PDF, la app hace una copia en su carpeta privada (así sigue disponible aunque
borres el original), extrae el texto de cada página y lo corta en tarjetas. Las páginas escaneadas
se leen con reconocimiento de texto **en el mismo teléfono**: las imágenes de tus páginas no se
envían a ningún lado.

En el teléfono quedan guardados:

- las copias de tus PDFs, el texto de cada página y las tarjetas;
- tus materias (nombre, color y emoji);
- lo que hacés con las tarjetas: cuáles viste, cuáles marcaste con «Lo sé», cuáles guardaste y
  cuándo te toca repasar cada una;
- las preguntas que escribís sobre tus tarjetas, las que la app arma a partir del texto de tus
  apuntes y cómo las respondiste;
- tus elecciones en Ajustes (por ejemplo, el largo de las tarjetas y el estilo del feed).

Nada de esto se envía al desarrollador ni a terceros, y la app no lo incluye en las copias de
seguridad de Android: queda solo en tu teléfono.

## 2. El servicio de accesibilidad (intercepción de redes)

Es **opcional**. Si no lo activás, la app funciona igual: tus apuntes y el feed siguen ahí. Antes
de activarlo, la app te muestra un aviso con esta misma información y te pide que lo aceptes.

**Qué lee.** Solo el nombre interno de cada app que pasa a la pantalla (por ejemplo,
`com.instagram.android`): Android se lo avisa a ApunteScroll cada vez que cambiás de app. No ve lo
que hay en la pantalla, ni lo que escribís, ni tus mensajes o contraseñas.

**Para qué lo usa.** Para darse cuenta de que abriste Instagram o X y mostrarte tus apuntes
encima. Con el nombre de las demás apps sabe si saliste de Instagram o X: por ejemplo, para que
«Ir igual» valga hasta que te vayas, o para que tus apuntes vuelvan cuando se termina el pase.
Solo recuerda, en memoria, cuál fue la última app que abriste, y nunca arma una lista de las apps
que usás.

**Qué guarda y qué comparte.** Nada de lo que recibe el servicio sale de tu teléfono ni se
comparte con nadie. En el teléfono, la intercepción guarda solo lo que elegís en Ajustes, qué
tarjetas leíste para ganar el pase, hasta qué hora te dura el pase, cuándo aceptaste el aviso (y
cuántas veces dijiste «Ahora no») y avisos de funcionamiento (por ejemplo, si la pantalla de
apuntes no llegó a aparecer o si otra app la tapó). No guarda qué apps usás.

**Qué no hace.** No toca la pantalla ni aprieta nada por vos, no cambia ajustes del teléfono y no
te impide apagar el servicio ni desinstalar la app. Solo abre su propia pantalla de apuntes y,
cuando te queda 1 minuto de pase, te avisa con un mensaje corto.

**Cómo apagarlo.** Cuando quieras, desde Ajustes de ApunteScroll («Apagar y retirar el permiso»,
que además borra el consentimiento, el pase y su progreso) o desde Accesibilidad en los ajustes de
Android.

## 3. Reconocimiento de texto (ML Kit, de Google)

Para leer las páginas escaneadas, ApunteScroll usa ML Kit Text Recognition, que funciona a través
de los servicios de Google Play. El reconocimiento se hace en el teléfono, pero **ML Kit envía a
Google datos de diagnóstico y de uso**, según lo que Google publica en su
[página de datos de ML Kit](https://developers.google.com/ml-kit/android-data-disclosure):

- información del dispositivo (fabricante, modelo, versión de Android) y de la app (nombre del
  paquete y versión);
- un identificador del dispositivo e identificadores por instalación;
- métricas de rendimiento (por ejemplo, cuánto tardó), la configuración usada (por ejemplo, el
  formato y la resolución de la imagen) y el tamaño de la entrada y la salida;
- el tipo de evento (por ejemplo, la descarga del modelo o un reconocimiento) y los códigos de
  error.

Según Google, esos datos se usan para diagnóstico y analítica de uso, viajan cifrados (HTTPS) y
no se transfieren a terceros. No incluyen el texto ni las imágenes de tus apuntes. Google los
trata según su propia [política de privacidad](https://policies.google.com/privacy). Los servicios
de Google Play también descargan el modelo de reconocimiento de texto la primera vez que hace
falta.

## 4. Permisos

La app no te pide permisos al usarla: los PDFs los elegís vos con el selector de archivos de
Android. Las librerías que usa agregan permisos que Android concede solo, como el acceso a
internet (que usa ML Kit para enviar sus diagnósticos) y los que necesita el procesamiento en
segundo plano. El servicio de accesibilidad lo activás vos en los ajustes de Android, como se
explica en el punto 2.

## 5. Cuánto tiempo se guardan y cómo borrarlos

Tus datos quedan en el teléfono hasta que los borrás:

- Un PDF o una materia se borran desde la Biblioteca, con su texto y sus tarjetas.
- «Apagar y retirar el permiso», en Ajustes, borra los datos de la intercepción.
- Si borrás los datos de la app desde los ajustes de Android, o la desinstalás, se borra todo.

Como el desarrollador no recibe tus datos, no tiene nada que borrar de su lado. Sobre los datos de
diagnóstico que recibe Google, consultá la política de privacidad de Google.

## 6. Seguridad

Los datos de la app se guardan en su almacenamiento privado, que Android protege para que otras
apps no puedan leerlo. La app no envía tus datos por la red; los diagnósticos de ML Kit viajan
cifrados.

## 7. Chicos y chicas

ApunteScroll está pensada para estudiantes mayores de 18 años y no está dirigida a menores.

## 8. Cambios en esta política

Si cambia lo que la app hace con tus datos (por ejemplo, si la intercepción empezara a guardar
algo más), se actualiza esta página con una nueva fecha de vigencia y, cuando corresponda, la app
te vuelve a mostrar el aviso antes de seguir.

## 9. Contacto

Para cualquier consulta sobre esta política o sobre tus datos, escribí a
**[CORREO DE CONTACTO]**.

---

ApunteScroll no está afiliada a Instagram, Meta, X ni Twitter, ni cuenta con su respaldo. Esas
marcas pertenecen a sus respectivos dueños.
