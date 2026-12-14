package services

import data.DatosPrueba._
import utils.Validaciones2._

// Resumen de aplicar una regla sobre una colección
case class ResultadoRegla(regla: String, validos: Int, errores: List[String]) {
  val invalidos: Int = errores.size
  val total: Int = validos + invalidos
}

object Limpieza {
  // Función de orden superior: aplica cualquier regla y separa errores de válidos
  def aplicarRegla[A, B](nombre: String, datos: List[A])(regla: A => Either[String, B]): ResultadoRegla =
    val (errores, validos) = datos.map(regla).partitionMap(identity)
    ResultadoRegla(nombre, validos.size, errores)

  // Compone las reglas 4, 7 y 8: vacío es None, texto cortado es Left
  def limpiarJson(texto: String, atributo: String): Either[String, Option[String]] =
    limpiarTextoOpcional(texto) match {
      case None => Right(None)
      case Some(limpio) =>
        normalizarJson(limpio, atributo)
          .flatMap(json => validarJsonCompleto(json, atributo))
          .map(Some(_))
    }

  // Deja solo las celdas que sí tienen contenido
  private def conTexto(celdas: List[String]): List[String] =
    celdas.flatMap(limpiarTextoOpcional)

  // Aplica las 9 reglas del catálogo PFR-01 a la colección de prueba
  def aplicarTodas: List[ResultadoRegla] =
    List(
      aplicarRegla("1. Entero opcional (budget)", budgets)(limpiarEnteroOpcional(_, "budget")),
      aplicarRegla("2. Entero obligatorio (id)", ids)(validarEnteroObligatorio(_, "id")),
      aplicarRegla("3. Decimal obligatorio (popularity)", popularidades)(validarDecimalObligatorio(_, "popularity")),
      aplicarRegla("4. Texto opcional (overview)", overviews)(t => limpiarTextoOpcional(t).toRight("overview ausente")),
      aplicarRegla("5. Idioma original", idiomas)(validarIdiomaOriginal(_, catalogoIdiomas)),
      aplicarRegla("6. Estructura de fila", lineas)(validarEstructuraFila(_, columnasEsperadas)),
      aplicarRegla("7. Normalizar JSON (collection)", conTexto(colecciones))(normalizarJson(_, "belongs_to_collection")),
      aplicarRegla("8. JSON completo (genres)", conTexto(generos))(validarJsonCompleto(_, "genres")),
      aplicarRegla("9. Normalizar ratings", ratings)(normalizarRatings)
    )
}
