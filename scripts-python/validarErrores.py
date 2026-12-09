"""
Valida las columnas JSON del dataset de películas y escribe SOLO los errores.

Uso:
    pip install pandas
    python validar_json.py ARCHIVO.csv            (o .xlsx, mucho más lento)
    python validar_json.py ARCHIVO.csv salida.csv

Salida: errores_json.csv con una fila por error:
    fila_datos, id, titulo, columna, tipo_error, detalle, longitud, fin_de_celda

Tipos de error:
    TRUNCADO_EXCEL   el JSON no cierra y la celda mide ~32.767 caracteres (límite de Excel)
    SINTAXIS         el JSON no se puede interpretar (llaves/comillas mal, texto cortado)
    TIPO_INCORRECTO  se esperaba lista u objeto y llegó otra cosa
    ELEMENTO_INVALIDO  un elemento de la lista no es un objeto {...}
    CLAVE_FALTANTE   a algún objeto le falta una clave obligatoria
    VACIO            celda vacía o nula en una columna que no admite nulos
fila_datos = número de fila en Excel (la 1 es el encabezado, la primera película es la 2).
"""
import ast
import csv
import json
import sys
from collections import Counter

import pandas as pd

ENTRADA = sys.argv[1] if len(sys.argv) > 1 else "pi_movies_complete.csv"
SALIDA = sys.argv[2] if len(sys.argv) > 2 else "errores_json.csv"
LIMITE_EXCEL = 32767
NULOS = {"", "none", "nan", "null", "nat"}

# tipo esperado, ¿admite nulos?, claves obligatorias en cada objeto
REGLAS = {
    "belongs_to_collection": (dict, True,  {"id", "name"}),
    "genres":                (list, False, {"id", "name"}),
    "production_companies":  (list, False, {"id", "name"}),
    "production_countries":  (list, False, {"iso_3166_1", "name"}),
    "spoken_languages":      (list, False, {"iso_639_1", "name"}),
    "keywords":              (list, False, {"id", "name"}),
    "cast":                  (list, False, {"name", "character"}),
    "crew":                  (list, False, {"name", "job"}),
    "ratings":               (list, False, {"userId", "rating", "timestamp"}),
}


def interpretar(texto):
    """Devuelve (objeto, None) o (None, mensaje_de_error)."""
    try:
        return ast.literal_eval(texto), None          # comillas simples, True/None
    except Exception as e1:
        try:
            return json.loads(texto), None            # JSON estricto
        except Exception as e2:
            return None, f"{type(e1).__name__}: {str(e1)[:120]}"


def validar(valor, tipo, nulo_ok, claves):
    """Lista de (tipo_error, detalle). Vacía si la celda es correcta."""
    if valor is None or str(valor).strip().lower() in NULOS:
        return [] if nulo_ok else [("VACIO", "celda vacía o nula")]

    texto = str(valor).strip()
    obj, err = interpretar(texto)
    if err:
        if len(texto) >= LIMITE_EXCEL - 5:
            return [("TRUNCADO_EXCEL", f"mide {len(texto)} caracteres y no cierra; {err}")]
        return [("SINTAXIS", err)]

    if not isinstance(obj, tipo):
        return [("TIPO_INCORRECTO",
                 f"se esperaba {tipo.__name__} y llegó {type(obj).__name__}")]

    elementos = obj if isinstance(obj, list) else [obj]
    errores = []
    malos = sum(1 for e in elementos if not isinstance(e, dict))
    if malos:
        errores.append(("ELEMENTO_INVALIDO", f"{malos} elemento(s) no son objetos"))
    faltan = Counter()
    for e in elementos:
        if isinstance(e, dict):
            for k in claves - e.keys():
                faltan[k] += 1
    if faltan:
        detalle = ", ".join(f"'{k}' ({n} objeto/s)" for k, n in faltan.items())
        errores.append(("CLAVE_FALTANTE", detalle))
    return errores


def main():
    print(f"Leyendo {ENTRADA} ...")
    if ENTRADA.lower().endswith((".xlsx", ".xlsm")):
        trozos = [pd.read_excel(ENTRADA, engine="openpyxl", dtype=str)]
    else:
        with open(ENTRADA, encoding="utf-8-sig", errors="replace") as f:
            primera = f.readline()
        sep = ";" if primera.count(";") > primera.count(",") else ","
        print(f"Separador detectado: {sep!r}")
        trozos = pd.read_csv(ENTRADA, sep=sep, encoding="utf-8-sig", dtype=str,
                             keep_default_na=False, chunksize=250,
                             on_bad_lines="warn")  # filas rotas salen por stderr

    total = filas_malas = 0
    por_tipo = Counter()
    with open(SALIDA, "w", newline="", encoding="utf-8-sig") as out:
        w = csv.writer(out)
        w.writerow(["fila_datos", "id", "titulo", "columna", "tipo_error",
                    "detalle", "longitud", "fin_de_celda"])
        for trozo in trozos:
            if total == 0:
                faltan = [c for c in REGLAS if c not in trozo.columns]
                if faltan:
                    print(f"AVISO: no existen estas columnas: {faltan}")
            for pos, fila in zip(range(total, total + len(trozo)),
                                 trozo.to_dict("records")):
                hubo = False
                for col, (tipo, nulo_ok, claves) in REGLAS.items():
                    if col not in fila:
                        continue
                    for t, d in validar(fila[col], tipo, nulo_ok, claves):
                        v = str(fila[col])
                        w.writerow([pos + 2, fila.get("id", ""), fila.get("title", ""),
                                    col, t, d, len(v), v[-60:].replace("\n", " ")])
                        por_tipo[(col, t)] += 1
                        hubo = True
                filas_malas += hubo
            total += len(trozo)
            print(f"  {total} filas revisadas...", end="\r")

    print(f"\n{total} filas revisadas, {filas_malas} con errores.")
    if por_tipo:
        for (col, t), n in sorted(por_tipo.items()):
            print(f"  {col:<24}{t:<18}{n}")
        print(f"Detalle en: {SALIDA}")
    else:
        print("Sin errores en las columnas JSON.")


main()