import utils.Validaciones._


 // Codigo con Limpieza de Datos Paso a Paso realizado por el Grupo 
@main def ejecutarPruebas: Unit =
  println("=== REGLAS DE LIMPIEZA Y VALIDACION ===")
  // 1. limpiarEnteroOpcional
  println("1a. Valido   => " + limpiarEnteroOpcional("1350000", "budget"))
  println("1b. Cero     => " + limpiarEnteroOpcional("0", "budget"))
  println("1c. Invalido => " + limpiarEnteroOpcional("-500", "budget"))

  // 2. validarEnteroObligatorio
  println("2a. Valido   => " + validarEnteroObligatorio("100   ", "id"))
  println("2b. Invalido => " + validarEnteroObligatorio("abc", "id"))

  // 3. validarDecimalObligatorio
  println("3a. Valido   => " + validarDecimalObligatorio("4.60786   ", "popularity"))
  println("3b. Invalido => " + validarDecimalObligatorio("-1.5", "popularity"))

  // 4. limpiarTextoOpcional
  println("4a. Valido   => " + limpiarTextoOpcional("  Released  "))
  println("4b. Vacio    => " + limpiarTextoOpcional("   "))

  // 5. validarIdiomaOriginal
  println("5a. Valido   => " + validarIdiomaOriginal("en", List("en", "es")))
  println("5b. Invalido => " + validarIdiomaOriginal("ab", List("hi")))

  // 6. validarEstructuraFila
  println("6a. Valido   => " + validarEstructuraFila("100;Lock Stock;en", 3))
  println("6b. Invalido => " + validarEstructuraFila("100;Toys in the Attic", 3))

  // 7. normalizarJson
  println("7a. Valido   => " + normalizarJson("{'id': 96665, 'backdrop_path': None}", "belongs_to_collection"))
  println("7b. Invalido => " + normalizarJson("   ", "belongs_to_collection"))

  // 8. validarJsonCompleto
  println("8a. Valido   => " + validarJsonCompleto("""[{"id": 35, "name": "Comedy"}]""", "genres"))
  println("8b. Invalido => " + validarJsonCompleto("""[{"id": 35, "name": "Com""", "genres"))

  // 9. normalizarRatings
  println("9a. Valido   => " + normalizarRatings("""{"userId":92908,"rating":2.0}"""))
  println("9b. Invalido => " + normalizarRatings("""{"userId":92908"""))