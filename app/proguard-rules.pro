# Reglas de R8 propias de ApunteScroll (release: isMinifyEnabled e isShrinkResources, desde P1).
#
# No hace falta escribir reglas para lo que ya se conserva solo:
# - Activities, el servicio de accesibilidad y el alias del manifiesto: AAPT genera sus reglas.
# - Room, WorkManager (el constructor de ProcesarDocumentoWorker), kotlinx.serialization (las
#   rutas @Serializable de Navigation), ML Kit y Play services: cada librería trae sus reglas.
# - PdfBox-Android trae las suyas (SecurityHandler y documentinterchange).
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

# PdfBox carga sus fuentes y tablas (AFM, glyphlist, CMaps) como assets, por nombre: no son
# clases, así que R8 no las toca. Los assets nunca se achican (isShrinkResources solo mira res/).

# Los nombres de clase de los stack traces quedan ofuscados: para leerlos, mapping.txt de cada
# versión (Play Console lo usa si se sube con el bundle). Se conservan archivo y línea.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
