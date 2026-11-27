package com.cube.nanotimer.vo;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * One step of a smart cube solve's method breakdown, split into the thinking before its moves
 * (recognition) and the turning itself (execution). A step built in parts carries them as sub-steps,
 * in the order they were completed. The datamodel counterpart of the smart cube analyzer's step time,
 * decoupled from it so it can be persisted and read back without the smartcube module.
 */
public class SolveStep implements Serializable {

  private final int stepIndex;
  private final String name; // step code (ex: "cross", "pair"), localized when displayed
  private final long recognitionMs;
  private final long executionMs;
  private final boolean complete;
  private final List<SolveStep> subSteps;
  // What became of each piece the name is made of. Read from the solve rather than stored with
  // it, so a solve that cannot be read back simply has none.
  private final List<PieceMark> pieceMarks;
  // And the cycle the cube wanted of it, where what it shot went wrong. Read, never stored.
  private final String wantedName;
  private final long finalAufMs;
  // On a derived unfinished tail, the code of the step the solve stopped in. Read, never stored.
  private final String stoppedIn;

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps) {
    this(stepIndex, name, recognitionMs, executionMs, subSteps, true);
  }

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps, boolean complete) {
    this(stepIndex, name, recognitionMs, executionMs, subSteps, complete,
        Collections.<PieceMark>emptyList());
  }

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps, boolean complete, List<PieceMark> pieceMarks) {
    this(stepIndex, name, recognitionMs, executionMs, subSteps, complete, pieceMarks, null);
  }

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps, boolean complete, List<PieceMark> pieceMarks, String wantedName) {
    this(stepIndex, name, recognitionMs, executionMs, subSteps, complete, pieceMarks, wantedName,
        0);
  }

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps, boolean complete, List<PieceMark> pieceMarks, String wantedName,
      long finalAufMs) {
    this(stepIndex, name, recognitionMs, executionMs, subSteps, complete, pieceMarks, wantedName,
        finalAufMs, null);
  }

  public SolveStep(int stepIndex, String name, long recognitionMs, long executionMs,
      List<SolveStep> subSteps, boolean complete, List<PieceMark> pieceMarks, String wantedName,
      long finalAufMs, String stoppedIn) {
    this.stoppedIn = stoppedIn;
    this.finalAufMs = finalAufMs;
    this.stepIndex = stepIndex;
    this.name = name;
    this.recognitionMs = recognitionMs;
    this.executionMs = executionMs;
    this.complete = complete;
    this.subSteps = Collections.unmodifiableList(subSteps);
    this.pieceMarks = Collections.unmodifiableList(pieceMarks);
    this.wantedName = wantedName;
  }

  public int getStepIndex() {
    return stepIndex;
  }

  public String getName() {
    return name;
  }

  public long getRecognitionMs() {
    return recognitionMs;
  }

  public long getExecutionMs() {
    return executionMs;
  }

  public long getTotalMs() {
    return recognitionMs + executionMs;
  }

  /**
   * The part of the execution after the algorithm's last turn, the final AUF and the pause before
   * it: kept in the step, left out of its case's times. 0 for a step with none.
   */
  public long getFinalAufMs() {
    return finalAufMs;
  }

  /** The step's time as its case is timed: without the final AUF. */
  public long getCaseMs() {
    return getTotalMs() - finalAufMs;
  }

  /** False when the solve stopped inside this step: only its finished parts are here, and it ends
   * at the last of them rather than at the step's own milestone. */
  public boolean isComplete() {
    return complete;
  }

  /** The parts this step was built in, oldest first. Empty when it has none. */
  public List<SolveStep> getSubSteps() {
    return subSteps;
  }

  /**
   * Of the pieces this step's name is made of, which of them it put home — right slot and right way
   * round — in the order they are said. A blind algorithm's, and empty for every other name.
   */
  public List<PieceMark> getPieceMarks() {
    return pieceMarks;
  }

  /**
   * The cycle the cube was standing in when this step was made, said as its name is: what a blind
   * algorithm carrying a wrong piece should have shot at. Null on every other step.
   */
  public String getWantedName() {
    return wantedName;
  }

  /**
   * On the unfinished tail of a stopped solve, the code of the step it stopped in ("pll_ub" once the
   * case it was handed is known), so the tail can say which case it was spent on. Null otherwise.
   */
  public String getStoppedIn() {
    return stoppedIn;
  }
}
