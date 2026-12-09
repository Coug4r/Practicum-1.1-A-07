import ast
import json
import sqlite3
import sys

import pandas as pd

ENTRADA = sys.argv[1] if len(sys.argv) > 1 else "pi_movies_complete.csv"
GUARDAR_CALIFICACIONES_EN_SQLITE = True  # pon False si no las necesitas

COLS_JSON = [
    "belongs_to_collection", "genres", "production_companies",
    "production_countries", "spoken_languages", "keywords",
    "cast", "crew", "ratings",
]


def parsear(celda):
    """Convierte una celda JSON/dict de Python en objeto. Devuelve None si falla."""
    if celda is None or (isinstance(celda, float) and pd.isna(celda)):
        return None
    if not isinstance(celda, str):
        return celda
    try:
        return ast.literal_eval(celda)  
    except Exception:
        try:
            return json.loads(celda)  
        except Exception:
            return None


def nombres(obj, clave="name", n=None):
    if not isinstance(obj, list):
        return ""
    vals = [d.get(clave, "") for d in obj if isinstance(d, dict)]
    return ", ".join(vals[:n] if n else vals)


# ---------- 1. Leer ----------
print("Leyendo archivo...")
if ENTRADA.lower().endswith((".xlsx", ".xlsm")):
    df = pd.read_excel(ENTRADA, engine="openpyxl")
else:
    with open(ENTRADA, encoding="utf-8-sig", errors="replace") as f:
        primera = f.readline()
        print(primera[:200])  # para que veas cómo viene el encabezado

        sep = ";" if primera.count(";") > primera.count(",") else ","
        print(f"Separador detectado: {sep!r}")

        df = pd.read_csv(ENTRADA, sep=sep, encoding="utf-8-sig", low_memory=False)
        print(f"{len(df)} filas, {len(df.columns)} columnas")

# ---------- 2. Parsear JSON una sola vez ----------
for c in COLS_JSON:
    if c in df.columns:
        print(f"Parseando {c}...")
        df[c] = df[c].apply(parsear)

# ---------- 3. Tabla principal (plana) ----------
p = pd.DataFrame()
p["id"] = df["id"]
p["titulo"] = df["title"]
p["titulo_original"] = df["original_title"]
p["idioma_original"] = df["original_language"]
p["fecha_estreno"] = pd.to_datetime(df["release_date"], errors="coerce")  # revisa si es D/M o M/D
p["anio"] = p["fecha_estreno"].dt.year
p["duracion_min"] = df["runtime"]
p["estado"] = df["status"]
p["eslogan"] = df["tagline"]
p["sinopsis"] = df["overview"]
p["adulto"] = df["adult"]
p["presupuesto"] = df["budget"]
p["recaudacion"] = df["revenue"]
p["popularidad"] = df["popularity"]
p["voto_promedio_tmdb"] = df["vote_average"]
p["votos_tmdb"] = df["vote_count"]
p["imdb_id"] = df["imdb_id"]
p["web"] = df["homepage"]
p["poster_url"] = "https://image.tmdb.org/t/p/w185" + df["poster_path"].fillna("")
p.loc[df["poster_path"].isna(), "poster_url"] = ""

p["coleccion"] = df["belongs_to_collection"].apply(
    lambda d: d.get("name", "") if isinstance(d, dict) else "")
p["generos"] = df["genres"].apply(nombres)
p["productoras"] = df["production_companies"].apply(lambda x: nombres(x, n=3))
p["paises"] = df["production_countries"].apply(nombres)
p["idiomas_hablados"] = df["spoken_languages"].apply(nombres)
p["palabras_clave"] = df["keywords"].apply(lambda x: nombres(x, n=10))
p["reparto_principal"] = df["cast"].apply(lambda x: nombres(x, n=5))


def director(crew):
    if not isinstance(crew, list):
        return ""
    return ", ".join(d.get("name", "") for d in crew
                     if isinstance(d, dict) and d.get("job") == "Director")


p["director"] = df["crew"].apply(director)



def resumen_ratings(r):
    if not isinstance(r, list) or not r:
        return pd.Series({"n_calificaciones": 0, "calificacion_media_usuarios": None})
    vals = [x.get("rating") for x in r if isinstance(x, dict) and x.get("rating") is not None]
    return pd.Series({
        "n_calificaciones": len(vals),
        "calificacion_media_usuarios": round(sum(vals) / len(vals), 2) if vals else None,
    })


p = pd.concat([p, df["ratings"].apply(resumen_ratings)], axis=1)


def explotar(col, campos, nombres_salida, limite=None):
    filas = []
    for mid, titulo, lista in zip(df["id"], df["title"], df[col]):
        if not isinstance(lista, list):
            continue
        for d in (lista[:limite] if limite else lista):
            if isinstance(d, dict):
                filas.append([mid, titulo] + [d.get(c) for c in campos])
    return pd.DataFrame(filas, columns=["id_pelicula", "titulo"] + nombres_salida)


reparto = explotar("cast", ["name", "character", "order", "gender"],
                   ["actor", "personaje", "orden", "genero"])
equipo = explotar("crew", ["name", "job", "department"],
                  ["persona", "cargo", "departamento"])
generos = explotar("genres", ["name"], ["genero"])
keywords = explotar("keywords", ["name"], ["palabra_clave"])
reparto = reparto.sort_values(["id_pelicula", "orden"])


print("Escribiendo Excel...")
with pd.ExcelWriter("peliculas_limpio.xlsx", engine="xlsxwriter",
                    datetime_format="yyyy-mm-dd") as w:
    hojas = {"Películas": p, "Reparto": reparto, "Equipo": equipo,
             "Géneros": generos, "Palabras clave": keywords}
    fmt = w.book.add_format({"bold": True, "bg_color": "#1F4E78",
                             "font_color": "white", "border": 1})
    wrap = w.book.add_format({"text_wrap": True, "valign": "top"})
    for nombre, tabla in hojas.items():
        tabla.to_excel(w, index=False, sheet_name=nombre)
        ws = w.sheets[nombre]
        for i, c in enumerate(tabla.columns):
            ws.write(0, i, c, fmt)
            ancho = 60 if c in ("sinopsis", "eslogan") else min(
                max(12, int(tabla[c].astype(str).str.len().quantile(0.9)) + 2), 40)
            ws.set_column(i, i, ancho, wrap if c == "sinopsis" else None)
        ws.freeze_panes(1, 2 if nombre == "Películas" else 0)
        ws.autofilter(0, 0, len(tabla), len(tabla.columns) - 1)

print("Escribiendo SQLite...")
con = sqlite3.connect("peliculas.sqlite")
p.to_sql("peliculas", con, if_exists="replace", index=False)
reparto.to_sql("reparto", con, if_exists="replace", index=False)
equipo.to_sql("equipo", con, if_exists="replace", index=False)
generos.to_sql("generos", con, if_exists="replace", index=False)
keywords.to_sql("palabras_clave", con, if_exists="replace", index=False)

if GUARDAR_CALIFICACIONES_EN_SQLITE:
    filas = []
    for mid, lista in zip(df["id"], df["ratings"]):
        if isinstance(lista, list):
            filas += [(mid, d.get("userId"), d.get("rating"), d.get("timestamp"))
                      for d in lista if isinstance(d, dict)]
    pd.DataFrame(filas, columns=["id_pelicula", "user_id", "rating", "timestamp"]) \
      .to_sql("calificaciones", con, if_exists="replace", index=False)
con.close()

print("Listo: peliculas_limpio.xlsx y peliculas.sqlite")