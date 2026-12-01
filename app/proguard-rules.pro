# Reglas de R8 propias de ApunteScroll (release: isMinifyEnabled e isShrinkResources, desde P1).
#
# No hace falta escribir reglas para lo que ya se conserva solo:
# - Activities, el servicio de accesibilidad y el alias del manifiesto: AAPT genera sus reglas.
# - Room, WorkManager (el constructor de ProcesarDocumentoWorker), kotlinx.serialization (las
#   rutas @Serializable de Navigation) y Play services: cada librería trae sus reglas.
# - PdfBox-Android trae las suyas (SecurityHandler y documentinterchange).
# ML Kit es la excepción, ver abajo.
# Después de cambiar dependencias, revisar app/build/outputs/mapping/release/missing_rules.txt.

# PdfBox-Android sin bcpkix/bcutil (excluidos a propósito, ver app/build.gradle.kts):
# solo los usa el cifrado con certificado, que PdfBox rechaza antes de llegar a esas clases.
-dontwarn org.bouncycastle.cms.**
-dontwarn org.bouncycastle.asn1.cms.**
-dontwarn org.bouncycastle.cert.**

# Decodificador JPEG 2000 opcional de PdfBox-Android (no se incluye).
-dontwarn com.gemalto.jp2.**

# bcprov: almacén LDAP (javax.naming no existe en Android).
-dontwarn javax.naming.**

# ML Kit arma sus componentes con los "registrars" que declara en el manifiesto
# (com.google.firebase.components:..., dentro de MlKitComponentDiscoveryService) y los crea por
# reflexión con el constructor vacío. R8 en modo completo (el de AGP 9) conserva esas clases pero
# saca el constructor: el registrar no se crea, el reconocedor de texto no queda registrado y
# TextRecognition.getClient() falla con un NullPointerException. Resultado en la S23 (1/12/2026):
# las páginas escaneadas quedaban sin texto ("No se encontró texto en el PDF") solo en release.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# PdfBox carga sus fuentes y tablas (AFM, glyphlist, CMaps) como assets, por nombre: no son
# clases, así que R8 no las toca. Los assets nunca se achican (isShrinkResources solo mira res/).

# Los nombres de clase de los stack traces quedan ofuscados: para leerlos, mapping.txt de cada
# versión (Play Console lo usa si se sube con el bundle). Se conservan archivo y línea.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
