"""Genera la lista de licencias que muestra Ajustes > Acerca de > Licencias de código abierto.

Escribe, en app/src/main/assets/licencias/:
- dependencias.tsv: cada librería que entra en el release (grupo, versión, licencia y artefactos),
  sacada de `gradlew :app:dependencies` y de la licencia que declara su POM.
- avisos-google.txt: los avisos de terceros que traen adentro los AAR de Google Play services, ML
  Kit, Firebase y datatransport (third_party_licenses.txt), sin repetidos. Es lo mismo que junta el
  plugin oss-licenses de Google.

Los textos de las licencias (apache-2.0.txt, bouncy-castle.txt) están escritos a mano en la misma
carpeta y no cambian. Correrlo después de cambiar dependencias o versiones (LicenciasTest avisa si
la lista quedó vieja), desde la raíz del repo y con JAVA_HOME configurado:

    python tools/licencias/generar.py

Usa la caché de Gradle (~/.gradle/caches/modules-2), así que antes tiene que haberse compilado.
"""

import glob
import json
import os
import re
import subprocess
import sys
import zipfile

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SALIDA = os.path.join(RAIZ, "app", "src", "main", "assets", "licencias")
CACHE = os.path.join(os.path.expanduser("~"), ".gradle", "caches", "modules-2", "files-2.1")

# Lo que dice el POM -> id de licencia (TipoLicencia en Licencias.kt).
LICENCIAS = [
    ("apache", "apache-2.0"),
    ("bouncy castle", "bouncy-castle"),
    ("android software development kit", "android-sdk"),
    ("ml kit", "ml-kit"),
]
# Módulos cuyo POM no declara licencia.
SIN_LICENCIA_EN_POM = {
    # Artefacto vacío de Guava (Apache 2.0) que solo evita clases duplicadas.
    "com.google.guava:listenablefuture": "apache-2.0",
}
# Los BOM solo fijan versiones: no entran en la app.
EXCLUIR = re.compile(r"-bom$")
# Grupos cuyos AAR traen third_party_licenses.txt.
GRUPOS_CON_AVISOS = (
    "com.google.android.gms", "com.google.mlkit", "com.google.android.odml",
    "com.google.android.datatransport", "com.google.firebase",
)
# Nombres legibles para algunos grupos; los demás se muestran tal cual.
NOMBRES = {
    "com.tom-roush": "PdfBox-Android (basada en Apache PDFBox)",
    "org.bouncycastle": "Bouncy Castle",
    "org.jetbrains.kotlin": "Kotlin",
    "org.jetbrains.kotlinx": "KotlinX (coroutines, serialization)",
    "org.jetbrains": "JetBrains Annotations",
    "org.jspecify": "JSpecify",
    "javax.inject": "javax.inject",
    "com.google.android.gms": "Google Play services",
    "com.google.mlkit": "ML Kit",
    "com.google.android.odml": "ML Kit (imágenes)",
    "com.google.android.datatransport": "Google datatransport",
    "com.google.firebase": "Firebase (componentes internos de ML Kit)",
    "com.google.guava": "Guava",
}


def dependencias():
    """(grupo, artefacto) -> versión resuelta, del classpath de ejecución del release."""
    gradlew = os.path.join(RAIZ, "gradlew.bat" if os.name == "nt" else "gradlew")
    salida = subprocess.run(
        [gradlew, "-q", ":app:dependencies", "--configuration", "releaseRuntimeClasspath"],
        cwd=RAIZ, capture_output=True, text=True, check=True, shell=(os.name == "nt"),
    ).stdout
    modulos = {}
    for m in re.finditer(r"([\w.\-]+):([\w.\-]+):([\w.\-]+)(?: -> ([\w.\-]+))?", salida):
        grupo, artefacto, pedida, resuelta = m.groups()
        version = resuelta or pedida
        if not re.match(r"\d", version) or EXCLUIR.search(artefacto):
            continue
        modulos[(grupo, artefacto)] = version
    if not modulos:
        sys.exit("gradlew no devolvió dependencias")
    return modulos


def carpeta(grupo, artefacto, version):
    return os.path.join(CACHE, grupo, artefacto, version)


def licencia(grupo, artefacto, version):
    clave = f"{grupo}:{artefacto}"
    if clave in SIN_LICENCIA_EN_POM:
        return SIN_LICENCIA_EN_POM[clave]
    poms = glob.glob(os.path.join(carpeta(grupo, artefacto, version), "*", "*.pom"))
    if not poms:
        sys.exit(f"Sin POM en la caché de Gradle: {clave}:{version}")
    with open(poms[0], encoding="utf-8", errors="replace") as f:
        nombres = re.findall(r"<license>.*?<name>(.*?)</name>", f.read(), re.S)
    for nombre in nombres:
        for clave_texto, id_ in LICENCIAS:
            if clave_texto in nombre.lower():
                return id_
    sys.exit(f"Licencia desconocida para {clave}:{version}: {nombres} (agregarla a LICENCIAS o a SIN_LICENCIA_EN_POM)")


def sin_variantes(artefactos):
    """Saca "x-android" y "x-jvm" cuando también está "x": son la misma librería."""
    todos = set(artefactos)
    return sorted(a for a in todos if not (re.sub(r"-(android|jvm)$", "", a) != a and re.sub(r"-(android|jvm)$", "", a) in todos))


def escribir_dependencias(modulos):
    grupos = {}
    for (grupo, artefacto), version in modulos.items():
        id_ = licencia(grupo, artefacto, version)
        grupos.setdefault((grupo, version, id_), []).append(artefacto)
    lineas = [
        "# Generado por tools/licencias/generar.py: no editar a mano.",
        "# nombre\tgrupo\tversión\tlicencia\tartefactos",
    ]
    for (grupo, version, id_), artefactos in sorted(grupos.items()):
        nombre = NOMBRES.get(grupo, grupo)
        lineas.append("\t".join([nombre, grupo, version, id_, ",".join(sin_variantes(artefactos))]))
    with open(os.path.join(SALIDA, "dependencias.tsv"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lineas) + "\n")
    return len(grupos)


def escribir_avisos(modulos):
    avisos = {}
    for (grupo, artefacto), version in sorted(modulos.items()):
        if not grupo.startswith(GRUPOS_CON_AVISOS):
            continue
        for aar in glob.glob(os.path.join(carpeta(grupo, artefacto, version), "*", "*.aar")):
            with zipfile.ZipFile(aar) as z:
                nombres = z.namelist()
                if "third_party_licenses.json" not in nombres:
                    continue
                indice = json.loads(z.read("third_party_licenses.json"))
                texto = z.read("third_party_licenses.txt")
                for componente, pos in indice.items():
                    if componente and componente not in avisos:
                        avisos[componente] = texto[pos["start"]:pos["start"] + pos["length"]].decode("utf-8").strip()
    partes = [f"{nombre}\n\n{avisos[nombre]}" for nombre in sorted(avisos, key=str.lower)]
    with open(os.path.join(SALIDA, "avisos-google.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n\n\f\n\n".join(partes) + "\n")
    return len(avisos)


def main():
    os.makedirs(SALIDA, exist_ok=True)
    modulos = dependencias()
    grupos = escribir_dependencias(modulos)
    avisos = escribir_avisos(modulos)
    print(f"{len(modulos)} módulos en {grupos} grupos; {avisos} avisos de componentes de Google")


if __name__ == "__main__":
    main()
