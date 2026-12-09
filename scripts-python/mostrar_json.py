"""
Convierte las columnas keywords, cast y crew (texto tipo diccionario de Python,
con comillas simples) en listas y diccionarios reales usando ast.literal_eval(),
y muestra la información filtrada.

Uso:
    python mostrar_json.py ARCHIVO.csv
    python mostrar_json.py ARCHIVO.csv --titulo "lock stock"
    python mostrar_json.py ARCHIVO.csv --id 100 --cargo Director
    python mostrar_json.py ARCHIVO.csv --cargo todos --n 5 --actores 10

Opciones:
    --id N         muestra solo la película con ese id
    --titulo TXT   películas cuyo título contiene TXT (sin distinguir mayúsculas)
    --cargo TXT    filtra el equipo (crew) por cargo: Director, Producer, Writer...
                   (por defecto Director; usa "todos" para ver todo el equipo)
    --n N          cuántas películas mostrar (por defecto 3)
    --actores N    cuántos actores mostrar por película (por defecto 5)
"""
import argparse
import ast

import pandas as pd


def a_estructura(celda):
    """Texto -> lista/diccionario de Python. Devuelve (objeto, error)."""
    if not isinstance(celda, str) or not celda.strip():
        return None, "vacío"
    try:
        return ast.literal_eval(celda), None
    except (ValueError, SyntaxError, MemoryError, RecursionError) as e:
        return None, f"{type(e).__name__}: {str(e)[:80]}"


p = argparse.ArgumentParser()
p.add_argument("archivo")
p.add_argument("--id")
p.add_argument("--titulo")
p.add_argument("--cargo", default="Director")
p.add_argument("--n", type=int, default=3)
p.add_argument("--actores", type=int, default=5)
a = p.parse_args()

# ---------- 1. Leer solo lo necesario, todo como texto ----------
with open(a.archivo, encoding="utf-8-sig", errors="replace") as f:
    primera = f.readline()
sep = ";" if primera.count(";") > primera.count(",") else ","
df = pd.read_csv(a.archivo, sep=sep, encoding="utf-8-sig", dtype=str,
                 usecols=["id", "title", "keywords", "cast", "crew"])
print(f"{len(df)} películas leídas")

# ---------- 2. Demostración de lo que hace ast.literal_eval ----------
muestra = df["keywords"].dropna().iloc[0]
obj, _ = a_estructura(muestra)
print("\nAntes  :", type(muestra).__name__, "->", muestra[:70])
print("Después:", type(obj).__name__, "de", type(obj[0]).__name__, "->", obj[:2])

# ---------- 3. Convertir las tres columnas ----------
errores = []  # (id, columna, motivo)
for col in ["keywords", "cast", "crew"]:
    resultados = df[col].apply(a_estructura)
    df[col] = resultados.apply(lambda r: r[0])
    for mid, (_, err) in zip(df["id"], resultados):
        if err:
            errores.append((mid, col, err))

# ---------- 4. Filtrar películas ----------
sel = df
if a.id:
    sel = sel[sel["id"].str.strip() == a.id.strip()]
if a.titulo:
    sel = sel[sel["title"].fillna("").str.contains(a.titulo, case=False, regex=False)]
print(f"{len(sel)} película(s) cumplen el filtro; se muestran {min(a.n, len(sel))}")

# ---------- 5. Mostrar ----------
for _, fila in sel.head(a.n).iterrows():
    print("\n" + "=" * 70)
    print(f"{fila['title']}  (id {fila['id'].strip()})")

    kw = fila["keywords"]
    if isinstance(kw, list):
        print("\nPalabras clave:", ", ".join(d["name"] for d in kw) or "(ninguna)")

    reparto = fila["cast"]
    if isinstance(reparto, list):
        print(f"\nReparto (primeros {a.actores}):")
        for d in sorted(reparto, key=lambda d: d.get("order", 999))[:a.actores]:
            print(f"  {d.get('order', '-'):>3}  {d.get('name', '?'):<28} como {d.get('character', '?')}")

    equipo = fila["crew"]
    if isinstance(equipo, list):
        if a.cargo.lower() != "todos":
            equipo = [d for d in equipo if d.get("job", "").lower() == a.cargo.lower()]
        print(f"\nEquipo (cargo: {a.cargo}):")
        for d in equipo or [{"name": "(sin resultados)"}]:
            print(f"  {d.get('name', '?'):<28} {d.get('job', '')} / {d.get('department', '')}")

# ---------- 6. Errores de conversión ----------
if errores:
    print(f"\n{len(errores)} celda(s) no se pudieron convertir:")
    for mid, col, err in errores[:15]:
        print(f"  id {str(mid).strip()} | {col} | {err}")