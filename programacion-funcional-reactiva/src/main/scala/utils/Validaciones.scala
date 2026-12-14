package utils

import scala.util.matching.Regex
import scala.util.{Try, Success, Failure}

object Validaciones {
  private val patronNone: Regex = ":\\s*None\\b".r
  private val patronTrue: Regex = ":\\s*True\\b".r
  private val patronFalse: Regex = ":\\s*False\\b".r
  private val patronApertura: Regex = "([{,\\[:]\\s*)'".r
  private val patronCierre: Regex = "'(\\s*[},\\]:])".r
  // Función de orden superior: recibe cómo convertir el texto
  private def convertirObligatorio[A](texto: String, nombre: String)(convertir: String => A): Either[String, A] =
    limpiarTextoOpcional(texto)
      .toRight(s"$nombre es obligatorio")
      .flatMap { limpio =>
        Try(convertir(limpio)).toEither.left.map(e => s"$nombre no es un numero valido: $limpio | Error: ${e.getMessage}")
      }

  def validarEnteroObligatorio(texto: String, nombre: String): Either[String, Int] =
  convertirObligatorio(texto, nombre)(_.toInt)
    .filterOrElse(_ > 0, s"$nombre debe ser positivo: ${texto.trim}")
    
//Funcion que limpia atributos enteros opcionales donde vacio o 0 equivalen a "Desconocido"
  def limpiarEnteroOpcional(textoEntrada: String, nombreAtributo: String): Either[String, Option[Long]] =
    val textoLimpio = textoEntrada.trim

    if textoLimpio.isEmpty then Right(None)
    else {
      Try(textoLimpio.toLong) match {
        case Failure(e) => Left(s"$nombreAtributo no es un numero entero valido: $textoLimpio | Error: ${e.getMessage}")
        case Success(0L) => Right(None)
        case Success(n) if n < 0L => Left(s"$nombreAtributo no puede ser negativo: $n")
        case Success(n) => Right(Some(n))
      }
    }

//Funcion que limpia y valida un atributo entero obligatorio y positivo
  def validarEnteroObligatorio(textoEntrada: String, nombreAtributo: String): Either[String, Int] =
    val textoLimpio = textoEntrada.trim

    if textoLimpio.isEmpty then Left(s"$nombreAtributo es obligatorio")
    else
      Try(textoLimpio.toInt) match {
        case Failure(e) => Left(s"$nombreAtributo no es un numero entero valido: $textoLimpio | Error: ${e.getMessage}")
        case Success(n) if n <= 0 => Left(s"$nombreAtributo debe ser positivo: $n")
        case Success(n) => Right(n)
      }

//Funcion que limpia espacios de relleno y valida un atributo decimal obligatorio, finito y no negativo
  def validarDecimalObligatorio(textoEntrada: String, nombreAtributo: String): Either[String, Double] =
    val textoLimpio = textoEntrada.trim

    if textoLimpio.isEmpty then Left(s"$nombreAtributo es obligatorio")
    else
      Try(textoLimpio.toDouble) match {
        case Failure(e) => Left(s"$nombreAtributo no es un numero decimal valido: $textoLimpio | Error: ${e.getMessage}")
        case Success(n) if !n.isFinite => Left(s"$nombreAtributo debe ser un numero finito: $n")
        case Success(n) if n < 0.0 => Left(s"$nombreAtributo no puede ser negativo: $n")
        case Success(n) => Right(n)
      }
//Limpia espacios de relleno y modela campos de texto vacíos como ausencia explícita
  def limpiarTextoOpcional(textoEntrada: String): Option[String] =
    val textoLimpio = textoEntrada.trim
    if textoLimpio.isEmpty then None else Some(textoLimpio)

//Valida que original_language exista dentro del catálogo de spoken_languages
  def validarIdiomaOriginal(idiomaOriginal: String, catalogoIdiomas: List[String]): Either[String, Option[String]] =
    limpiarTextoOpcional(idiomaOriginal) match {
      case None => Right(None)
      case Some(texto) =>
        val codigo = texto.toLowerCase
        val catalogoNormalizado = catalogoIdiomas.map(_.trim.toLowerCase)
        if catalogoNormalizado.contains(codigo) then Right(Some(codigo))
        else Left(s"original_language: $codigo no pertenece al catalogo de spoken_languages")
    }
//Valida que una línea del CSV conserve el número esperado de columnas
  def validarEstructuraFila(lineaCruda: String, columnasEsperadas: Int): Either[String, List[String]] =
    if lineaCruda.trim.isEmpty then Left("La linea de registro esta vacia")
    else
      val campos = lineaCruda.split(";", -1).toList
      if campos.length == columnasEsperadas then Right(campos)
      else Left(s"Registro desalineado: se esperaban $columnasEsperadas columnas, pero se encontraron ${campos.length}")

//Normaliza JSON tipo Python a JSON estándar
  def normalizarJson(textoEntrada: String, nombreAtributo: String): Either[String, String] =
    val textoLimpio = textoEntrada.trim

    if textoLimpio.isEmpty then Left(s"$nombreAtributo está vacío.")
    else
      val paso1 = patronNone.replaceAllIn(textoLimpio, ": null")
      val paso2 = patronTrue.replaceAllIn(paso1, ": true")
      val paso3 = patronFalse.replaceAllIn(paso2, ": false")
      val paso4 = patronApertura.replaceAllIn(paso3, "$1\"")
      val paso5 = patronCierre.replaceAllIn(paso4, "\"$1")
      Right(paso5)

// Valida que un campo JSON (objeto o arreglo) no llegue truncado
  def validarJsonCompleto(textoEntrada: String, nombreAtributo: String): Either[String, String] =
    val textoLimpio = textoEntrada.trim

    val esArregloCompleto = textoLimpio.startsWith("[") && textoLimpio.endsWith("]")
    val esObjetoCompleto = textoLimpio.startsWith("{") && textoLimpio.endsWith("}")

    if textoLimpio.isEmpty then Left(s"$nombreAtributo está vacío.")
    else if esArregloCompleto || esObjetoCompleto then Right(textoLimpio)
    else if textoLimpio.startsWith("[") || textoLimpio.startsWith("{") then Left(s"$nombreAtributo esta truncado")
    else
      Left(s"$nombreAtributo no tiene un formato JSON válido")

// Asegura que el atributo ratings tenga formato de arreglo JSON, envolviendo objetos sueltos
  def normalizarRatings(textoEntrada: String): Either[String, String] =
    val textoLimpio = textoEntrada.trim

    if textoLimpio.isEmpty then Left("ratings esta vacio...")
    else if textoLimpio.startsWith("[") && textoLimpio.endsWith("]") then Right(textoLimpio)
    else if textoLimpio.startsWith("{") && textoLimpio.endsWith("}") then Right(s"[$textoLimpio]")
    else Left("El campo ratings no tiene una estructura JSON válida")
}

