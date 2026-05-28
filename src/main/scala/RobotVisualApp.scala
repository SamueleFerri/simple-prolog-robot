import javax.swing.*
import java.awt.*
import alice.tuprolog.*
import scala.util.Random

import Scala2P.{*, given}

@main def runVisualRobot(): Unit = {
  // JFrame configuration
  val frame = new JFrame("Robot Visual Planner")
  frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE)
  frame.setSize(600, 650)
  frame.setLayout(new BorderLayout())

  val gridSize = 5
  val max = gridSize - 1
  val maxSteps = 12

  // Generate random coordinates for the key
  val rand = new Random()
  var keyR = 0
  var keyC = 0
  var validPosition = false

  // Ensure the key doesn't spawn on the robot (0,0), wall (1,1), goal (max,max) or teleports (0,3) & (3,0)
  while (!validPosition) {
    keyR = rand.nextInt(gridSize)
    keyC = rand.nextInt(gridSize)
    if (!(keyR == 0 && keyC == 0) && !(keyR == 1 && keyC == 1) &&
      !(keyR == max && keyC == max) && !(keyR == 0 && keyC == 3) && !(keyR == 3 && keyC == 0)) {
      validPosition = true
    }
  }

  // Grid creation
  val gridPanel = new JPanel(new GridLayout(gridSize, gridSize, 2, 2))
  val cells = Array.ofDim[JLabel](gridSize, gridSize)

  for (r <- 0 until gridSize; c <- 0 until gridSize) {
    val label = new JLabel("", SwingConstants.CENTER)
    label.setOpaque(true)
    label.setBorder(BorderFactory.createLineBorder(Color.BLACK))
    label.setBackground(Color.WHITE)
    label.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 40)) // Bigger font for emoji

    // Static visualization
    if (r == 1 && c == 1) label.setBackground(Color.GRAY) // Wall
    if (r == keyR && c == keyC) label.setText("🔑")     // Key uses dynamic coordinates
    if (r == max && c == max) label.setBackground(Color.GREEN) // Goal

    cells(r)(c) = label
    gridPanel.add(label)
  }

  // Initial state
  var robotR = 0
  var robotC = 0
  var hasKey = false
  cells(robotR)(robotC).setText("🤖")

  // init engine
  // Update pickup_key rule to use dynamic coordinates
  val engine = mkPrologEngine(s"""
    init(s(0,0,no)). goal(s($max,$max,yes)). wall(s(1,1,_)).
    move(up,s(X,Y,K),s(X2,Y,K)):- X>0, X2 is X-1.
    move(down,s(X,Y,K),s(X2,Y,K)):- X<$max, X2 is X+1.
    move(left,s(X,Y,K),s(X,Y2,K)):- Y>0, Y2 is Y-1.
    move(right,s(X,Y,K),s(X,Y2,K)):- Y<$max, Y2 is Y+1.
    move(teleport,s(0,3,K),s(3,0,K)).
    move(pickup_key,s($keyR,$keyC,no),s($keyR,$keyC,yes)).
    plan(N,T):- init(S), find_plan(S,N,T).
    find_plan(S,N,[]):- N>=0, goal(S).
    find_plan(S,N,[C|T]):- N>0, M is N-1, move(C,S,NS), \\+ wall(NS), find_plan(NS,M,T).
  """)
  
  val query: Term = s"plan($maxSteps, Trace)"
  val solutions = engine(query)

  // Iterator for multiple solutions and counter
  val solutionIterator = solutions.iterator
  var solutionCount = 1

  frame.add(gridPanel, BorderLayout.CENTER)
  val btn = new JButton("Execute Plan 1")
  frame.add(btn, BorderLayout.SOUTH)

  // click logic animation
  btn.addActionListener(e => {
    // Check if there are still solutions available
    if (solutionIterator.hasNext) {
      btn.setEnabled(false)

      // Reset the graphical state if clicked again
      cells(robotR)(robotC).setText(if (robotR == keyR && robotC == keyC && !hasKey) "🔑" else "") // Use dynamic coordinates
      robotR = 0
      robotC = 0
      hasKey = false
      cells(keyR)(keyC).setText("🔑") // Reset key at dynamic coordinates
      cells(robotR)(robotC).setText("🤖")

      // Fetch the next solution from the iterator
      val currentSolution = solutionIterator.next().asInstanceOf[Struct]
      // command list
      val trace = currentSolution.getArg(1).getTerm.asInstanceOf[Struct]

      // Update button text to show execution in progress
      btn.setText(s"Executing Plan $solutionCount...")

      // Separate Thread for the animations (to not block the GUI)
      new Thread(() => {
        val it = trace.listIterator()
        while (it.hasNext) {
          val move = it.next().toString
          Thread.sleep(600)

          // Updating the GUI thread-safe
          SwingUtilities.invokeLater(() => {
            // Remove the robot from the current cell
            if (robotR == keyR && robotC == keyC && !hasKey) { // Use dynamic coordinates
              cells(robotR)(robotC).setText("🔑") // Leave the key if it hasn't been picked up
            } else {
              cells(robotR)(robotC).setText("")
            }

            // Update coordinates and inventory
            move match {
              case "up" => robotR -= 1
              case "down" => robotR += 1
              case "left" => robotC -= 1
              case "right" => robotC += 1
              case "teleport" => robotR = 3; robotC = 0
              case "pickup_key" => hasKey = true
              case _ =>
            }

            // Draw the robot in the new cell (with or without the key)
            if (hasKey) cells(robotR)(robotC).setText("🤖🔑")
            else cells(robotR)(robotC).setText("🤖")
          })
        }

        // Increment the solution counter
        solutionCount += 1

        // Re-enable the button at the end of the run
        SwingUtilities.invokeLater(() => {
          if (solutionIterator.hasNext) {
            btn.setText(s"Execute Plan $solutionCount")
            btn.setEnabled(true)
          } else {
            btn.setText("No more solutions!")
            btn.setEnabled(false)
          }
        })
      }).start()
    }
  })

  // Initial UI check if no solutions exist at all
  if (!solutionIterator.hasNext) {
    btn.setText("No solution found!")
    btn.setEnabled(false)
  }

  frame.setVisible(true)
}