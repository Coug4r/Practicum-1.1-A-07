package models

import io.circe.Decoder
import java.time.LocalDate

// ---------------------------------------------------------------------------
// Estructuras de los atributos JSON anidados (BD-03, Tabla 5).
// Los atributos se escriben en camelCase. El nombre original de la llave JSON
// se indica en el decodificador que está en el companion object de cada una.
// ---------------------------------------------------------------------------
final case class Coleccion(id: Int, name: String, posterPath: Option[String], backdropPath: Option[String])

object Coleccion:
  given Decoder[Coleccion] =
    Decoder.forProduct4("id", "name", "poster_path", "backdrop_path")(Coleccion.apply)

final case class Genero(id: Int, name: String)

object Genero:
  given Decoder[Genero] =
    Decoder.forProduct2("id", "name")(Genero.apply)

final case class CompaniaProductora(id: Int, name: String)

object CompaniaProductora:
  given Decoder[CompaniaProductora] =
    Decoder.forProduct2("id", "name")(CompaniaProductora.apply)

final case class PaisProduccion(codigoIso: String, name: String)

object PaisProduccion:
  given Decoder[PaisProduccion] =
    Decoder.forProduct2("iso_3166_1", "name")(PaisProduccion.apply)

final case class IdiomaHablado(codigoIso: String, name: String)

object IdiomaHablado:
  given Decoder[IdiomaHablado] =
    Decoder.forProduct2("iso_639_1", "name")(IdiomaHablado.apply)

final case class PalabraClave(id: Int, name: String)

object PalabraClave:
  given Decoder[PalabraClave] =
    Decoder.forProduct2("id", "name")(PalabraClave.apply)

final case class ActorReparto(
                               castId: Int,
                               character: String,
                               creditId: String,
                               gender: Int,
                               id: Int,
                               name: String,
                               order: Option[Int],
                               profilePath: Option[String]
                             )

object ActorReparto:
  given Decoder[ActorReparto] =
    Decoder.forProduct8("cast_id", "character", "credit_id", "gender", "id", "name", "order", "profile_path")(ActorReparto.apply)

final case class MiembroEquipo(
                                creditId: String,
                                department: String,
                                gender: Int,
                                id: Int,
                                job: String,
                                name: String,
                                profilePath: Option[String]
                              )

object MiembroEquipo:
  given Decoder[MiembroEquipo] =
    Decoder.forProduct7("credit_id", "department", "gender", "id", "job", "name", "profile_path")(MiembroEquipo.apply)

final case class Calificacion(userId: Int, rating: Double, timestamp: Option[Long])

object Calificacion:
  given Decoder[Calificacion] =
    Decoder.forProduct3("userId", "rating", "timestamp")(Calificacion.apply)

// ---------------------------------------------------------------------------
// Entidad principal del dataset: una película con sus 28 atributos limpios.
// ---------------------------------------------------------------------------
final case class Pelicula(
                           id: Int,
                           adult: Boolean,
                           belongsToCollection: Option[Coleccion],
                           budget: Option[Long],
                           genres: List[Genero],
                           homepage: Option[String],
                           imdbId: Option[String],
                           originalLanguage: Option[String],
                           originalTitle: String,
                           overview: Option[String],
                           popularity: Double,
                           posterPath: Option[String],
                           productionCompanies: List[CompaniaProductora],
                           productionCountries: List[PaisProduccion],
                           releaseDate: Option[LocalDate],
                           revenue: Option[Long],
                           runtime: Option[Int],
                           spokenLanguages: List[IdiomaHablado],
                           status: Option[String],
                           tagline: Option[String],
                           title: String,
                           video: Boolean,
                           voteAverage: Double,
                           voteCount: Int,
                           keywords: List[PalabraClave],
                           cast: List[ActorReparto],
                           crew: List[MiembroEquipo],
                           ratings: List[Calificacion]
                         )

// ---------------------------------------------------------------------------
// Estructuras de apoyo para el resumen de lectura y limpieza (Tablas 33 y 34).
// ---------------------------------------------------------------------------

// Película ya limpia junto con la lista de correcciones que se le aplicaron
final case class PeliculaLimpia(pelicula: Pelicula, motivosCorreccion: List[String])

// Registro que no se pudo recuperar y se descartó
final case class ErrorRegistro(numeroFila: Int, motivo: String)

final case class ResumenLimpieza(
                                  filasLeidas: Int,          // filas físicas del CSV, sin la cabecera
                                  filasUnidas: Int,          // filas que eran continuación de otra y se unieron
                                  registrosLeidos: Int,      // registros lógicos = filasLeidas - filasUnidas
                                  duplicadosEliminados: Int,
                                  descartados: Int,          // errores irrecuperables + duplicados eliminados
                                  corregidos: Int,           // registros finales que tuvieron al menos una corrección
                                  validosFinales: Int,
                                  motivosConteo: Map[String, Int],
                                  errores: List[ErrorRegistro]
                                )
