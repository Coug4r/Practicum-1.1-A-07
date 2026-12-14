package data

// Valores crudos del dataset; el comentario indica el id de origen
object DatosPrueba {
  // ids 100, 100010, 100017, 100032, 100042, 100046, 100085, 100089, 100167, 100183, 100185, 100196
  // El relleno de espacios es el descrito en la Tabla 7
  val ids: List[String] = List("100   ", "100010   ", "100017   ", "100032   ", "100042   ", "100046   ", "100085   ", "100089   ", "100167   ", "100183   ", "100185   ", "100196   ")

  val budgets: List[String] = List("1350000", "0", "0", "0", "40000000", "0", "0", "0", "0", "3000000", "0", "0")

  val popularidades: List[String] = List("4.60786   ", "0.769266   ", "2.964103   ", "1.315925   ", "15.402597   ", "3.403206   ", "0.039978   ", "2.554387   ", "0.565625   ", "2.438754   ", "1e-06   ", "0.300345   ")

  val overviews: List[String] = List(
    "An offbeat romantic comedy about a silver-painted street performer and the soft spoken zoo worker who falls for him.", // 100046
    "An ex-cons future is threatened by his brother's involvement with drugs.", // 100167
    "A once-famous painter rediscovers inspiration when he befriends a sleepwalking cannibal.", // 100275
    "" // 101352, faltante según la Tabla 7
  )

  // Los 12 ids anteriores, más 166874 y 144410 (casos de la Tabla 7)
  val idiomas: List[String] = List("en", "en", "de", "en", "en", "en", "en", "en", "en", "en", "en", "en", "ab", "")
  val catalogoIdiomas: List[String] = List("en", "de", "hi")

  // ids 100 (vacía), 100042, 100183
  val colecciones: List[String] = List(
    "",
    "{'id': 96665, 'name': 'Dumb and Dumber Collection', 'poster_path': '/fdB86tl7SKIBWZzm0CbrYjOdE1K.jpg', 'backdrop_path': '/saUnj5K6buVafDfLfTozDH2eqdC.jpg'}",
    "{'id': 108804, 'name': 'Outpost Collection', 'poster_path': '/xiAWTgzyb1TxW8kN05qiVKNJFxb.jpg', 'backdrop_path': '/7glOZjnZWYYcr67pvz3mSIYIBOC.jpg'}"
  )

  // Mismo orden que los ids
  val generos: List[String] = List(
    "[{'id': 35, 'name': 'Comedy'}, {'id': 80, 'name': 'Crime'}]",
    "[{'id': 18, 'name': 'Drama'}, {'id': 10752, 'name': 'War'}]",
    "[{'id': 18, 'name': 'Drama'}]",
    "[{'id': 18, 'name': 'Drama'}, {'id': 28, 'name': 'Action'}]",
    "[{'id': 35, 'name': 'Comedy'}]",
    "[{'id': 35, 'name': 'Comedy'}, {'id': 18, 'name': 'Drama'}, {'id': 10749, 'name': 'Romance'}]",
    "[]",
    "[{'id': 12, 'name': 'Adventure'}, {'id': 27, 'name': 'Horror'}, {'id': 28, 'name': 'Action'}, {'id': 53, 'name': 'Thriller'}, {'id': 878, 'name': 'Science Fiction'}", // 100089, llega cortado
    "[{'id': 18, 'name': 'Drama'}]",
    "[{'id': 28, 'name': 'Action'}, {'id': 27, 'name': 'Horror'}]",
    "[]",
    "[{'id': 35, 'name': 'Comedy'}, {'id': 18, 'name': 'Drama'}, {'id': 10749, 'name': 'Romance'}]"
  )

  // ids 100167 (arreglo) y 100183 (objeto suelto)
  val ratings: List[String] = List(
    """[{"userId":154703,"rating":4.0,"timestamp":1372654468},{"userId":224358,"rating":2.0,"timestamp":1381708191},{"userId":251197,"rating":3.5,"timestamp":1359398972}]""",
    """{"userId":47253,"rating":3.0,"timestamp":1377982568}"""
  )

  // SIMULADAS: faltan las líneas originales del CSV (filas 301 y 302)
  val columnasEsperadas: Int = 28
  private val filaCompleta: String = List.fill(columnasEsperadas)("x").mkString(";")
  val lineas: List[String] = List(filaCompleta, filaCompleta, "100;Toys in the Attic", "")
}
