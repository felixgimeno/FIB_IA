package representacion;

import IA.DistFS.Requests;
import IA.DistFS.Servers;
import aima.search.framework.Problem;
import aima.search.framework.Search;
import aima.search.framework.SearchAgent;
import aima.search.framework.Successor;
import aima.search.informed.HillClimbingSearch;
import aima.search.informed.SimulatedAnnealingSearch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Automated unit and integration tests for the FIB_IA distributed file system local-search problem.
 */
public final class ServerSearchTest {

    private static int passed = 0;

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion failed: " + message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertClose(double expected, double actual, double eps, String message) {
        if (Math.abs(expected - actual) > eps) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void runTest(String name, Runnable body) {
        body.run();
        passed++;
        System.out.println("PASS: " + name);
    }

    private static void assertValidState(ServerData state) {
        Servers servers = state.getSdata();
        Requests requests = state.getRdata();
        int totalRequests = requests.size();
        Set<Integer> seenRequests = new HashSet<>();

        assertEquals(state.getNservers(), state.getQuality().size(), "quality length matches server count");

        for (int s = 0; s < state.getNservers(); s++) {
            int expectedTime = 0;
            for (int req : state.getRequests(s)) {
                assertTrue(req >= 0 && req < totalRequests, "request id in range");
                assertTrue(seenRequests.add(req), "request assigned at most once: " + req);
                int userId = requests.getRequest(req)[0];
                int fileId = requests.getRequest(req)[1];
                assertTrue(
                        servers.fileLocations(fileId).contains(s),
                        "server " + s + " must host file " + fileId
                );
                expectedTime += servers.tranmissionTime(s, userId);
            }
            assertEquals(expectedTime, state.getQuality().get(s), "quality sum matches server " + s);
        }
        assertEquals(totalRequests, seenRequests.size(), "all requests must be assigned");
    }

    public static void main(String[] args) {
        runTest("initial state generation strategies produce valid assignments and quality sums", () -> {
            for (int strategy : new int[]{1, 2, 0}) {
                ServerData state = new ServerData(10, 3, 1234, 20, 3, 1234, 22, strategy);
                assertEquals(10, state.getNservers(), "nservers");
                assertEquals(3, state.getNrep(), "nrep");
                assertEquals(20, state.getNusers(), "nusers");
                assertEquals(3, state.getNreq(), "nreq");
                assertTrue(state.getRdata().size() > 0, "requests generated");
                assertValidState(state);
            }
        });

        runTest("copy constructor isolates state and quality mutations", () -> {
            ServerData orig = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 1);
            ArrayList<Integer> origQuality = new ArrayList<>(orig.getQuality());
            String origRepr = orig.toString();

            ServerData copy = new ServerData(orig);
            assertEquals(origQuality, copy.getQuality(), "copy has identical initial quality");

            boolean moved = false;
            outer:
            for (int s1 = 0; s1 < copy.getNservers(); s1++) {
                for (int req : new ArrayList<>(copy.getRequests(s1))) {
                    for (int s2 = 0; s2 < copy.getNservers(); s2++) {
                        if (copy.isPossibleMove(s1, s2, req)) {
                            copy.moveRequest(s1, s2, req);
                            moved = true;
                            break outer;
                        }
                    }
                }
            }
            assertTrue(moved, "should find at least one valid move");
            assertValidState(copy);
            assertEquals(origQuality, orig.getQuality(), "original quality unchanged after mutating copy");
            assertEquals(origRepr, orig.toString(), "original state unchanged after mutating copy");
        });

        runTest("moveRequest and swapRequest enforce validity and maintain exact quality", () -> {
            ServerData state = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 2);
            ArrayList<Integer> baselineQuality = new ArrayList<>(state.getQuality());

            // Reject self-move and nonexistent server move
            boolean checkedInvalidMove = false;
            int moveS1 = -1, moveS2 = -1, moveReq = -1;
            for (int s1 = 0; s1 < state.getNservers(); s1++) {
                for (int req : state.getRequests(s1)) {
                    assertTrue(!state.isPossibleMove(s1, s1, req), "cannot move request to same server");
                    for (int s2 = 0; s2 < state.getNservers(); s2++) {
                        if (s2 != s1 && !state.getSdata().fileLocations(state.getRdata().getRequest(req)[1]).contains(s2)) {
                            assertTrue(!state.isPossibleMove(s1, s2, req), "cannot move to server without replica");
                            checkedInvalidMove = true;
                        } else if (moveReq == -1 && state.isPossibleMove(s1, s2, req)) {
                            moveS1 = s1;
                            moveS2 = s2;
                            moveReq = req;
                        }
                    }
                }
            }
            assertTrue(checkedInvalidMove, "verified invalid move rejection");
            assertTrue(moveReq != -1, "found valid move");

            state.moveRequest(moveS1, moveS2, moveReq);
            assertValidState(state);
            state.moveRequest(moveS2, moveS1, moveReq);
            assertValidState(state);
            assertEquals(baselineQuality, state.getQuality(), "round-trip move restores exact quality");

            // Find and test a valid swap round-trip
            int swapS1 = -1, swapS2 = -1, swapR1 = -1, swapR2 = -1;
            swapSearch:
            for (int s1 = 0; s1 < state.getNservers(); s1++) {
                for (int r1 : state.getRequests(s1)) {
                    assertTrue(!state.isPossibleSwap(s1, r1, s1, r1), "cannot swap on same server");
                    for (int s2 = s1 + 1; s2 < state.getNservers(); s2++) {
                        for (int r2 : state.getRequests(s2)) {
                            if (state.isPossibleSwap(s1, r1, s2, r2)) {
                                swapS1 = s1;
                                swapS2 = s2;
                                swapR1 = r1;
                                swapR2 = r2;
                                break swapSearch;
                            }
                        }
                    }
                }
            }
            assertTrue(swapR1 != -1, "found valid swap");
            state.swapRequest(swapS1, swapR1, swapS2, swapR2);
            assertValidState(state);
            state.swapRequest(swapS1, swapR2, swapS2, swapR1);
            assertValidState(state);
            assertEquals(baselineQuality, state.getQuality(), "round-trip swap restores exact quality");
        });

        runTest("ServerHeuristicFunction computes makespan (h1) and makespan + L1 balance (h2)", () -> {
            ServerData state = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 1);
            ArrayList<Integer> q = state.getQuality();
            double expectedMax = q.stream().mapToInt(Integer::intValue).max().orElse(0);
            double avg = q.stream().mapToInt(Integer::intValue).average().orElse(0.0);
            double expectedDev = 0.0;
            for (int v : q) {
                expectedDev += Math.abs(v - avg);
            }

            double h1 = new ServerHeuristicFunction(1).getHeuristicValue(state);
            double h2 = new ServerHeuristicFunction(2).getHeuristicValue(state);
            double hOther = new ServerHeuristicFunction(99).getHeuristicValue(state);

            assertClose(expectedMax, h1, 1e-9, "heuristic 1 equals max transmission time");
            assertClose(expectedMax + expectedDev, h2, 1e-9, "heuristic 2 equals max + L1 deviation");
            assertTrue(h2 >= h1, "heuristic 2 >= heuristic 1");
            assertClose(0.0, hOther, 1e-9, "unsupported heuristic id returns 0.0");
        });

        runTest("ServerGoalTest returns false for local-search optimization", () -> {
            ServerData state = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 1);
            ServerGoalTest goalTest = new ServerGoalTest();
            assertTrue(!goalTest.isGoalState(state), "local search goal test always returns false");
        });

        runTest("HillClimbingSearch improves or preserves heuristic for both h1 and h2", () -> {
            for (int heuristicId : new int[]{1, 2}) {
                ServerData initial = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 1);
                ServerHeuristicFunction hf = new ServerHeuristicFunction(heuristicId);
                double initialH = hf.getHeuristicValue(initial);

                List<?> successors = new ServerSuccessorFunction(heuristicId).getSuccessors(initial);
                assertTrue(successors != null && !successors.isEmpty(), "successor list non-empty for h" + heuristicId);
                for (Object obj : successors) {
                    Successor succ = (Successor) obj;
                    assertValidState((ServerData) succ.getState());
                }

                Problem problem = new Problem(
                        initial,
                        new ServerSuccessorFunction(heuristicId),
                        new ServerGoalTest(),
                        hf
                );
                HillClimbingSearch search = new HillClimbingSearch();
                try {
                    new SearchAgent(problem, search);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                ServerData goal = (ServerData) search.getGoalState();
                assertTrue(goal != null, "hill climbing returns non-null final state");
                assertValidState(goal);
                double finalH = hf.getHeuristicValue(goal);
                assertTrue(
                        finalH <= initialH,
                        "hill climbing h" + heuristicId + " should not worsen (" + finalH + " <= " + initialH + ")"
                );
            }
        });

        runTest("SimulatedAnnealingSearch with ServerSuccessorFunctionR produces a valid state", () -> {
            ServerData initial = new ServerData(10, 3, 1234, 20, 3, 1234, 22, 2);
            List<?> randomSucc = new ServerSuccessorFunctionR().getSuccessors(initial);
            assertTrue(randomSucc != null && !randomSucc.isEmpty(), "random successor generated");
            assertValidState((ServerData) ((Successor) randomSucc.get(0)).getState());

            Problem problem = new Problem(
                    initial,
                    new ServerSuccessorFunctionR(),
                    new ServerGoalTest(),
                    new ServerHeuristicFunction(2)
            );
            Search search = new SimulatedAnnealingSearch(400, 20, 5, 0.001);
            try {
                new SearchAgent(problem, search);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            ServerData goal = (ServerData) search.getGoalState();
            assertTrue(goal != null, "simulated annealing returns non-null final state");
            assertValidState(goal);
        });

        System.out.println("All " + passed + " FIB_IA tests passed.");
    }
}
