package services

import java.io.{BufferedWriter, FileOutputStream, OutputStreamWriter}
import java.nio.charset.StandardCharsets.UTF_8
import scala.collection.mutable
import scala.io.{Codec, Source}
import scala.util.Using
import utils.Validaciones2._
import services.Limpieza.limpiarJson

object LimpiezaDataset {
  private val columnasEsperadas = 28
  private val columnasJson = List(
    "belongs_to_collection", "genres", "production_companies",
    "production_countries", "spoken_languages"
  )
  private val patronIdioma = "iso_639_1['\"]?\\s*:\\s*['\"]([A-Za-z]+)['\"]".r

  /** Limpia una fila. Left = fila rechazada (error crítico).
   *  Right = (fila limpia, advertencias de campos no críticos que se dejaron vacíos). */
  def limpiarFila(
      campos: Vector[String],
      idx: Map[String, Int]
  ): Either[String, (Vector[String], List[String])] =
    val advertencias = mutable.ListBuffer.empty[String]
    var fila = campos.map(_.trim)

    def col(nombre: String): Option[String] = idx.get(nombre).map(campos(_))
    def poner(nombre: String, valor: String): Unit =
      idx.get(nombre).foreach(i => fila = fila.updated(i, valor))

    // Campos no críticos: si fallan, se deja vacío y se registra advertencia
    def suave(nombre: String, r: Either[String, Option[String]]): Unit =
      r match
        case Right(v) => poner(nombre, v.getOrElse(""))
        case Left(e)  => poner(nombre, ""); advertencias += s"$nombre -> $e"

    // Campos críticos: id y popularity (si falla, se rechaza la fila)
    val criticos: Either[String, Unit] =
      for
        id  <- validarEnteroObligatorio(col("id").getOrElse(""), "id")
        pop <- col("popularity") match
                 case Some(p) => validarDecimalObligatorio(p, "popularity").map(Some(_))
                 case None    => Right(None)
      yield
        poner("id", id.toString)
        pop.foreach(p => poner("popularity", p.toString))

    criticos.map { _ =>
      // budget: vacío o 0 => desconocido (vacío)
      col("budget").foreach { b =>
        suave("budget", limpiarEnteroOpcional(b, "budget").map(_.map(_.toString)))
      }

      col("overview").foreach(o => poner("overview", limpiarTextoOpcional(o).getOrElse("")))

      // idioma original contra el catálogo de spoken_languages de la misma fila
      for
        lang <- col("original_language")
        sl   <- col("spoken_languages")
      do
        val catalogo = patronIdioma.findAllMatchIn(sl).map(_.group(1)).toList
        suave("original_language", validarIdiomaOriginal(lang, catalogo))

      // columnas JSON: normaliza comillas/None/True/False y detecta truncados
      columnasJson.filter(idx.contains).foreach { c =>
        suave(c, limpiarJson(col(c).get, c))
      }

      col("ratings").foreach { r =>
        limpiarTextoOpcional(r) match
          case None    => poner("ratings", "")
          case Some(t) => suave("ratings", normalizarRatings(t).map(Some(_)))
      }

      (fila, advertencias.toList)
    }
}

@main def limpiarDataset(entrada: String, salida: String): Unit =
  val rechazados = salida + ".rechazados.txt"
  val advertenciasPorTipo = mutable.Map.empty[String, Int].withDefaultValue(0)
  val idsVistos = mutable.HashSet.empty[String]
  var leidas, escritas, descartadas = 0L

  def writer(ruta: String) =
    new BufferedWriter(new OutputStreamWriter(new FileOutputStream(ruta), UTF_8), 1 << 16)

  Using.resources(Source.fromFile(entrada)(Codec.UTF8), writer(salida), writer(rechazados)) {
    (fuente, out, rej) =>
      val lineas = fuente.getLines()
      val cabecera = lineas.next()
      val nombres = cabecera.split(";", -1).map(_.trim).toVector

      require(
        nombres.length == 28,
        s"La cabecera tiene ${nombres.length} columnas, se esperaban 28"
      )
      val idx = nombres.zipWithIndex.toMap
      out.write(cabecera); out.newLine()

      var numLinea = 1L
      for linea <- lineas do
        numLinea += 1; leidas += 1

        val resultado = for
          campos <- utils.Validaciones2.validarEstructuraFila(linea, 28).map(_.toVector)
          limpia <- services.LimpiezaDataset.limpiarFila(campos, idx)
          (fila, adv) = limpia
          _ <- Either.cond(idsVistos.add(fila(idx("id"))), (), s"id duplicado: ${fila(idx("id"))}")
        yield (fila, adv)

        resultado match
          case Right((fila, adv)) =>
            out.write(fila.mkString(";")); out.newLine()
            escritas += 1
            adv.foreach(a => advertenciasPorTipo(a.takeWhile(_ != ' ')) += 1)
          case Left(error) =>
            rej.write(s"linea $numLinea | $error"); rej.newLine()
            descartadas += 1

        if leidas % 100000 == 0 then println(s"  ...$leidas filas procesadas")
  }

  println(s"\nLeídas: $leidas | Escritas: $escritas | Rechazadas: $descartadas")
  println("Campos vaciados por columna (no críticos):")
  advertenciasPorTipo.toList.sortBy(-_._2).foreach((c, n) => println(f"  $c%-25s $n%d"))
  println(s"\nSalida:     $salida\nRechazadas: $rechazados")