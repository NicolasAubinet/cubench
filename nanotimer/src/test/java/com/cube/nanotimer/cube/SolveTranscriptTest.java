package com.cube.nanotimer.cube;

import static org.junit.Assert.assertEquals;

import com.cube.nanotimer.vo.SolveStep;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class SolveTranscriptTest {

  private static SolveStep step(String name, long recognitionMs, long executionMs, SolveStep... parts) {
    return new SolveStep(0, name, recognitionMs, executionMs, Arrays.asList(parts));
  }

  private static List<SolveTranscript.Line> transcript(String moves, List<SolveStep> steps) {
    return SolveTranscript.of(SolveSolution.from(moves, steps), steps,
        Collections.<String, String>emptyMap());
  }

  private static String notations(SolveTranscript.Line line) {
    StringBuilder sb = new StringBuilder();
    for (SolveSolution.Token token : line.getTokens()) {
      sb.append(sb.length() > 0 ? " " : "").append(token.getNotation());
    }
    return sb.toString();
  }

  @Test
  public void aHalfTurnIsDoneWithItsSecondQuarter() {
    List<SolveTranscript.Line> lines =
        transcript("R@100 R@180 U@300", Arrays.asList(step("cross", 0, 1000)));

    SolveTranscript.Line line = lines.get(0);
    assertEquals("R2 U", notations(line));
    assertEquals(180, line.getTokens().get(0).getAtMs());
    assertEquals(0, line.doneAt(179));
    assertEquals(1, line.doneAt(180));
    assertEquals(2, line.doneAt(300));
  }

  @Test
  public void aStepWithPartsHasALinePerPartStartingWithItsWindow() {
    List<SolveStep> steps = Arrays.asList(
        step("cross", 0, 500),
        step("f2l", 0, 0, step("pair_rf", 200, 300), step("pair_lf", 300, 200)));
    List<SolveTranscript.Line> lines =
        transcript("D@100 R@400 U@800 R'@900 F@1400", steps);

    assertEquals(3, lines.size());
    assertEquals("D R", notations(lines.get(0)));
    assertEquals("U R'", notations(lines.get(1)));
    assertEquals("F", notations(lines.get(2)));
    assertEquals(0, lines.get(1).getPartIndex());
    assertEquals(500, lines.get(1).getStartMs());
    assertEquals(1000, lines.get(2).getStartMs());
    // The pause before a pair is spent on that pair's line, its first move waiting.
    assertEquals(1, SolveTranscript.lineAt(lines, 600));
    assertEquals(0, lines.get(1).doneAt(600));
    assertEquals(2, SolveTranscript.lineAt(lines, 1200));
  }

  @Test
  public void aPartThatTurnedNothingHasNoLine() {
    List<SolveStep> steps = Arrays.asList(
        step("f2l", 0, 0, step("pair_rf", 100, 400), step("pair_lf", 300, 0),
            step("pair_rb", 100, 400)));
    List<SolveTranscript.Line> lines = transcript("U@300 F@1200", steps);

    assertEquals(2, lines.size());
    assertEquals(2, lines.get(1).getPartIndex());
  }

  @Test
  public void aJoinedSplitTurnIsDoneWithItsSecondHalf() {
    List<SolveSolution.Token> group = Arrays.asList(new SolveSolution.Token("R", 100),
        new SolveSolution.Token("z", 150), new SolveSolution.Token("D", 200));

    List<SolveSolution.Token> joined = SolveSolution.joinSplitTurns(group);

    assertEquals("R2", joined.get(0).getNotation());
    assertEquals(200, joined.get(0).getAtMs());
  }

  @Test
  public void aRotationIsDoneWithTheTurnBeforeIt() {
    List<SolveTranscript.Line> lines =
        transcript("y@100 R@300 U@500 y@700 F@900", Arrays.asList(step("cross", 0, 1000)));

    SolveTranscript.Line line = lines.get(0);
    assertEquals(5, line.getTokens().size());
    assertEquals(1, line.doneAt(0)); // a leading grip is done before its turn starts
    assertEquals(4, line.doneAt(500)); // the grip after U goes with it, so F is current
    assertEquals(5, line.doneAt(900));
  }
}
