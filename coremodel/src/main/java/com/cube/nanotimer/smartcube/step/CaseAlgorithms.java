package com.cube.nanotimer.smartcube.step;

import com.cube.nanotimer.step.F2lPairCases;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The algorithms of a case, asked of whichever table holds them: {@link LastLayerCaseAlgorithms} for
 * a last layer case ({@code oll_21}, {@code pll_jb}), {@link F2LCaseAlgorithms} for an F2L pair's
 * ({@code pair_27}). One set of rules for both, so a screen showing either never has to know which.
 *
 * <p>An execution that is none of the listed algorithms keeps the faces the solver turned either
 * way. A pair's may need one rotation in front of it, since a pair turned into another slot only
 * solves the case as drawn, into front right, once the cube is stood that way.
 *
 * <p>A pair dealt into a named slot to be put in with no rotation ({@code pair_27_fl}) is a case of
 * its own here, with {@link F2LSlotAlgorithms} for its table: its algorithms are not the front
 * one's turned, and the front one turned is exactly what it is there to replace.
 */
public final class CaseAlgorithms {

  private static final String PAIR_PREFIX = "pair_";

  /** Pictures are worked out from an algorithm, so a grid or table redrawn reuses them. */
  private static final Map<String, String> PAIR_PICTURES = new ConcurrentHashMap<String, String>();

  private CaseAlgorithms() {
  }

  /** How many F2L cases the basic set holds, the ones with neither piece in another slot. */
  public static final int BASIC_PAIR_CASES = F2LCases.BASIC;

  /** Whether the code names an F2L pair's case rather than a last layer one. */
  public static boolean isPair(String caseCode) {
    return caseCode != null && caseCode.startsWith(PAIR_PREFIX);
  }

  /** Whether the code names one of the {@link #BASIC_PAIR_CASES} F2L cases ({@code pair_27}). */
  public static boolean isBasicPair(String caseCode) {
    return isPair(caseCode) && F2LCases.isBasic(pairCase(caseCode));
  }

  /**
   * Every named F2L case as a case code ({@code pair_27}, {@code pair_a1a}): the basic ones by
   * number, then the advanced ones, each beside its "a" twin.
   */
  public static List<String> pairCases() {
    List<String> codes = new ArrayList<String>();
    for (String name : F2LCases.named()) {
      codes.add(PAIR_PREFIX + name);
    }
    return Collections.unmodifiableList(codes);
  }

  /** The pair's case as {@link F2LCaseAlgorithms#picture} draws it, or null for none. */
  public static String pairPicture(String caseCode) {
    if (!isPair(caseCode) || slotOf(caseCode) != null) {
      return null;
    }
    String picture = PAIR_PICTURES.get(caseCode);
    if (picture == null) {
      picture = F2LCaseAlgorithms.picture(pairCase(caseCode));
      if (picture != null) {
        PAIR_PICTURES.put(caseCode, picture);
      }
    }
    return picture;
  }

  /**
   * An algorithm written as it reads from the case's picture. A stuck-piece pair is pictured with
   * the stuck piece in front right, so its algorithms lose or gain the turn to the table's grip.
   */
  public static String asPictured(String caseCode, String moves) {
    return isPair(caseCode) && slotOf(caseCode) == null
        ? F2LCaseAlgorithms.asPictured(pairCase(caseCode), moves) : moves;
  }

  /** The reverse of {@link #asPictured}: moves read off the picture, in the table's grip. */
  public static String fromPictured(String caseCode, String moves) {
    return isPair(caseCode) && slotOf(caseCode) == null
        ? F2LCaseAlgorithms.fromPictured(pairCase(caseCode), moves) : moves;
  }

  /** The slot ("fr", "br") a pair's picture puts it into, or null for a case that is no pair. */
  public static String pictureSlot(String caseCode) {
    return isPair(caseCode) && slotOf(caseCode) == null
        ? F2LCaseAlgorithms.pictureSlot(pairCase(caseCode)) : null;
  }

  /** The slot a drill deals the pair into, put in without a rotation, or null for none. */
  public static String slotOf(String caseCode) {
    return F2lPairCases.slotOf(caseCode);
  }

  /** The pair's case dealt into a slot, {@code pair_27_fl} for {@code pair_27}. */
  public static String inSlot(String pairCode, String slot) {
    return F2lPairCases.inSlot(pairCode, slot);
  }

  /** The case a slot code deals, {@code pair_27} for {@code pair_27_fl}; others unchanged. */
  public static String frontCode(String caseCode) {
    String slot = slotOf(caseCode);
    return slot == null ? caseCode
        : caseCode.substring(0, caseCode.length() - slot.length() - 1);
  }

  private static volatile UsageFigures usage = UsageFigures.NONE;

  /** The usage figures cases past their floor are ordered by: see {@link UsageFigures}. */
  public static void setUsage(UsageFigures figures) {
    usage = figures == null ? UsageFigures.NONE : figures;
  }

  /** Whether the case is ordered by usage figures, its rows carrying a share. */
  public static boolean hasUsage(String caseCode) {
    return slotOf(caseCode) == null && usage.shown(caseCode, byVotes(caseCode)) != null;
  }

  /**
   * The algorithms the case is listed with, most used first: by our own usage figures once the case
   * has them ({@link UsageFigures}), and otherwise by the vote table ({@link AlgorithmList}).
   */
  public static List<Listed> shown(String caseCode) {
    List<Listed> byVotes = byVotes(caseCode);
    if (slotOf(caseCode) == null) {
      List<Listed> byUse = usage.shown(caseCode, byVotes);
      if (byUse != null) {
        return byUse;
      }
    }
    return byVotes;
  }

  /**
   * The case's other spellings, past the ones {@link #shown} lists, most voted first: the long tail
   * a sheet offers behind "Show more". Ordered by usage figures, a case's sheet can leave out
   * spellings the vote table shows, which come first. Empty for a pair dealt into a slot.
   */
  public static List<Listed> more(String caseCode) {
    List<Listed> more = new ArrayList<Listed>();
    if (caseCode == null || slotOf(caseCode) != null) {
      return more;
    }
    List<String> up = new ArrayList<String>();
    for (Listed one : shown(caseCode)) {
      up.add(one.getMoves());
    }
    // Usage figures can leave the vote table's own listed spellings off the sheet: they come first
    List<Listed> candidates = new ArrayList<Listed>(byVotes(caseCode));
    if (isPair(caseCode)) {
      for (F2LCaseAlgorithms.Algorithm algorithm : F2LCaseAlgorithms.unshown(pairCase(caseCode))) {
        candidates.add(new Listed(algorithm.getMoves(), false, algorithm.getEmptySlot()));
      }
    } else {
      for (LastLayerCaseAlgorithms.Algorithm algorithm
          : LastLayerCaseAlgorithms.unshown(caseCode)) {
        candidates.add(new Listed(algorithm.getMoves(), false, null));
      }
    }
    for (Listed candidate : candidates) {
      if (!up.contains(candidate.getMoves())) {
        more.add(new Listed(candidate.getMoves(), false, candidate.getEmptySlot()));
      }
    }
    return Collections.unmodifiableList(more);
  }

  /** The vote table's order, which a case keeps until it has usage figures. */
  static List<Listed> byVotes(String caseCode) {
    List<Listed> shown = new ArrayList<Listed>();
    String slot = slotOf(caseCode);
    if (slot != null) {
      for (String moves : F2LSlotAlgorithms.forCase(pairCase(caseCode), slot)) {
        shown.add(new Listed(moves, shown.isEmpty(), null));
      }
    } else if (isPair(caseCode)) {
      for (F2LCaseAlgorithms.Algorithm algorithm
          : F2LCaseAlgorithms.listed(pairCase(caseCode))) {
        shown.add(new Listed(algorithm.getMoves(), algorithm.isRecommended(),
            algorithm.getEmptySlot()));
      }
    } else {
      for (LastLayerCaseAlgorithms.Algorithm algorithm
          : LastLayerCaseAlgorithms.listed(caseCode)) {
        shown.add(new Listed(algorithm.getMoves(), algorithm.isRecommended(), null));
      }
    }
    return Collections.unmodifiableList(shown);
  }

  /**
   * A stuck pair's piece taken out with a trigger before the basic case ({@link
   * F2LTakeOutAlgorithms}), the first recommended; empty for any other case.
   */
  public static List<Listed> takeOut(String caseCode) {
    List<Listed> ways = new ArrayList<Listed>();
    if (isPair(caseCode) && slotOf(caseCode) == null) {
      for (String moves : F2LTakeOutAlgorithms.forCase(pairCase(caseCode))) {
        ways.add(new Listed(moves, ways.isEmpty(), null));
      }
    }
    return Collections.unmodifiableList(ways);
  }

  /** Whether the moves are one of the case's {@link #takeOut} ways, from any grip. */
  public static boolean isTakeOut(String caseCode, String moves) {
    return isPair(caseCode) && slotOf(caseCode) == null
        && F2LTakeOutAlgorithms.isListed(pairCase(caseCode), moves);
  }

  /**
   * How an execution is written where it is shown: the table's spelling where it is one of the
   * case's algorithms, and otherwise the execution itself, tidied. A mirror of a listed algorithm is
   * that algorithm when it comes to reading it, but is shown the way it was turned.
   */
  public static String asAlgorithm(String caseCode, String moves) {
    if (moves == null) {
      return null;
    }
    if (slotOf(caseCode) != null) {
      for (Listed listed : shown(caseCode)) {
        if (sameTurning(caseCode, listed.getMoves(), moves)) {
          return listed.getMoves();
        }
      }
      return moves;
    }
    String matched = matchingMoves(caseCode, moves);
    if (matched != null) {
      if (sameTurning(caseCode, matched, moves)) {
        return matched;
      }
      String mirror = mirrorShown(caseCode, matched, moves);
      if (mirror != null) {
        return mirror;
      }
    }
    if (isPair(caseCode)) {
      String turned = F2LCaseAlgorithms.asTurned(pairCase(caseCode), moves);
      return turned == null ? moves : turned;
    }
    return LastLayerCaseAlgorithms.tidied(caseCode, moves);
  }

  /**
   * The listed algorithm's mirror, where that is what the moves turned: with a turn of the cube in
   * front where the mirror only solves the case stood another way, as an F2L pair's does.
   */
  private static String mirrorShown(String caseCode, String matched, String moves) {
    String mirror = AlgorithmForm.mirroredNotation(matched);
    for (String spin : new String[] {"", "y ", "y' ", "y2 "}) {
      String held = spin + mirror;
      if (solves(caseCode, held) && sameTurning(caseCode, held, moves)) {
        return held;
      }
    }
    return null;
  }

  private static String matchingMoves(String caseCode, String moves) {
    if (isPair(caseCode)) {
      F2LCaseAlgorithms.Algorithm matched = F2LCaseAlgorithms.matching(pairCase(caseCode), moves);
      return matched == null ? null : matched.getMoves();
    }
    LastLayerCaseAlgorithms.Algorithm matched = LastLayerCaseAlgorithms.matching(caseCode, moves);
    return matched == null ? null : matched.getMoves();
  }

  /** The slot ("fl", "br") that must be empty for the algorithm the moves are, or null for none. */
  public static String emptySlotOf(String caseCode, String moves) {
    if (!isPair(caseCode) || slotOf(caseCode) != null) {
      return null;
    }
    F2LCaseAlgorithms.Algorithm matched = F2LCaseAlgorithms.matching(pairCase(caseCode), moves);
    // A mirror empties the slot across from the one its algorithm names.
    return matched == null || !sameTurning(caseCode, matched.getMoves(), moves) ? null
        : matched.getEmptySlot();
  }

  /**
   * The algorithm the case is listed with first, most voted or most used: what every screen starts
   * on, suggests or names the case by. Null where it is listed with none.
   */
  public static String firstListed(String caseCode) {
    List<Listed> listed = shown(caseCode);
    return listed.isEmpty() ? null : listed.get(0).getMoves();
  }

  /** @see AlgorithmList#read */
  public static AlgorithmExecution read(String caseCode, String moves) {
    if (slotOf(caseCode) != null) {
      return new AlgorithmExecution(false, 0, 0); // a rotation is what this drill reads, not length
    }
    return isPair(caseCode) ? F2LCaseAlgorithms.read(pairCase(caseCode), moves)
        : LastLayerCaseAlgorithms.read(caseCode, moves);
  }

  /** Whether an execution is none of its case's standard algorithms: see {@link #read}. */
  public static boolean isWorthPointingOut(String caseCode, String moves) {
    return caseCode != null && moves != null && !moves.trim().isEmpty()
        && read(caseCode, moves).isUnusual();
  }

  /** @see LastLayerCaseAlgorithms#sameTurning */
  public static boolean sameTurning(String caseCode, String moves, String other) {
    if (slotOf(caseCode) != null) {
      return F2LSlotAlgorithms.sameTurning(moves, other);
    }
    return isPair(caseCode) ? F2LCaseAlgorithms.sameTurning(pairCase(caseCode), moves, other)
        : LastLayerCaseAlgorithms.sameTurning(caseCode, moves, other);
  }

  /**
   * Whether two spellings write the same moves in the grip held, rotations and regrips aside: a
   * stricter fold than {@link #sameTurning}, which also matches a grip the solver never holds.
   */
  public static boolean sameForm(String moves, String other) {
    if (moves == null || other == null) {
      return false;
    }
    List<String> form = AlgorithmForm.comparable(moves);
    return !form.isEmpty() && form.equals(AlgorithmForm.comparable(other));
  }

  /** Whether a gyro cube's reading kept a wide or slice that says which spelling was turned. */
  public static boolean keptWide(String caseCode, String moves) {
    if (caseCode == null || moves == null || slotOf(caseCode) != null) {
      return false;
    }
    return isPair(caseCode) ? F2LCaseAlgorithms.listOf(pairCase(caseCode)).keptWide(moves)
        : LastLayerCaseAlgorithms.keptWide(caseCode, moves);
  }

  /** @see LastLayerCaseAlgorithms#keyAsDrawn */
  public static String keyAsDrawn(String caseCode, String moves) {
    if (slotOf(caseCode) != null) {
      List<String> turned = AlgorithmForm.comparable(moves);
      return turned.isEmpty() ? null : AlgorithmForm.written(turned);
    }
    return isPair(caseCode) ? F2LCaseAlgorithms.keyAsDrawn(pairCase(caseCode), moves)
        : LastLayerCaseAlgorithms.keyAsDrawn(caseCode, moves);
  }

  /**
   * Whether an execution was recorded in one grip: no rotation anywhere but an opening grip and
   * closing rotations, and no wide at all, the first turn included. Its shown spelling is then the
   * solver's own letters; otherwise the sheet rewrote it, and flicker may have chosen the frame.
   * Wides count against it because off the list nothing tells a real wide from gyro flicker; a
   * listed algorithm is shown in the table's spelling whatever this says.
   */
  public static boolean turnedInOneGrip(String moves) {
    if (moves == null || moves.trim().isEmpty()) {
      return false;
    }
    String turned = AlgorithmForm.withoutOpeningGrip(moves);
    if (turned.isEmpty()) {
      return false;
    }
    String[] tokens = turned.split("\\s+");
    int end = tokens.length;
    while (end > 0 && "xyz".indexOf(tokens[end - 1].charAt(0)) >= 0) {
      end--;
    }
    for (int i = 0; i < end; i++) {
      char letter = tokens[i].charAt(0);
      if ("xyzrludfb".indexOf(letter) >= 0 || tokens[i].indexOf('w') > 0) {
        return false;
      }
    }
    return end > 0;
  }

  /** Whether an algorithm solves the case, as it must before one a user typed in is kept. */
  public static boolean solves(String caseCode, String algorithm) {
    String slot = slotOf(caseCode);
    if (slot != null) {
      return F2LSlotAlgorithms.solves(pairCase(caseCode), slot, algorithm);
    }
    return isPair(caseCode) ? F2LCaseAlgorithms.solves(pairCase(caseCode), algorithm)
        : LastLayerCaseAlgorithms.solves(caseCode, algorithm);
  }

  /** The case as {@link F2LCases} names it, {@code 27} for {@code pair_27} and {@code pair_27_br}. */
  public static String pairCase(String caseCode) {
    return frontCode(caseCode).substring(PAIR_PREFIX.length());
  }

  /** One algorithm as a screen lists it. */
  public static final class Listed {

    private final String moves;
    private final boolean recommended;
    private final String emptySlot;
    private final float share;

    Listed(String moves, boolean recommended, String emptySlot) {
      this(moves, recommended, emptySlot, -1);
    }

    Listed(String moves, boolean recommended, String emptySlot, float share) {
      this.moves = moves;
      this.recommended = recommended;
      this.emptySlot = emptySlot;
      this.share = share;
    }

    /** Whether a usage share comes with it, which only a case past its floor gives. */
    public boolean hasShare() {
      return share >= 0;
    }

    /** The percentage of the case's sharers who turn it, or -1 for none. */
    public float getShare() {
      return share;
    }

    public String getMoves() {
      return moves;
    }

    /** The one to learn first, said only where the vote is not close. */
    public boolean isRecommended() {
      return recommended;
    }

    /** The slot ("fl", "br") that has to be empty for it, or null if none does. */
    public String getEmptySlot() {
      return emptySlot;
    }
  }
}
