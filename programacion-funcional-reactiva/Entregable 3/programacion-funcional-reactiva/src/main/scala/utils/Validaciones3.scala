package utils

import io.circe.Decoder
import io.circe.parser.decode
import models.*
import utils.Validaciones2.limpiarTextoOpcional
import java.time.LocalDate
import scala.util.{Failure, Success, Try}
import scala.util.matching.Regex

// Reglas de limpieza y validación de PFR-03 (lectura del dataset completo).
// Reutiliza de PFR-01 las funciones de Validaciones2: limpiarTextoOpcional,
// validarEnteroObligatorio y validarDecimalObligatorio.
object Validaciones3:

  private val patronNone: Regex    = ":\\s*None\\b".r
  private val patronTrue: Regex    = ":\\s*True\\b".r
  private val patronFalse: Regex   = ":\\s*False\\b".r
  private val patronHex: Regex     = "\\\\x([0-9a-fA-F]{2})".r
  private val patronCadenas: Regex = """"([^"\\]*(?:\\.[^"\\]*)*)"|'([^'\\]*(?:\\.[^'\\]*)*)'""".r

  def validarTextoObligatorio(texto: String, atributo: String): Either[String, String] =
    limpiarTextoOpcional(texto).toRight(s"$atributo es obligatorio")

  // Función de orden superior: recibe como parámetro la función de conversión
  def convertirObligatorio[A](texto: String, atributo: String, tipo: String)(convertir: String => A): Either[String, A] =
    limpiarTextoOpcional(texto)
      .toRight(s"$atributo es obligatorio")
      .flatMap { limpio =>
        Try(convertir(limpio)).toEither.left.map(e => s"$atributo no es $tipo valido: $limpio (${e.getMessage})")
      }

  def validarEnteroNoNegativo(texto: String, atributo: String): Either[String, Int] =
    convertirObligatorio(texto, atributo, "entero")(_.toInt).flatMap { n =>
      if n >= 0 then Right(n) else Left(s"$atributo no puede ser negativo: $n")
    }

  def validarBooleano(texto: String, atributo: String): Either[String, Boolean] =
    limpiarTextoOpcional(texto) match
      case Some(v) if v.equalsIgnoreCase("true")  => Right(true)
      case Some(v) if v.equalsIgnoreCase("false") => Right(false)
      case _ => Left(s"$atributo no es booleano valido: ${texto.trim}")

  // Entero opcional donde vacío o 0 pasan a None (budget, revenue, runtime).
  // A diferencia de Validaciones2.limpiarEnteroOpcional, avisa si el valor era 0 para contarlo como corrección
  // Devuelve (Option[Long], true si era 0)
  def limpiarEnteroOpcionalConAviso(texto: String, atributo: String): Either[String, (Option[Long], Boolean)] =
    val limpio = texto.trim
    if limpio.isEmpty then Right((None, false))
    else
      Try(limpio.toLong) match
        case Failure(e)            => Left(s"$atributo invalido: $limpio (${e.getMessage})")
        case Success(0L)           => Right((None, true))
        case Success(n) if n < 0L  => Left(s"$atributo negativo: $n")
        case Success(n)            => Right((Some(n), false))

  def validarFechaOpcional(texto: String, atributo: String): Either[String, Option[LocalDate]] =
    limpiarTextoOpcional(texto) match
      case None => Right(None)
      case Some(f) =>
        Try(LocalDate.parse(f)).toEither.map(Some(_)).left.map(_ => s"$atributo fecha invalida: $f")

  // Valida original_language contra el catálogo global de spoken_languages (BD-03 fila 35)
  def validarIdiomaContraCatalogo(idiomaOpt: Option[String], catalogo: Set[String]): (Option[String], Boolean) =
    idiomaOpt match
      case None => (None, false)
      case Some(cod) =>
        val codigo = cod.trim.toLowerCase
        if catalogo.contains(codigo) then (Some(codigo), false) else (None, true)

  // Normaliza diccionarios estilo Python (comillas simples, comillas dobles internas, \xHH, None/True/False)
  def normalizarPythonAJson(texto: String): String =
    val sinHex = patronHex.replaceAllIn(texto, m => Regex.quoteReplacement("\\u00" + m.group(1)))
    val conCadenas = patronCadenas.replaceAllIn(sinHex, m =>
      val limpio =
        if m.group(1) != null then
          "\"" + m.group(1).replace("\\'", "'").replace("\n", "\\n") + "\""
        else
          "\"" + m.group(2).replace("\\\"", "\"").replace("\"", "\\\"").replace("\\'", "'").replace("\n", "\\n") + "\""
      Regex.quoteReplacement(limpio)
    )
    val s1 = patronNone.replaceAllIn(conCadenas, ": null")
    val s2 = patronTrue.replaceAllIn(s1, ": true")
    patronFalse.replaceAllIn(s2, ": false")

  // Decodifica belongs_to_collection; si está truncado rescata id, name y poster_path (BD-03 fila 3)
  def decodificarColeccion(texto: String): Either[String, (Option[Coleccion], Boolean)] =
    limpiarTextoOpcional(texto) match
      case None => Right((None, false))
      case Some(limpio) =>
        val json = normalizarPythonAJson(limpio)
        if json.startsWith("{") && json.endsWith("}") then
          decode[Coleccion](json).map(c => (Some(c), false)).left.map(e => s"belongs_to_collection: ${e.getMessage}")
        else if json.startsWith("{") then
          val cBackdrop = json.lastIndexOf(", \"backdrop_path\":")
          val cPoster   = json.lastIndexOf(", \"poster_path\":")
          val rescatada =
            if cBackdrop > 0 then decode[Coleccion](json.substring(0, cBackdrop) + "}").toOption
            else if cPoster > 0 then decode[Coleccion](json.substring(0, cPoster) + "}").toOption
            else None
          Right((rescatada, true))
        else Left("belongs_to_collection sin formato JSON")

  // Decodifica arreglos JSON; si están truncados rescata objetos completos previos al corte (BD-03 filas 4-10)
  def decodificarListaJson[A: Decoder](texto: String, atributo: String): Either[String, (List[A], Boolean)] =
    limpiarTextoOpcional(texto) match
      case None => Right((Nil, false))
      case Some(limpio) =>
        val json = normalizarPythonAJson(limpio)
        if json.startsWith("[") && json.endsWith("]") then
          decode[List[A]](json).map(l => (l, false)).left.map(e => s"$atributo: ${e.getMessage}")
        else if json.startsWith("[") then
          def rescatar(limite: Int): List[A] =
            val pos = json.lastIndexOf('}', limite)
            if pos < 0 then Nil
            else
              decode[List[A]](json.substring(0, pos + 1) + "]") match
                case Right(lista) => lista
                case Left(_)      => rescatar(pos - 1)

          Right((rescatar(json.length - 1), true))
        else Left(s"$atributo sin formato JSON")

  // Envuelve objeto suelto en arreglo cuando ratings llega sin corchetes (BD-03 fila 19)
  def decodificarRatings(texto: String): Either[String, (List[Calificacion], Boolean)] =
    limpiarTextoOpcional(texto) match
      case None => Right((Nil, false))
      case Some(limpio) =>
        val preparado =
          if limpio.startsWith("[") && limpio.endsWith("]") then Right((limpio, false))
          else if limpio.startsWith("{") && limpio.endsWith("}") then Right((s"[$limpio]", true))
          else Left("ratings sin formato JSON")

        preparado.flatMap { case (json, envuelto) =>
          decode[List[Calificacion]](json).map(l => (l, envuelto)).left.map(e => s"ratings: ${e.getMessage}")
        }