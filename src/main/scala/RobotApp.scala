import alice.tuprolog.*

import Scala2P.{*, given}

@main def runRobot(): Unit = {
  val engine = mkPrologEngine(
    """
      init(s(0, 0, no)).
      goal(s(3, 3, yes)).
      wall(s(1, 1, _)).

      move(up, s(X, Y, Key), s(X2, Y, Key)) :- X > 0, X2 is X - 1.
      move(down, s(X, Y, Key), s(X2, Y, Key)) :- X < 3, X2 is X + 1.
      move(left, s(X, Y, Key), s(X, Y2, Key)) :- Y > 0, Y2 is Y - 1.
      move(right, s(X, Y, Key), s(X, Y2, Key)) :- Y < 3, Y2 is Y + 1.
      move(teleport, s(0, 3, Key), s(3, 0, Key)).
      move(pickup_key, s(0, 2, no), s(0, 2, yes)).

      plan(MaxN, Trace) :- init(Start), find_plan(Start, MaxN, Trace).
      find_plan(CurrentState, MaxN, []) :- MaxN >= 0, goal(CurrentState).
      find_plan(CurrentState, MaxN, [Command | Trace]) :-
          MaxN > 0,
          Max is MaxN - 1,
          move(Command, CurrentState, NextState),
          \+ wall(NextState),
          find_plan(NextState, Max, Trace).
    """)

  val maxMoves = 10
  println(s"MaxMoves = $maxMoves...\n")

  val query: Term = s"plan($maxMoves, Trace)"

  engine(query)
    .zipWithIndex
    .foreach { (solution, index) =>
      // solution is composed like this: plan(10, [down, right, ...])
      // We take only the command list (second argument, index 1)
      val traceList = solution.asInstanceOf[Struct].getArg(1)
      println(s"Solution ${index + 1}: $traceList")
    }
}