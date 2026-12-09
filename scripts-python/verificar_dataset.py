"""
Verifica el dataset sin modificar ni cortar nada y, opcionalmente, lo copia
TAL CUAL (todo como texto) a una base SQLite.

Uso:
    python verificar_dataset.py ARCHIVO.csv
    python verificar_dataset.py ARCHIVO.csv --sqlite      (además crea peliculas_raw.sqlite)

Qué reporta:
  - Número REAL de registros (sin encabezado), contando bien las celdas con saltos de línea
  - Filas con un número de columnas distinto al del encabezado
  - ids repetidos o vacíos
  - Longitud máxima por columna y cuántas celdas miden >= 32.767 caracteres
    (señal de que Excel ya las cortó)
"""
import csv
import sqlite3
import sys
from collections import Counter

LIMITE_EXCEL = 32767

# El csv de Python limita cada celda a 131.072 caracteres; hay que subirlo.
# (sys.maxsize da OverflowError en Windows, por eso el bucle)
lim = sys.maxsize
while True:
    try:
        csv.field_size_limit(lim)
        break
    except OverflowError:
        lim //= 10

args = [a for a in sys.argv[1:] if not a.startswith("--")]
ENTRADA = args[0] if args else "pi_movies_complete.csv"
A_SQLITE = "--sqlite" in sys.argv

with open(ENTRADA, encoding="utf-8-sig", errors="replace", newline="") as f:
    primera = f.readline()
sep = ";" if primera.count(";") > primera.count(",") else ","
print(f"Archivo: {ENTRADA}\nSeparador detectado: {sep!r}")

registros = 0
malas = []                      # (n.º de registro, columnas encontradas)
maxlen = Counter()              # columna -> longitud máxima
largas = Counter()              # columna -> celdas >= límite de Excel
ids = Counter()
ids_vacios = 0

con = cur = None
with open(ENTRADA, encoding="utf-8-sig", errors="replace", newline="") as f:
    lector = csv.reader(f, delimiter=sep)
    cab = next(lector)
    n = len(cab)
    print(f"Columnas en el encabezado: {n}")
    idx_id = cab.index("id") if "id" in cab else None

    if A_SQLITE:
        con = sqlite3.connect("peliculas_raw.sqlite")
        cur = con.cursor()
        cur.execute("DROP TABLE IF EXISTS peliculas_raw")
        cur.execute("CREATE TABLE peliculas_raw (" +
                    ", ".join(f'"{c}" TEXT' for c in cab) + ")")
        marcas = ",".join("?" * n)
        lote = []

    for fila in lector:
        registros += 1
        if len(fila) != n:
            malas.append((registros, len(fila)))
            continue
        for c, v in zip(cab, fila):
            L = len(v)
            if L > maxlen[c]:
                maxlen[c] = L
            if L >= LIMITE_EXCEL:
                largas[c] += 1
        if idx_id is not None:
            if fila[idx_id].strip():
                ids[fila[idx_id].strip()] += 1
            else:
                ids_vacios += 1
        if A_SQLITE:
            lote.append(fila)
            if len(lote) >= 500:
                cur.executemany(f"INSERT INTO peliculas_raw VALUES ({marcas})", lote)
                lote.clear()
    if A_SQLITE:
        if lote:
            cur.executemany(f"INSERT INTO peliculas_raw VALUES ({marcas})", lote)
        con.commit()
        con.close()

print(f"\nREGISTROS (sin encabezado): {registros}")
print(f"  bien formados: {registros - len(malas)}")
print(f"  con columnas distintas de {n}: {len(malas)}")
for r, c in malas[:10]:
    print(f"    registro {r}: {c} columnas")

if idx_id is not None:
    duplicados = {k: v for k, v in ids.items() if v > 1}
    print(f"ids distintos: {len(ids)} | ids repetidos: {len(duplicados)} | ids vacíos: {ids_vacios}")
    for k in list(duplicados)[:10]:
        print(f"    id {k} aparece {duplicados[k]} veces")

print("\nLongitud máxima por columna (las marcadas llegaron al límite de Excel):")
for c in cab:
    marca = f"  <-- {largas[c]} celda(s) >= {LIMITE_EXCEL}" if largas[c] else ""
    print(f"  {c:<24}{maxlen[c]:>10}{marca}")

if A_SQLITE:
    print("\nCopia fiel guardada en peliculas_raw.sqlite (tabla peliculas_raw, todo como texto).")