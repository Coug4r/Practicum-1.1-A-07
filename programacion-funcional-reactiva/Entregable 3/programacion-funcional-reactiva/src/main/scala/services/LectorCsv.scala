package services

import com.github.tototoshi.csv.{CSVFormat, CSVReader, DefaultCSVFormat}
import java.io.File
import scala.util.{Try, Using}

// Lectura del CSV fila por fila, sin cargar todo el texto crudo en memoria.
object LectorCsv:

  // El dataset tiene 28 columnas por registro
  val columnasEsperadas: Int = 28

  // El CSV usa ; como separador y " como comilla
  private val formatoCsv: CSVFormat = new DefaultCSVFormat:
    override val delimiter: Char  = ';'
    override val quoteChar: Char  = '"'
    override val escapeChar: Char = '"'

  // Indica a Using cómo cerrar el lector cuando termine el procesamiento
  private given Using.Releasable[CSVReader] with
    def release(lector: CSVReader): Unit = lector.close()

  // Recorre el archivo con un foldLeft. Cada registro completo se entrega a la función recibida,
  // que combina el acumulado anterior con el registro nuevo y devuelve el acumulado actualizado.
  // Los registros que el CSV partió en varias filas (saltos de línea dentro de overview) se unen.
  // Devuelve (filasLeidas, filasUnidas, acumuladoFinal).
  def procesarArchivo[B](ruta: String, inicial: B)(
    procesarFila: (B, Int, List[String], Boolean) => B
  ): Try[(Int, Int, B)] =
    Using(CSVReader.open(new File(ruta), "UTF-8")(formatoCsv)) { lector =>
      // Estado del foldLeft: (filasLeidas, filasUnidas, filaParcial, acumulado)
      val estadoInicial = (0, 0, Option.empty[List[String]], inicial)

      val (totalLeidas, totalUnidas, parcialFinal, acumulado) =
        lector.iterator.drop(1).foldLeft(estadoInicial) { case ((n, unidas, parcialOpt, acc), filaSeq) =>
          val numFila = n + 1
          val fila = filaSeq.toList

          parcialOpt match
            case None =>
              if fila.length < columnasEsperadas && fila.nonEmpty then
                // Fila corta: puede ser el inicio de un registro partido, se guarda como parcial
                (numFila, unidas, Some(fila), acc)
              else
                // Fila completa (o vacía/larga): se procesa de una vez
                (numFila, unidas, None, procesarFila(acc, numFila, fila, false))

            case Some(parcial) =>
              // Se pega el inicio de esta fila al último campo de la fila parcial
              val combinada =
                if fila.isEmpty then parcial
                else (parcial.init :+ s"${parcial.last} ${fila.head}") ++ fila.tail

              if combinada.length == columnasEsperadas then
                (numFila, unidas + 1, None, procesarFila(acc, numFila, combinada, true))
              else if combinada.length < columnasEsperadas then
                (numFila, unidas + 1, Some(combinada), acc)
              else
                // La unión se pasó de columnas: la parcial y la fila actual eran registros distintos
                val conParcial = procesarFila(acc, numFila - 1, parcial, false)
                (numFila, unidas, None, procesarFila(conParcial, numFila, fila, false))
        }

      // Si el archivo termina con una fila parcial sin completar, se procesa tal como quedó
      val acumuladoFinal = parcialFinal match
        case Some(suelta) => procesarFila(acumulado, totalLeidas, suelta, false)
        case None         => acumulado

      (totalLeidas, totalUnidas, acumuladoFinal)
    }
