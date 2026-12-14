import data.DatosPrueba._
import services.Limpieza._
import utils.Validaciones2._

// Ejecuta las reglas sobre la colección de prueba y muestra los resultados
@main def aplicarLimpieza: Unit =
  val resultados = aplicarTodas

  println("=== RESULTADOS DE LA VALIDACION POR REGLA ===")
  println(f"${"Regla"}%-38s ${"Validos"}%8s ${"Invalidos"}%10s ${"Total"}%6s")
  resultados.foreach(r => println(f"${r.regla}%-38s ${r.validos}%8d ${r.invalidos}%10d ${r.total}%6d"))

  println("\n=== DETALLE DE ERRORES ===")
  resultados
    .flatMap(r => r.errores.map(e => s"${r.regla} -> $e"))
    .foreach(println)

  val desconocidos = budgets.map(limpiarEnteroOpcional(_, "budget")).count(_ == Right(None))
  println(s"\nPresupuestos desconocidos (0): $desconocidos de ${budgets.size}")

  println("\n=== REGLAS 4, 7 Y 8 COMPUESTAS (genres) ===")
  generos.map(limpiarJson(_, "genres")).foreach(println)
