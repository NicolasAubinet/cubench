package com.cube.nanotimer.smartcube.step;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * One case's algorithms the way every table hands them out, an F2L pair's, a last layer case's and
 * a CMLL's alike: one row per spelling, most voted first, and the few at the front the case is
 * listed with.
 *
 * <p><b>One row per spelling.</b> A table writes one algorithm several ways: a wide where another
 * row writes a face, a rotation naming the same faces differently ({@code f R U R' U' f'} is
 * {@code y2 F U R U' R' F'} turned the other way into the hands). They turn the cube alike but are
 * not the same to the hands, so each spelling is ranked, recommended and shown by its own votes.
 *
 * <p><b>Spellings still make one algorithm.</b> Whether an algorithm is standard is decided on the
 * votes of all its spellings together, since a vote split across spellings would otherwise
 * understate it; and an execution, which is face turns and cannot tell spellings apart, is read as
 * the algorithm, then handed back as the spelling it was turned in.
 *
 * <p><b>A mirror is not folded.</b> Turned with the other hand it is another algorithm to a solver,
 * so it keeps its own rows and votes. An execution of a mirror the table has no row for still
 * matches the row it mirrors, which {@link AlgorithmForm#indexOfTurning} sees to.
 *
 * <p><b>Listed means holding most of the votes.</b> Spellings are taken most voted first until they
 * hold {@link #COVERED_VOTES} percent of the case's votes, each of them at least
 * {@link #SHOWN_SHARE}%. A case one spelling holds 85% of lists that one alone, and a case the
 * world is split many ways on lists every way it is split; what is left off never outvotes what is
 * on, and a spelling tied with the last one listed is listed too. A case nobody voted on lists
 * every row, having nothing to rank them by.
 *
 * <p><b>Standard is stricter than listed, and only judges executions.</b> Filling up to 80% pulls
 * in whatever is next, a 9% algorithm behind a 75% one, and an algorithm one solver in ten turns is
 * not standard. Taken most voted first, an algorithm is standard when it is:
 * <ul>
 *   <li>the most voted one;
 *   <li>at least {@link #STANDARD_SHARE}% of the votes;
 *   <li>needed to reach {@link #STANDARD_FILL}% together, while at least a third of the top one's
 *       votes, so a 53% top does not drag in a 7% second to make up the total;
 *   <li>or at least two thirds of the last one the fill took, so algorithms close to it come along
 *       (Z perm 35 32 | 17 16, V perm 29 26 23 22, F2L 15: 22 19 18 16 | 7).
 * </ul>
 * Every threshold is relative to the case itself, so the cut falls where its votes drop, not at a
 * fixed number between two near-equal algorithms. Measuring against the fill's last algorithm, not
 * each one's predecessor, keeps a long gentle tail (7 5 5 4 3...) from sliding in a step at a time.
 * An execution that is not standard is the one worth pointing out.
 *
 * <p><b>Slots.</b> The F2L table also counts each slot's votes apart. The sheet is ranked on front
 * right's, but an algorithm standard in any slot well enough voted to say is standard, so a back
 * slot's usual insertion is not flagged. A table counting one slot only leaves the others at 0.
 *
 * <p><b>An F2L pair's side wides are no evidence.</b> The gyro frame flickers while the cube is
 * tilted, so a pair's plain {@code R} comes out as {@code l}: on the owner's solves every right
 * reading of a pair's spelling came from a {@code d} or a slice, every wrong one from an
 * {@code r}, {@code l}, {@code f} or {@code b}. A pair list reads those as faces and lets a tie go
 * to the most voted spelling rather than the one shaped exactly like the execution.
 *
 * <p><b>It cannot say an execution is bad, and must not be made to.</b> The tables hold the
 * algorithms a case is usually taught with, not every algorithm there is, so an execution off the
 * list is one few people turn, not one nobody should.
 */
final class AlgorithmList {

  /** The share of a case's votes its listed spellings hold between them, in percent. */
  static final int COVERED_VOTES = 80;

  /**
   * The share of a case's votes a spelling needs to be listed, in percent. A full vote list has a
   * long tail of spellings a few people voted for, which would otherwise come onto the case's
   * sheet; they still read as the algorithm they spell.
   */
  static final int SHOWN_SHARE = 5;

  /** The share of a case's votes that makes an algorithm standard on its own, in percent. */
  static final int STANDARD_SHARE = 25;
  /** The share the most voted standard algorithms are taken up to, in percent. */
  static final int STANDARD_FILL = 60;
  /**
   * A slot tally under this many votes is not read for standard: there one voter is a tenth of it.
   * Front right is always read.
   */
  static final int STANDARD_SLOT_VOTES = 15;

  /**
   * How far ahead the most voted spelling has to be before it is called the recommended one: half
   * again the next one's votes. A case the world is split on has no recommendation to make.
   */
  static final float CLEAR_LEAD = 1.5f;

  /** The four slots a table may count votes for: front right, front left, back left, back right. */
  private static final int SLOTS = 4;

  private final List<Row> rows;
  private final int votes;
  private final AlgorithmForm.Drawn drawn;
  private final List<List<String>> forms = new ArrayList<List<String>>();
  private final List<Row> shown;
  /** The forms an execution is not unusual for. */
  private final List<List<String>> standardForms;
  /** Whether r, l, f and b wides read as faces when matching a spelling: a pair list's rule. */
  private final boolean sideWidesAreFaces;

  /**
   * @param tableRows each {moves, front-right votes, the slot it needs empty or "", then optionally
   *     front-left, back-left and back-right votes}, spelled for the cube held the way the case is
   *     drawn
   */
  AlgorithmList(List<String[]> tableRows, AlgorithmForm.Drawn drawn) {
    this(tableRows, drawn, false);
  }

  /** @param sideWidesAreFaces true for an F2L pair's list: see the class comment */
  AlgorithmList(List<String[]> tableRows, AlgorithmForm.Drawn drawn, boolean sideWidesAreFaces) {
    this.drawn = drawn;
    this.sideWidesAreFaces = sideWidesAreFaces;
    List<Row> spelled = new ArrayList<Row>();
    int total = 0;
    for (String[] tableRow : tableRows) {
      Row row = new Row(tableRow[0], tableRow[2].isEmpty() ? null : tableRow[2],
          Integer.parseInt(tableRow[1]));
      for (int slot = 1; slot < SLOTS; slot++) {
        row.slotVotes[slot] = tableRow.length > slot + 2 ? Integer.parseInt(tableRow[slot + 2]) : 0;
      }
      row.slotVotes[0] = row.votes;
      total += row.votes;
      spelled.add(row);
    }
    Collections.sort(spelled, new Comparator<Row>() {
      @Override
      public int compare(Row one, Row other) {
        return other.votes != one.votes ? other.votes - one.votes
            : other.otherVotes() - one.otherVotes(); // stable: ties keep the table's order
      }
    });
    this.rows = Collections.unmodifiableList(spelled);
    this.votes = total;
    for (Row row : spelled) {
      row.share = total == 0 ? 0 : Math.round(row.votes * 100f / total);
      forms.add(AlgorithmForm.comparable(row.moves));
    }
    for (int i = 0; i < spelled.size(); i++) {
      for (int j = 0; j < spelled.size(); j++) {
        if (!forms.get(i).isEmpty() && forms.get(i).equals(forms.get(j))) {
          spelled.get(i).siblings.add(spelled.get(j));
        }
      }
      Row row = spelled.get(i);
      row.algorithmShare = total == 0 ? 0 : Math.round(row.algorithmVotes() * 100f / total);
    }
    List<List<String>> standardFolds = new ArrayList<List<String>>();
    for (int slot = 0; slot < SLOTS; slot++) {
      for (List<String> form : standardFolds(spelled, slot)) {
        addForm(standardFolds, form);
      }
    }
    List<Row> front = new ArrayList<Row>();
    int covered = 0;
    for (Row row : spelled) {
      // On the votes, not the rounded share: 4.7% is under the cut. A tie with the last one comes.
      if (!front.isEmpty() && total > 0) {
        boolean full = covered * 100 >= COVERED_VOTES * total
            && row.votes < front.get(front.size() - 1).votes;
        if (full || row.votes * 100 < SHOWN_SHARE * total) {
          break;
        }
      }
      front.add(row);
      covered += row.votes;
    }
    this.shown = Collections.unmodifiableList(front);
    this.standardForms = Collections.unmodifiableList(standardFolds);
  }

  private static boolean addForm(List<List<String>> forms, List<String> form) {
    if (form.isEmpty() || forms.contains(form)) {
      return false;
    }
    return forms.add(form);
  }

  /**
   * The algorithms standard on one slot's votes, their spellings' votes together: none from a back
   * slot too thinly voted to say.
   */
  private List<List<String>> standardFolds(List<Row> spelled, int slot) {
    final List<List<String>> folds = new ArrayList<List<String>>();
    final List<Integer> held = new ArrayList<Integer>();
    int slotTotal = 0;
    for (int i = 0; i < spelled.size(); i++) {
      int slotVotes = spelled.get(i).slotVotes[slot];
      slotTotal += slotVotes;
      List<String> form = forms.get(i);
      if ((slotVotes == 0 && slot > 0) || form.isEmpty()) {
        continue;
      }
      int at = folds.indexOf(form);
      if (at < 0) {
        folds.add(form);
        held.add(slotVotes);
      } else {
        held.set(at, held.get(at) + slotVotes);
      }
    }
    List<Integer> order = new ArrayList<Integer>();
    for (int i = 0; i < folds.size(); i++) {
      order.add(i);
    }
    Collections.sort(order, new Comparator<Integer>() {
      @Override
      public int compare(Integer one, Integer other) {
        return held.get(other) - held.get(one);
      }
    });
    List<List<String>> standard = new ArrayList<List<String>>();
    if (slot > 0 && slotTotal < STANDARD_SLOT_VOTES) {
      return standard;
    }
    List<Integer> sorted = new ArrayList<Integer>();
    for (int at : order) {
      sorted.add(held.get(at));
    }
    int count = slotTotal == 0 ? order.size() : standardCount(sorted, slotTotal);
    for (int i = 0; i < count; i++) {
      standard.add(folds.get(order.get(i)));
    }
    return standard;
  }

  /** How many of the votes, most first, are standard: see the class comment. */
  static int standardCount(List<Integer> held, int total) {
    int top = held.isEmpty() ? 0 : held.get(0);
    int taken = 0;
    int covered = 0;
    int anchor = top;
    boolean filling = true;
    for (int votes : held) {
      boolean fill = filling && covered * 100 < STANDARD_FILL * total && votes * 3 >= top;
      if (fill) {
        anchor = votes;
      } else {
        filling = false;
      }
      if (taken > 0 && votes * 100 < STANDARD_SHARE * total && !fill && votes * 3 < anchor * 2) {
        break;
      }
      taken++;
      covered += votes;
    }
    return taken;
  }

  /** The case's front-right votes, every spelling's together. */
  int votes() {
    return votes;
  }

  /** Every spelling of the case, most voted first. */
  List<Row> all() {
    return rows;
  }

  /**
   * One row per algorithm, as its most voted spelling, ordered by the votes of all its spellings
   * together: see {@link Row#getAlgorithmShare}.
   */
  List<Row> folded() {
    List<Row> folded = new ArrayList<Row>();
    for (Row row : rows) {
      if (row.siblings.isEmpty() || row.siblings.get(0) == row) {
        folded.add(row);
      }
    }
    Collections.sort(folded, new Comparator<Row>() {
      @Override
      public int compare(Row one, Row other) {
        return other.algorithmVotes() - one.algorithmVotes(); // stable
      }
    });
    return Collections.unmodifiableList(folded);
  }

  /**
   * The algorithms most voted first, all their spellings' votes together, until they hold
   * {@link #COVERED_VOTES}% of the case's votes: the per-algorithm listing, which an algorithm's
   * halves are read against. Every algorithm for a case nobody voted on.
   */
  List<Row> byAlgorithm() {
    List<Row> folded = folded();
    int covered = 0;
    for (int i = 0; i < folded.size(); i++) {
      covered += folded.get(i).algorithmVotes();
      if (votes > 0 && covered * 100 >= COVERED_VOTES * votes) {
        return folded.subList(0, i + 1);
      }
    }
    return folded;
  }

  /** The spellings the case is shown with, most voted first. */
  List<Row> listed() {
    return shown;
  }

  /**
   * The spellings left off the case's sheet, by their votes in all four slots: the sheet's own
   * order is front right's, but past it a spelling voted for only in another slot still ranks.
   */
  List<Row> unshown() {
    List<Row> rest = new ArrayList<Row>(rows);
    rest.removeAll(shown);
    Collections.sort(rest, new Comparator<Row>() {
      @Override
      public int compare(Row one, Row other) {
        return (other.votes + other.otherVotes()) - (one.votes + one.otherVotes()); // stable
      }
    });
    return Collections.unmodifiableList(rest);
  }

  /** Whether the most voted spelling is far enough ahead of the next shown one to recommend. */
  boolean leadIsClear() {
    return shown.size() > 1 && votes > 0 && shown.get(0).votes >= shown.get(1).votes * CLEAR_LEAD;
  }

  /**
   * Which algorithm the moves are, listed or not, or null for none of them, written the way the
   * table spells it for the hand it was turned in.
   */
  Row matching(String moves) {
    int at = AlgorithmForm.indexOfTurning(forms, moves, drawn);
    return at < 0 ? null : asTurned(rows.get(at), moves);
  }

  /**
   * The spelling of the row's algorithm the moves were turned as: the one naming the very faces the
   * execution named, and otherwise one that is the same turning from some other grip.
   *
   * <p><b>Spellings are not interchangeable to the solver.</b> The table writes one from the other
   * hand and another from another grip, and handing back the most voted one for either writes a
   * solver's R moves on L. Nothing about the execution makes that reading wrong, and everything
   * about the solver's hands does.
   */
  private Row asTurned(Row row, String moves) {
    if (row.siblings.size() < 2) {
      return row;
    }
    List<String> turned = AlgorithmForm.comparable(moves);
    String key = AlgorithmForm.keyAsDrawn(moves, drawn);
    String shape = evidence(row, moves);
    boolean bothEnds = shape != null && split(row, shape);
    Row sameFaces = null;
    Row sameTurning = null;
    for (Row sibling : row.siblings) {
      if (!turned.isEmpty() && turned.equals(AlgorithmForm.comparable(sibling.moves))
          && (sameFaces == null || closer(sibling, sameFaces, shape, bothEnds, true))) {
        sameFaces = sibling;
      }
      if (key != null && key.equals(AlgorithmForm.keyAsDrawn(sibling.moves, drawn))
          && (sameTurning == null || closer(sibling, sameTurning, shape, bothEnds, false))) {
        sameTurning = sibling;
      }
    }
    return sameFaces != null ? sameFaces : sameTurning != null ? sameTurning : row;
  }

  /** Whether a wide or slice the moves kept sits at the same turn in the spelling. */
  boolean keptWideIn(String moves, String spelling) {
    String shape = shape(moves, sideWidesAreFaces);
    return wideOrSlice(shape) && agreement(shape, spelling)[1] > 0;
  }

  /**
   * Whether one spelling is nearer the execution than the other: shaped exactly like it, then more
   * of its wides and slices at the same turns, then fewer of them turned as something else, then
   * (where asked) fewer cube rotations. A wide the execution lacks says nothing: gyros miss some.
   */
  private boolean closer(Row one, Row other, String shape, boolean bothEnds,
      boolean byRotations) {
    int[] mine = agreement(shape, one.moves, bothEnds);
    int[] theirs = agreement(shape, other.moves, bothEnds);
    for (int i = 0; i < mine.length; i++) {
      if (mine[i] != theirs[i]) {
        return mine[i] > theirs[i];
      }
    }
    return byRotations && rotations(one.moves) < rotations(other.moves);
  }

  /**
   * How near a spelling is the execution, larger nearer: shaped exactly alike, how many of the
   * execution's wides and slices it turns alike at the same turn, and minus how many it turns as
   * something else. All 0 for an execution with neither.
   *
   * @param bothEnds false to line the turns up only against a spelling of the execution's length,
   *     true to line them up from either end, for an execution no spelling has the length of
   */
  private int[] agreement(String shape, String spelling, boolean bothEnds) {
    int[] agreement = new int[3];
    if (shape == null) {
      return agreement;
    }
    String spelled = shape(spelling, sideWidesAreFaces);
    String[] turns = shape.trim().split(" ");
    String[] spelledTurns = spelled.trim().split(" ");
    agreement[0] = !sideWidesAreFaces && shape.equals(spelled) ? 1 : 0;
    boolean aligned = turns.length == spelledTurns.length;
    int shift = turns.length - spelledTurns.length;
    for (int i = 0; i < turns.length; i++) {
      if (turns[i].isEmpty() || turns[i].charAt(0) == 'f') {
        continue;
      }
      boolean fromStart = (aligned || bothEnds) && i < spelledTurns.length
          && turns[i].equals(spelledTurns[i]);
      boolean fromEnd = bothEnds && i - shift >= 0 && i - shift < spelledTurns.length
          && turns[i].equals(spelledTurns[i - shift]);
      if (fromStart || fromEnd) {
        agreement[1]++;
      } else {
        agreement[2]--;
      }
    }
    return agreement;
  }

  /**
   * Whether the moves kept a wide or slice that says which spelling they were turned in: one at a
   * turn where a spelling of their algorithm has one too. Faces alone say nothing, and a wide at
   * any other turn is the gyro's frame flickering, so neither is evidence.
   */
  boolean keptWide(String moves) {
    int at = AlgorithmForm.indexOfTurning(forms, moves, drawn);
    return at >= 0 && evidence(rows.get(at), moves) != null;
  }

  /** The execution's shape where it is evidence for one of the row's spellings, or null. */
  private String evidence(Row row, String moves) {
    String shape = shape(moves, sideWidesAreFaces);
    if (!wideOrSlice(shape)) {
      return null;
    }
    boolean bothEnds = split(row, shape);
    for (Row spelling : spellingsOf(row)) {
      if (agreement(shape, spelling.moves, bothEnds)[1] > 0) {
        return shape;
      }
    }
    return null;
  }

  /**
   * Whether no spelling of the row has as many turns as the execution: the gyro's frame split or
   * merged one somewhere, so its turns line up with a spelling from one end or the other. Where a
   * spelling has its length, only that one lines up, or a frame-made wide would credit a spelling
   * of another length.
   */
  private boolean split(Row row, String shape) {
    int length = shape.trim().split(" ").length;
    for (Row spelling : spellingsOf(row)) {
      if (shape(spelling.moves, sideWidesAreFaces).trim().split(" ").length == length) {
        return false;
      }
    }
    return true;
  }

  private static List<Row> spellingsOf(Row row) {
    return row.siblings.isEmpty() ? Collections.singletonList(row) : row.siblings;
  }

  private static boolean wideOrSlice(String shape) {
    return shape.indexOf('w') >= 0 || shape.indexOf('s') >= 0;
  }

  /**
   * Which turns are wides, slices or faces, in order, with their amounts: the rotations left out
   * and the last layer's turns taken off both ends, where an execution's alignment sits.
   */
  static String shape(String moves, boolean sideWidesAreFaces) {
    List<String> turns = new ArrayList<String>();
    for (String token : moves.trim().split("\\s+")) {
      if (!token.isEmpty() && "xyz".indexOf(token.charAt(0)) < 0) {
        turns.add(token);
      }
    }
    int from = 0;
    int to = turns.size();
    while (from < to && turns.get(from).charAt(0) == 'U') {
      from++;
    }
    while (to > from && turns.get(to - 1).charAt(0) == 'U') {
      to--;
    }
    StringBuilder shape = new StringBuilder();
    for (String turn : turns.subList(from, to)) {
      char layer = turn.charAt(0);
      boolean wide = (Character.isLowerCase(layer) || turn.indexOf('w') > 0)
          && !(sideWidesAreFaces && "RLFB".indexOf(Character.toUpperCase(layer)) >= 0);
      shape.append(wide ? 'w' : "MES".indexOf(layer) >= 0 ? 's' : 'f')
          .append(turn.replaceAll("^[A-Za-z]w?", "")).append(' ');
    }
    return shape.toString();
  }

  /**
   * How many times a spelling turns the cube. Of two spellings of one turning, the one that turns
   * the cube less writes more of it on the faces it is: a solver who turned R is shown R.
   */
  private static int rotations(String moves) {
    int rotations = 0;
    for (String token : moves.trim().split("\\s+")) {
      if (!token.isEmpty() && "xyz".indexOf(token.charAt(0)) >= 0) {
        rotations++;
      }
    }
    return rotations;
  }

  /**
   * Whether an execution is not standard, and how long it is beside the shortest shown algorithm.
   * Notation nothing can read is not off the list, it is unknown.
   */
  AlgorithmExecution read(String moves) {
    if (moves == null || AlgorithmForm.key(moves) == null) {
      return new AlgorithmExecution(false, 0, 0);
    }
    // The other hand's version of a standard algorithm is standard, even with its own row not.
    boolean unusual = !rows.isEmpty()
        && AlgorithmForm.indexOfTurning(standardForms, moves, drawn) < 0;
    return new AlgorithmExecution(unusual, AlgorithmForm.lengthAsDrawn(moves, drawn), shortest());
  }

  /**
   * The shortest of the algorithms holding {@link #COVERED_VOTES}% of the front-right votes, all
   * their spellings together, which is what a long execution is measured against: not a rare
   * spelling the sheet brings in, nor one only another slot lists. An algorithm no spelling of
   * which holds {@link #SHOWN_SHARE}% does not count.
   */
  private int shortest() {
    int shortest = 0;
    int covered = 0;
    for (Row row : folded()) {
      if (covered > 0 && covered * 100 >= COVERED_VOTES * votes) {
        break;
      }
      List<String> form = forms.get(rows.indexOf(row));
      // folded() writes an algorithm as its most voted spelling
      boolean voted = covered == 0 || row.votes * 100 >= SHOWN_SHARE * votes;
      if (voted && !form.isEmpty() && (shortest == 0 || form.size() < shortest)) {
        shortest = form.size();
      }
      covered += row.algorithmVotes();
    }
    return shortest;
  }

  /** One spelling of an algorithm, with its votes. */
  static final class Row {

    private final String moves;
    private final String emptySlot;
    /** Every row spelling the same algorithm, this one included, most voted first. */
    private final List<Row> siblings = new ArrayList<Row>();
    private final int[] slotVotes = new int[SLOTS];
    private final int votes;
    private int share;
    private int algorithmShare;

    private Row(String moves, String emptySlot, int votes) {
      this.moves = moves;
      this.emptySlot = emptySlot;
      this.votes = votes;
    }

    String getMoves() {
      return moves;
    }

    /** The share of its case's votes this spelling holds, in percent. */
    int getShare() {
      return share;
    }

    /** The share of its case's votes all spellings of this algorithm hold together, in percent. */
    int getAlgorithmShare() {
      return algorithmShare;
    }

    int getVotes() {
      return votes;
    }

    private int algorithmVotes() {
      if (siblings.isEmpty()) {
        return votes;
      }
      int held = 0;
      for (Row sibling : siblings) {
        held += sibling.votes;
      }
      return held;
    }

    /** The slot ("fl", "br") an F2L algorithm needs empty, or null. */
    String getEmptySlot() {
      return emptySlot;
    }

    /** Its votes in the slots other than front right, for a table that counts them. */
    int otherVotes() {
      return slotVotes[1] + slotVotes[2] + slotVotes[3];
    }
  }
}
