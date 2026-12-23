package services

import models.*
import utils.Validaciones2.{limpiarTextoOpcional, validarDecimalObligatorio, validarEnteroObligatorio}
import utils.Validaciones3.*
import scala.util.Try

// Limpieza y transformación del dataset completo (PFR-03).
object LimpiezaPeliculas:

  // Estado que se va armando mientras se lee el archivo:
  // películas únicas por id, cantidad de duplicados encontrados y registros descartados
  private final case class Acumulado(
                                      unicas: Map[Int, PeliculaLimpia],
                                      duplicados: Int,
                                      errores: List[ErrorRegistro]
                                    )

  // Valida y limpia una fila de 28 columnas. Devuelve Left si el registro no se puede recuperar
  def validarFila(numFila: Int, campos: List[String], unidaPorSalto: Boolean): Either[ErrorRegistro, PeliculaLimpia] =
    if campos.length != LectorCsv.columnasEsperadas then
      Left(ErrorRegistro(numFila, s"Registro desalineado (${campos.length} columnas)"))
    else
      val resultado = for
        id          <- validarEnteroObligatorio(campos(5), "id")
        adult       <- validarBooleano(campos(0), "adult")
        colTupla    <- decodificarColeccion(campos(1))
        budgetTupla <- limpiarEnteroOpcionalConAviso(campos(2), "budget")
        genTupla    <- decodificarListaJson[Genero](campos(3), "genres")
        origTitle   <- validarTextoObligatorio(campos(8), "original_title")
        popularity  <- validarDecimalObligatorio(campos(10), "popularity")
        compTupla   <- decodificarListaJson[CompaniaProductora](campos(12), "production_companies")
        paisTupla   <- decodificarListaJson[PaisProduccion](campos(13), "production_countries")
        relDate     <- validarFechaOpcional(campos(14), "release_date")
        revTupla    <- limpiarEnteroOpcionalConAviso(campos(15), "revenue")
        runTupla    <- limpiarEnteroOpcionalConAviso(campos(16), "runtime")
        langTupla   <- decodificarListaJson[IdiomaHablado](campos(17), "spoken_languages")
        title       <- validarTextoObligatorio(campos(20), "title")
        video       <- validarBooleano(campos(21), "video")
        voteAvg     <- validarDecimalObligatorio(campos(22), "vote_average")
        voteCnt     <- validarEnteroNoNegativo(campos(23), "vote_count")
        kwTupla     <- decodificarListaJson[PalabraClave](campos(24), "keywords")
        castTupla   <- decodificarListaJson[ActorReparto](campos(25), "cast")
        crewTupla   <- decodificarListaJson[MiembroEquipo](campos(26), "crew")
        ratTupla    <- decodificarRatings(campos(27))
      yield
        val pelicula = Pelicula(
          id = id,
          adult = adult,
          belongsToCollection = colTupla._1,
          budget = budgetTupla._1,
          genres = genTupla._1,
          homepage = limpiarTextoOpcional(campos(4)),
          imdbId = limpiarTextoOpcional(campos(6)),
          originalLanguage = limpiarTextoOpcional(campos(7)).map(_.toLowerCase),
          originalTitle = origTitle,
          overview = limpiarTextoOpcional(campos(9)),
          popularity = popularity,
          posterPath = limpiarTextoOpcional(campos(11)),
          productionCompanies = compTupla._1,
          productionCountries = paisTupla._1,
          releaseDate = relDate,
          revenue = revTupla._1,
          runtime = runTupla._1.map(_.toInt),
          spokenLanguages = langTupla._1,
          status = limpiarTextoOpcional(campos(18)),
          tagline = limpiarTextoOpcional(campos(19)),
          title = title,
          video = video,
          voteAverage = voteAvg,
          voteCount = voteCnt,
          keywords = kwTupla._1,
          cast = castTupla._1,
          crew = crewTupla._1,
          ratings = ratTupla._1
        )

        // Pares (se cumplió la condición, texto de la corrección). Solo se conservan los verdaderos
        val motivos = List(
          unidaPorSalto -> "Registro unido por saltos de linea en overview",
          (campos(5) != campos(5).trim || campos(10) != campos(10).trim) -> "Espacios de relleno eliminados (trim)",
          budgetTupla._2 -> "budget 0 convertido a None",
          revTupla._2    -> "revenue 0 convertido a None",
          runTupla._2    -> "runtime 0 convertido a None",
          colTupla._2    -> "belongs_to_collection truncado rescatado",
          genTupla._2    -> "genres truncado rescatado",
          compTupla._2   -> "production_companies truncado rescatado",
          paisTupla._2   -> "production_countries truncado rescatado",
          langTupla._2   -> "spoken_languages truncado rescatado",
          kwTupla._2     -> "keywords truncado rescatado",
          castTupla._2   -> "cast truncado rescatado",
          crewTupla._2   -> "crew truncado rescatado",
          ratTupla._2    -> "ratings objeto suelto envuelto en arreglo"
        ).collect { case (true, msg) => msg }

        PeliculaLimpia(pelicula, motivos)

      resultado.left.map(msg => ErrorRegistro(numFila, msg))

  // Mide qué tan completa está una película: atributos opcionales presentes + tamaño de sus listas
  private def completitud(p: Pelicula): Int =
    List(
      p.belongsToCollection, p.budget, p.homepage, p.imdbId,
      p.originalLanguage, p.overview, p.posterPath, p.releaseDate,
      p.revenue, p.runtime, p.status, p.tagline
    ).count(_.isDefined) + p.genres.size + p.cast.size + p.crew.size + p.keywords.size + p.ratings.size

  // Cuando un id aparece dos veces se conserva la versión más completa (ej. id 159849)
  def consolidarDuplicado(previa: PeliculaLimpia, actual: PeliculaLimpia): PeliculaLimpia =
    val mejor = if completitud(actual.pelicula) > completitud(previa.pelicula) then actual else previa
    if mejor.motivosCorreccion.contains("Duplicado consolidado por id") then mejor
    else mejor.copy(motivosCorreccion = "Duplicado consolidado por id" :: mejor.motivosCorreccion)

  // Función que recibe el foldLeft de LectorCsv: suma una fila más al acumulado
  private def acumularFila(acc: Acumulado, numFila: Int, campos: List[String], unidaPorSalto: Boolean): Acumulado =
    validarFila(numFila, campos, unidaPorSalto) match
      case Left(error) =>
        acc.copy(errores = error :: acc.errores)
      case Right(registro) =>
        val id = registro.pelicula.id
        acc.unicas.get(id) match
          case None =>
            acc.copy(unicas = acc.unicas.updated(id, registro))
          case Some(previa) =>
            acc.copy(
              unicas = acc.unicas.updated(id, consolidarDuplicado(previa, registro)),
              duplicados = acc.duplicados + 1
            )

  // Valida original_language contra el catálogo global de spoken_languages (BD-03 fila 35)
  def validarIdiomas(registros: List[PeliculaLimpia]): List[PeliculaLimpia] =
    val catalogo = registros.flatMap(_.pelicula.spokenLanguages.map(_.codigoIso.trim.toLowerCase)).toSet
    registros.map { item =>
      val (idioma, invalido) = validarIdiomaContraCatalogo(item.pelicula.originalLanguage, catalogo)
      if invalido then
        item.copy(
          pelicula = item.pelicula.copy(originalLanguage = idioma),
          motivosCorreccion = "original_language fuera de catalogo -> None" :: item.motivosCorreccion
        )
      else item
    }

  // Agrupa los mensajes de error por tipo: el texto antes de los dos puntos o del paréntesis
  private def tipoError(motivo: String): String =
    motivo.takeWhile(c => c != ':' && c != '(').trim

  // Cuenta cuántas veces aparece cada texto de una lista
  private def contar(textos: List[String]): Map[String, Int] =
    textos.foldLeft(Map.empty[String, Int]) { (acc, texto) =>
      acc.updated(texto, acc.getOrElse(texto, 0) + 1)
    }

  // Lee el CSV completo, limpia cada registro y arma el resumen (Tablas 33 y 34)
  def ejecutarLimpieza(rutaCsv: String): Try[ResumenLimpieza] =
    val inicial = Acumulado(Map.empty, 0, List.empty)

    LectorCsv.procesarArchivo(rutaCsv, inicial)(acumularFila).map { case (filasLeidas, filasUnidas, acumulado) =>
      val finales = validarIdiomas(acumulado.unicas.values.toList)
      val errores = acumulado.errores.reverse

      val conteoCorrecciones = contar(finales.flatMap(_.motivosCorreccion))
      val conteoDescartes = contar(errores.map(e => s"Descartado: ${tipoError(e.motivo)}"))
      val conteoDuplicados =
        if acumulado.duplicados > 0 then Map("Filas duplicadas eliminadas por id" -> acumulado.duplicados)
        else Map.empty[String, Int]

      ResumenLimpieza(
        filasLeidas = filasLeidas,
        filasUnidas = filasUnidas,
        registrosLeidos = filasLeidas - filasUnidas,
        duplicadosEliminados = acumulado.duplicados,
        descartados = errores.size + acumulado.duplicados,
        corregidos = finales.count(_.motivosCorreccion.nonEmpty),
        validosFinales = finales.size,
        motivosConteo = conteoCorrecciones ++ conteoDescartes ++ conteoDuplicados,
        errores = errores
      )
    }
