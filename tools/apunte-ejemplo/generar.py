"""Genera el apunte de ejemplo de ApunteScroll (app/src/main/assets/apunte-ejemplo.pdf).

Escribe el PDF a mano, sin librerías: texto con las fuentes estándar Helvetica y Helvetica-Bold
(no se incrustan) y WinAnsiEncoding para los acentos. Los flujos de contenido van sin comprimir,
así ApunteEjemploTest los puede leer sin PdfBox. La salida es siempre la misma para el mismo texto
(sin fechas), así que regenerarlo sin cambios no ensucia git.

Uso, desde la raíz del repo:

    python tools/apunte-ejemplo/generar.py

Formato de apunte-ejemplo.txt:
    @encabezado texto     línea de arriba de cada página
    @pie texto            línea de abajo; {n} y {total} se reemplazan por el número de página
    @pagina               salto de página
    # título              título (negrita); para que la app lo reconozca, numerado: "# 3. Algo"
    - ítem                ítem de una lista con viñeta
    texto                 párrafo; termina en una línea vacía
"""

import os
import sys

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ENTRADA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "apunte-ejemplo.txt")
SALIDA = os.path.join(RAIZ, "app", "src", "main", "assets", "apunte-ejemplo.pdf")

# A4, en puntos.
ANCHO, ALTO = 595, 842
MARGEN_X = 72
ANCHO_TEXTO = ANCHO - 2 * MARGEN_X
Y_INICIO = 760
Y_MINIMO = 80
Y_ENCABEZADO = 800
Y_PIE = 45

CUERPO, INTERLINEA = 11, 15
TITULO, INTERLINEA_TITULO = 14, 18
CHICO = 9
VINETA = "• "
SANGRIA_VINETA = 14

# Anchos (milésimas de em) de Helvetica y Helvetica-Bold, de los AFM de Adobe (los mismos que trae
# PdfBox). ASCII 32-126 en orden, y aparte los caracteres con acento que se usan.
_ASCII_NORMAL = [
    278, 278, 355, 556, 556, 889, 667, 222, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556,
    556, 556, 556, 556, 556, 556, 278, 278, 584, 584, 584, 556, 1015, 667, 667, 722, 722, 667, 611, 778,
    722, 278, 500, 667, 556, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278,
    278, 278, 469, 556, 222, 556, 556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556,
    556, 556, 333, 500, 278, 556, 500, 722, 500, 500, 500, 334, 260, 334, 584,
]
_ASCII_NEGRITA = [
    278, 333, 474, 556, 556, 889, 722, 278, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556,
    556, 556, 556, 556, 556, 556, 333, 333, 584, 584, 584, 611, 975, 722, 722, 722, 722, 667, 611, 778,
    722, 278, 556, 722, 611, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 333,
    278, 333, 584, 556, 278, 556, 611, 556, 611, 556, 333, 611, 611, 278, 278, 556, 278, 889, 611, 611,
    611, 611, 389, 556, 333, 611, 556, 778, 556, 556, 500, 389, 280, 389, 584,
]
_EXTRA_NORMAL = {
    "á": 556, "é": 556, "í": 278, "ó": 556, "ú": 556, "ñ": 556, "ü": 556,
    "Á": 667, "É": 667, "Í": 278, "Ó": 778, "Ú": 722, "Ñ": 722,
    "¿": 611, "¡": 333, "«": 556, "»": 556, "–": 556, "—": 1000, "•": 350,
}
_EXTRA_NEGRITA = dict(_EXTRA_NORMAL, **{"ó": 611, "ú": 611, "ñ": 611, "ü": 611, "Á": 722})


def _tabla(ascii_, extra):
    t = {chr(32 + i): w for i, w in enumerate(ascii_)}
    # En WinAnsi, 39 y 96 son la comilla recta y el acento grave, no las comillas tipográficas de
    # los AFM: mejor no usarlos.
    del t["'"], t["`"]
    t.update(extra)
    return t


ANCHOS = {"F1": _tabla(_ASCII_NORMAL, _EXTRA_NORMAL), "F2": _tabla(_ASCII_NEGRITA, _EXTRA_NEGRITA)}


def ancho(texto, fuente, tamano):
    tabla = ANCHOS[fuente]
    try:
        return sum(tabla[c] for c in texto) * tamano / 1000
    except KeyError as e:
        sys.exit(f"Carácter sin ancho conocido (agregarlo a la tabla): {e}")


def partir(texto, fuente, tamano, ancho_max):
    """Corta [texto] en renglones que entran en [ancho_max], entre palabras."""
    renglones, actual = [], ""
    for palabra in texto.split():
        prueba = f"{actual} {palabra}" if actual else palabra
        if actual and ancho(prueba, fuente, tamano) > ancho_max:
            renglones.append(actual)
            actual = palabra
        else:
            actual = prueba
    if actual:
        renglones.append(actual)
    return renglones


def cadena_pdf(texto):
    """Cadena literal de PDF en WinAnsi, con octales para lo que no es ASCII imprimible."""
    salida = []
    for b in texto.encode("cp1252"):
        c = chr(b)
        if c in "()\\":
            salida.append("\\" + c)
        elif 32 <= b <= 126:
            salida.append(c)
        else:
            salida.append(f"\\{b:03o}")
    return "(" + "".join(salida) + ")"


def leer_bloques(ruta):
    """Devuelve (encabezado, pie, páginas); cada página es una lista de bloques (tipo, texto)."""
    encabezado = pie = None
    paginas, bloques, parrafo = [], [], []

    def cerrar_parrafo():
        if parrafo:
            bloques.append(("parrafo", " ".join(parrafo)))
            parrafo.clear()

    with open(ruta, encoding="utf-8") as f:
        for linea in f:
            linea = linea.rstrip("\n").strip()
            if linea.startswith("@encabezado "):
                encabezado = linea[len("@encabezado "):]
            elif linea.startswith("@pie "):
                pie = linea[len("@pie "):]
            elif linea == "@pagina":
                cerrar_parrafo()
                paginas.append(bloques)
                bloques = []
            elif linea.startswith("# "):
                cerrar_parrafo()
                bloques.append(("titulo", linea[2:]))
            elif linea.startswith("- "):
                cerrar_parrafo()
                bloques.append(("item", linea[2:]))
            elif not linea:
                cerrar_parrafo()
            else:
                parrafo.append(linea)
    cerrar_parrafo()
    paginas.append(bloques)
    return encabezado, pie, paginas


def contenido_pagina(bloques, encabezado, pie):
    """Flujo de contenido de una página: un BT/ET por renglón, con posición absoluta."""
    ops = []

    def renglon(texto, fuente, tamano, x, y):
        ops.append(f"BT /{fuente} {tamano} Tf {x:.2f} {y:.2f} Td {cadena_pdf(texto)} Tj ET")

    if encabezado:
        renglon(encabezado, "F1", CHICO, MARGEN_X, Y_ENCABEZADO)
    y = Y_INICIO
    anterior = None
    for tipo, texto in bloques:
        if tipo == "titulo":
            if anterior is not None:
                y -= 12
            for r in partir(texto, "F2", TITULO, ANCHO_TEXTO):
                renglon(r, "F2", TITULO, MARGEN_X, y)
                y -= INTERLINEA_TITULO
            y -= 4
        elif tipo == "item":
            sangria = MARGEN_X + SANGRIA_VINETA
            renglones = partir(texto, "F1", CUERPO, ANCHO_TEXTO - SANGRIA_VINETA)
            for i, r in enumerate(renglones):
                if i == 0:
                    renglon(VINETA + r, "F1", CUERPO, MARGEN_X, y)
                else:
                    renglon(r, "F1", CUERPO, sangria, y)
                y -= INTERLINEA
            y -= 2
        else:
            if anterior == "item":
                y -= 4
            for r in partir(texto, "F1", CUERPO, ANCHO_TEXTO):
                renglon(r, "F1", CUERPO, MARGEN_X, y)
                y -= INTERLINEA
            y -= 6
        anterior = tipo
        if y < Y_MINIMO:
            sys.exit("El texto no entra en la página: agregar un @pagina antes.")
    if pie:
        renglon(pie, "F1", CHICO, MARGEN_X, Y_PIE)
    return "\n".join(ops) + "\n"


def texto_utf16(texto):
    return "<FEFF" + texto.encode("utf-16-be").hex().upper() + ">"


def armar_pdf(encabezado, pie, paginas):
    total = len(paginas)
    objetos = {}
    objetos[1] = "<< /Type /Catalog /Pages 2 0 R >>"
    objetos[3] = "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
    objetos[4] = "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"
    objetos[5] = (
        f"<< /Title {texto_utf16('Cómo estudiar mejor (apunte de ejemplo)')}"
        f" /Author {texto_utf16('ApunteScroll')}"
        " /Creator (tools/apunte-ejemplo/generar.py) >>"
    )
    hijos = []
    siguiente = 6
    for n, bloques in enumerate(paginas, start=1):
        texto_pie = pie.replace("{n}", str(n)).replace("{total}", str(total)) if pie else None
        flujo = contenido_pagina(bloques, encabezado, texto_pie).encode("latin-1")
        id_pagina, id_flujo = siguiente, siguiente + 1
        siguiente += 2
        objetos[id_pagina] = (
            f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {ANCHO} {ALTO}]"
            f" /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents {id_flujo} 0 R >>"
        )
        objetos[id_flujo] = flujo
        hijos.append(f"{id_pagina} 0 R")
    objetos[2] = f"<< /Type /Pages /Kids [{' '.join(hijos)}] /Count {total} >>"

    salida = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
    posiciones = {}
    for num in sorted(objetos):
        posiciones[num] = len(salida)
        valor = objetos[num]
        if isinstance(valor, bytes):
            salida += f"{num} 0 obj\n<< /Length {len(valor)} >>\nstream\n".encode("latin-1")
            salida += valor + b"endstream\nendobj\n"
        else:
            salida += f"{num} 0 obj\n{valor}\nendobj\n".encode("latin-1")
    inicio_xref = len(salida)
    cantidad = max(objetos) + 1
    salida += f"xref\n0 {cantidad}\n0000000000 65535 f \n".encode("latin-1")
    for num in range(1, cantidad):
        salida += f"{posiciones[num]:010d} 00000 n \n".encode("latin-1")
    salida += f"trailer\n<< /Size {cantidad} /Root 1 0 R /Info 5 0 R >>\nstartxref\n{inicio_xref}\n%%EOF\n".encode("latin-1")
    return bytes(salida)


def main():
    encabezado, pie, paginas = leer_bloques(ENTRADA)
    datos = armar_pdf(encabezado, pie, paginas)
    os.makedirs(os.path.dirname(SALIDA), exist_ok=True)
    with open(SALIDA, "wb") as f:
        f.write(datos)
    print(f"{os.path.relpath(SALIDA, RAIZ)}: {len(paginas)} páginas, {len(datos)} bytes")


if __name__ == "__main__":
    main()
