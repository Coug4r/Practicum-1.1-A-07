# PFR-03: lectura y limpieza del dataset de películas

Programa en Scala 3 que lee el dataset `pi_movies_complete.csv` completo, guarda cada registro en una `case class` (incluidos los atributos JSON anidados) y le aplica el proceso de limpieza y transformación. Al final muestra un resumen de registros leídos, descartados y corregidos.

## Estructura del repositorio

```
programacion-funcional-reactiva/
├── project.scala                  Versión de Scala y librerías (scala-cli)
├── README.md
└── src/main/scala/
    ├── MainPeliculas.scala        Punto de entrada de PFR-03 y texto del resumen
    ├── models/
    │   └── PeliculaModels.scala   case class de la película, de los JSON anidados y del resumen
    ├── services/
    │   ├── LectorCsv.scala        Lectura del CSV fila por fila (foldLeft)
    │   └── LimpiezaPeliculas.scala  Validación fila por fila, duplicados y resumen
    ├── utils/
    │   └── Validaciones3.scala    Reglas de limpieza y decodificación de JSON
    └── data/                      Aquí se coloca pi_movies_complete.csv (no se sube a GitHub)
```

Las carpetas y archivos de PFR-01 y PFR-02 (`Validaciones2`, `Limpieza`, `LimpiezaArchivo`, `MainLimpieza`, `DatosPrueba`) se mantienen. `Validaciones3` reutiliza tres funciones de `Validaciones2`: `limpiarTextoOpcional`, `validarEnteroObligatorio` y `validarDecimalObligatorio`.

## Descripción de los datos

- Archivo: `pi_movies_complete.csv`, separador `;`, codificación UTF-8, 28 columnas.
- Atributos simples: `adult`, `budget`, `homepage`, `id`, `imdb_id`, `original_language`, `original_title`, `overview`, `popularity`, `poster_path`, `release_date`, `revenue`, `runtime`, `status`, `tagline`, `title`, `video`, `vote_average`, `vote_count`.
- Atributos con JSON anidado (escrito con comillas simples y `None`/`True`/`False` de Python):
  `belongs_to_collection`, `genres`, `production_companies`, `production_countries`, `spoken_languages`, `keywords`, `cast`, `crew` y `ratings`.

## Case class

| case class | Qué representa |
|---|---|
| `Pelicula` | Una película con sus 28 atributos ya limpios |
| `Coleccion`, `Genero`, `CompaniaProductora`, `PaisProduccion`, `IdiomaHablado`, `PalabraClave` | Elementos de los JSON anidados de la película |
| `ActorReparto`, `MiembroEquipo` | Un actor del `cast` y una persona del `crew` |
| `Calificacion` | Una calificación de usuario dentro de `ratings` |
| `PeliculaLimpia`, `ErrorRegistro`, `ResumenLimpieza` | Apoyo para contar correcciones, descartes y armar el resumen |

Los atributos usan camelCase. Como las llaves del JSON vienen en snake_case (`poster_path`, `iso_639_1`), cada case class tiene su decodificador en el companion object con `Decoder.forProductN`, donde se indica qué llave corresponde a cada atributo.

## Lectura del CSV

`LectorCsv.procesarArchivo` abre el archivo con `Using` (se cierra solo al terminar) y lo recorre con un `foldLeft`, de modo que nunca se carga el texto crudo completo en memoria. Recibe una función que combina el acumulado con cada registro.

Algunos registros vienen partidos en varias filas porque el `overview` tiene saltos de línea. Si una fila tiene menos de 28 columnas se guarda como parcial y se une con la fila siguiente hasta completar las 28.

## Limpieza y transformación

| Regla | Qué hace |
|---|---|
| Espacios | Quita espacios de relleno (`trim`) |
| Vacíos | Un texto vacío pasa a `None` |
| Ceros | `budget`, `revenue` y `runtime` en 0 pasan a `None` (significan "desconocido") |
| Filas partidas | Se unen hasta tener 28 columnas |
| JSON de Python | Cambia comillas simples por dobles, `None`/`True`/`False` por `null`/`true`/`false` y los `\xHH` por `\u00HH` |
| JSON truncado | Si el arreglo o el objeto está cortado, se rescatan los elementos completos anteriores al corte |
| `ratings` suelto | Si llega un objeto sin corchetes, se envuelve en un arreglo |
| Duplicados | Si un `id` se repite, se conserva la versión más completa |
| Idioma original | Si `original_language` no está en el catálogo de `spoken_languages`, pasa a `None` |
| Descartes | Se descarta el registro si tiene columnas desalineadas, si `id` no es un entero positivo, si falta `original_title` o `title`, si `adult` o `video` no son booleanos, si `popularity`, `vote_average` o `vote_count` no son números válidos, o si un JSON no tiene formato válido |

Todo se resuelve con `Option`, `Either` y `Try`, sin excepciones sin controlar y sin bucles ni variables mutables.

## Cómo ejecutarlo en Visual Studio Code

1. Instalar la extensión **Scala (Metals)** y tener instalado `scala-cli`.
2. Copiar `pi_movies_complete.csv` en `src/main/scala/data/`.
3. Abrir una terminal en la carpeta donde está `project.scala` y ejecutar:

```
scala-cli run . --main-class leerYLimpiarPeliculas
```

Para usar otra ruta del CSV:

```
scala-cli run . --main-class leerYLimpiarPeliculas -- "C:\ruta\pi_movies_complete.csv"
```

Si la computadora tiene poca memoria, bajar `-Xmx3G` en `project.scala` (por ejemplo a `-Xmx2G`).

## Resultado de la ejecución

Completar con lo que muestre la consola (Tabla 33 del entregable):

| Registros leídos | Descartados | Corregidos | Válidos finales |
|---|---|---|---|
| (completar) | (completar) | (completar) | (completar) |

El programa también imprime una línea de verificación: `leídos − descartados = válidos`.

## Uso de IA generativa

Se usó Claude (Anthropic) como apoyo para ordenar el proyecto con la estructura de las entregas anteriores, reemplazar `cats-effect` por `Try`/`Using`, escribir los decodificadores en camelCase y redactar este README.

Lo que se revisó o corrigió del resultado: (completar con lo que realmente revisaste y cambiaste, por ejemplo: la ejecución con el dataset completo, los números del resumen, los nombres y los comentarios).
