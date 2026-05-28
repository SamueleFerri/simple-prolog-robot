import alice.tuprolog.*

object Scala2P:
  given Conversion[String, Term] = Term.createTerm(_)

  def mkPrologEngine(clauses: String*): Term => LazyList[Term] =
    val engine = Prolog()
    engine.setTheory(Theory(clauses.mkString("")))

    goal => new Iterable[Term] {
      override def iterator: Iterator[Term] = new Iterator[Term] {
        var solution: SolveInfo = engine.solve(goal)
        override def hasNext: Boolean =
          solution.isSuccess || solution.hasOpenAlternatives
        override def next(): Term =
          try { solution.getSolution } finally { solution = engine.solveNext() }
      }
    }.to(LazyList)