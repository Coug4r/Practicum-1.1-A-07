import models.ResumenLimpieza
import services.LimpiezaPeliculas
import scala.util.{Failure, Success}

// Arma el texto del resumen que se muestra en consola (base de las Tablas 33 y 34)
private def textoResumen(rutaCsv: String, resumen: ResumenLimpieza): String =
  val textoMotivos = resumen.motivosConteo.toList
    .sortBy { case (_, n) => -n }
    .map { case (motivo, n) => s"  - $motivo: $n" }
    .mkString("\n")

  // Solo se muestran los primeros errores para no llenar la consola
  val textoErrores =
    if resumen.errores.isEmpty then "  Ninguno"
    else
      val primeros = resumen.errores.take(10).map(e => s"  Fila ${e.numeroFila}: ${e.motivo}").mkString("\n")
      val restantes = resumen.errores.size - 10
      if restantes > 0 then s"$primeros\n  ... y $restantes mas" else primeros

  val cuadra = resumen.registrosLeidos - resumen.descartados == resumen.validosFinales

  s"""=== RESUMEN DE LECTURA Y LIMPIEZA (PFR-03) ===
     |Archivo                  : $rutaCsv
     |Filas leidas del CSV     : ${resumen.filasLeidas}
     |Filas partidas unidas    : ${resumen.filasUnidas}
     |Registros leidos         : ${resumen.registrosLeidos}
     |Duplicados eliminados    : ${resumen.duplicadosEliminados}
     |Registros descartados    : ${resumen.descartados}
     |Registros corregidos     : ${resumen.corregidos}
     |Registros validos finales: ${resumen.validosFinales}
     |Verificacion (leidos - descartados = validos): ${if cuadra then "OK" else "NO CUADRA"}
     |
     |=== MOTIVOS DE CORRECCION / DESCARTE ===
     |$textoMotivos
     |
     |=== ERRORES IRRECUPERABLES (primeros 10) ===
     |$textoErrores""".stripMargin

// Punto de entrada de PFR-03. La ruta del CSV es opcional: si no se indica,
// usa src/main/scala/data/pi_movies_complete.csv
@main def leerYLimpiarPeliculas(argumentos: String*): Unit =
  val rutaCsv = argumentos.headOption.getOrElse("src/main/scala/data/pi_movies_complete.csv")
  println(s"Leyendo $rutaCsv ...")
  LimpiezaPeliculas.ejecutarLimpieza(rutaCsv) match
    case Failure(error)   => println(s"Error al leer el archivo: ${error.getMessage}")
    case Success(resumen) => println(textoResumen(rutaCsv, resumen))