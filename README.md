# FIB_IA

Local-search optimization project for the Artificial Intelligence (IA) course at FIB (UPC): assigning distributed file-system user requests across replicated file servers to minimize peak transmission time and balance server load, built on the bundled AIMA Java search framework and `DistribFileSystem.jar`.

## Project Structure

- `src/representacion/` — Problem formulation and experiments:
  - `ServerData.java` / `ServerData2.java` — State representation, initial assignment strategies (`1` fixed first replica, `2` round-robin, other randomized), and move/swap operators with incremental transmission-time tracking.
  - `ServerHeuristicFunction.java` — Objective functions (`1`: makespan / maximum server transmission time; `2`: makespan plus L1 deviation from average server load).
  - `ServerGoalTest.java` — Local-search goal test.
  - `ServerSuccessorFunction.java` & `ServerSuccessorFunctionR.java` — Deterministic (Hill Climbing) and randomized (Simulated Annealing) neighborhood generators.
  - `ServerDemo.java` & `ExperimentSA.java` — CLI drivers for Hill Climbing and Simulated Annealing runs.
- `src/aima/` — Bundled AIMA Java search library.
- `src/libs/DistribFileSystem.jar` — Course distributed file-system generator (`IA.DistFS.Servers`, `IA.DistFS.Requests`).
- `tests/representacion/ServerSearchTest.java` — Automated unit and integration tests for state invariants, operators, heuristics, goal test, Hill Climbing, and Simulated Annealing.

## Build & Test

Requires JDK 21 (or compatible JDK):

```bash
make build
make test
```

Run the Hill Climbing demo after building:

```bash
java -cp build/classes:src/libs/DistribFileSystem.jar representacion.ServerDemo
```

Clean build outputs:

```bash
make clean
```

## License

Licensed under the Apache License, Version 2.0 (`Apache-2.0`). See [LICENSE](LICENSE) for the full license text.
