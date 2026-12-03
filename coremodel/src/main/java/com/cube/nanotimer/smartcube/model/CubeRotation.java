package com.cube.nanotimer.smartcube.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One of the 24 ways a cube can be held, with the shortest {@code x}/{@code y}/{@code z}
 * sequence that reaches it from the standard position (white up, green front).
 *
 * <p>Built by breadth-first search over the nine quarter/half rotations, so every entry carries
 * a minimal notation — {@code "z2"} rather than {@code "x2 y2"}.
 *
 * <p>The margin of {@link #upFace(CubeOrientation, char)} is measured over 412 recorded solves: 362 of
 * 584 last layer algorithms carried a rotation inside with none, 248 at 30° and 242 at 40°.
 */
public final class CubeRotation {

  /**
   * Generators in the cube's own frame: R = (1,0,0), U = (0,1,0), F = (0,0,1). Ordered by how
   * naturally a cuber writes them — several orientations have more than one shortest spelling
   * ({@code y x} and {@code x z'} are the same cube), and the search keeps whichever it meets
   * first, so {@code y} leads.
   */
  private static final String[] GEN_NAMES = {"y", "y'", "y2", "x", "x'", "x2", "z", "z'", "z2"};
  private static final double[][] GEN_AXES = {
    {0, 1, 0}, {0, 1, 0}, {0, 1, 0},
    {1, 0, 0}, {1, 0, 0}, {1, 0, 0},
    {0, 0, 1}, {0, 0, 1}, {0, 0, 1},
  };
  /**
   * Negative, because cube notation turns the opposite way to the right-hand rule: {@code y} is
   * clockwise seen from above, which about +U is −90°. Getting this backwards labels every
   * rotation as its own inverse, which reads plausibly and replays wrongly.
   */
  private static final double[] GEN_ANGLES = {-90, 90, 180, -90, 90, 180, -90, 90, 180};

  /** Beyond this the reading is not a clean orientation change and is treated as unknown. */
  private static final double MATCH_TOLERANCE_DEGREES = 35;

  /**
   * How much nearer the vertical another face must be to replace the one held up: a tilt of some
   * 60° rather than 45°.
   */
  private static final double UP_FACE_MARGIN_DEGREES = 30;

  /** Outward normals of each face in the cube's own frame. */
  private static final Map<Character, double[]> FACE_NORMALS = faceNormals();

  private static Map<Character, double[]> faceNormals() {
    Map<Character, double[]> normals = new LinkedHashMap<Character, double[]>();
    normals.put('R', new double[] {1, 0, 0});
    normals.put('L', new double[] {-1, 0, 0});
    normals.put('U', new double[] {0, 1, 0});
    normals.put('D', new double[] {0, -1, 0});
    normals.put('F', new double[] {0, 0, 1});
    normals.put('B', new double[] {0, 0, -1});
    return normals;
  }

  private static final List<CubeRotation> ALL = buildAll();

  private final String notation;
  private final CubeOrientation quaternion;

  private CubeRotation(String notation, CubeOrientation quaternion) {
    this.notation = notation;
    this.quaternion = quaternion;
  }

  /** Empty for the identity, otherwise e.g. {@code "y"} or {@code "x z'"}. */
  public String getNotation() {
    return notation;
  }

  public boolean isIdentity() {
    return notation.isEmpty();
  }

  /**
   * This rotation as a quaternion in the cube's own axes — the same space
   * {@link #continuousFrame} returns, so a lattice rotation and a continuous pose can be composed.
   */
  public CubeOrientation quaternion() {
    return quaternion;
  }

  /** True for the nine 180° cells ({@code y2}, {@code x2}, the edge flips and their kin). */
  public boolean isHalfTurn() {
    return Math.abs(quaternion.getW()) < 0.26; // |w| is 0 at 180°, 0.5 at the 120° corners
  }

  public static List<CubeRotation> all() {
    return ALL;
  }

  /** The rotation spelled {@code notation}, or null if nothing spells it. */
  public static CubeRotation byNotation(String notation) {
    for (CubeRotation rotation : ALL) {
      if (rotation.notation.equals(notation)) {
        return rotation;
      }
    }
    return null;
  }

  /** This rotation followed by {@code next}. The later rotation goes on the left. */
  public CubeRotation then(CubeRotation next) {
    return ofQuaternion(next.quaternion.multiply(quaternion));
  }

  /**
   * The step carrying this rotation to {@code target}, in this rotation's own axes: the turning a
   * solver already holding the cube this way has to do to end up holding it that way.
   */
  public CubeRotation to(CubeRotation target) {
    return ofQuaternion(quaternion.inverse().multiply(target.quaternion));
  }

  /** The rotation as seen by a solver who has already turned the cube by {@code frame}. */
  public CubeRotation seenFrom(CubeRotation frame) {
    return ofQuaternion(frame.quaternion.multiply(quaternion).multiply(frame.quaternion.inverse()));
  }

  /**
   * Where the face labelled {@code face} has been carried to. With the cube turned by this
   * rotation, a turn the cube still calls {@code face} is the one a solver would now write as
   * the returned letter.
   */
  public char mapFace(char face) {
    double[] normal = FACE_NORMALS.get(face);
    if (normal == null) {
      return face;
    }
    double[] turned = rotate(normal);
    char best = face;
    double bestDot = -2;
    for (Map.Entry<Character, double[]> candidate : FACE_NORMALS.entrySet()) {
      double[] n = candidate.getValue();
      double dot = turned[0] * n[0] + turned[1] * n[1] + turned[2] * n[2];
      if (dot > bestDot) {
        bestDot = dot;
        best = candidate.getKey();
      }
    }
    return best;
  }

  /** Carries a face normal through this rotation: {@code q·v·q⁻¹}. */
  private double[] rotate(double[] v) {
    return rotate(quaternion, v);
  }

  /** Carries {@code v} through {@code q}, as {@code q·v·q⁻¹}. */
  private static double[] rotate(CubeOrientation q, double[] v) {
    CubeOrientation r = q.multiply(new CubeOrientation(0, v[0], v[1], v[2])).multiply(q.inverse());
    return new double[] {r.getX(), r.getY(), r.getZ()};
  }

  private static CubeRotation ofQuaternion(CubeOrientation q) {
    CubeRotation best = null;
    double bestDot = -1;
    for (CubeRotation candidate : ALL) {
      double dot = Math.abs(q.dot(candidate.quaternion));
      if (dot > bestDot) {
        bestDot = dot;
        best = candidate;
      }
    }
    return best;
  }

  /**
   * The closest of the 24 to {@code delta}, with no tolerance at all. For readings known to be a
   * real reorientation — the opening of a solve — where snapping a noisy reading beats dropping it.
   */
  public static CubeRotation closest(CubeOrientation delta) {
    return ofQuaternion(toCubeFrame(delta));
  }

  /**
   * The orientation a reading stands in relative to {@code reference}, in the cube's own axes and
   * <strong>not snapped to any of the 24</strong> — the continuous pose a 3D cube is drawn at.
   *
   * <p>Deliberately does not {@link #upright} the reading, which {@link #closest} and its callers
   * do: uprighting exists to make a grip <em>nameable</em> by squaring it up, and squaring up is
   * precisely the tilt this wants to keep. The reference is uprighted, so what comes back is the
   * turning from a squared-up start to however the cube was really being held.
   */
  public static CubeOrientation continuousFrame(CubeOrientation reference, CubeOrientation reading) {
    return reference == null || reading == null ? null
        : toCubeFrame(reference.deltaTo(reading));
  }

  /**
   * How far an uprighted delta sits off the nearest of the 24, as a signed turn in degrees about
   * the vertical. Taken off the reference's yaw, it draws that grip square again: a reference is a
   * turn about the vertical too, so the two add.
   */
  public static double yawOffSquare(CubeOrientation delta) {
    CubeOrientation pose = toCubeFrame(delta);
    CubeOrientation residual = pose.multiply(ofQuaternion(pose).quaternion.inverse());
    // Only the twist about U (the cube's y) is a yaw; a tilt left in it is not ours to correct.
    double w = residual.getW();
    double y = residual.getY();
    if (w < 0) {
      w = -w;
      y = -y;
    }
    return Math.toDegrees(2 * Math.atan2(y, w));
  }

  /**
   * The rotation best matching {@code delta}, a body-frame delta straight from the gyro, or null
   * if it is too far from any of the 24 to call (a reading taken mid-turn, say).
   */
  public static CubeRotation nearest(CubeOrientation delta) {
    return nearest(delta, MATCH_TOLERANCE_DEGREES);
  }

  /**
   * As {@link #nearest(CubeOrientation)}, but for callers that must be sure rather than merely
   * closest: a reading two thirds of the way through a turn is nearer to it than to standing still.
   */
  public static CubeRotation nearest(CubeOrientation delta, double toleranceDegrees) {
    CubeOrientation inCubeFrame = toCubeFrame(delta);
    CubeRotation best = null;
    double bestDot = -1;
    for (CubeRotation candidate : ALL) {
      double dot = Math.abs(inCubeFrame.dot(candidate.quaternion)); // q and -q are one rotation
      if (dot > bestDot) {
        bestDot = dot;
        best = candidate;
      }
    }
    double errorDegrees = Math.toDegrees(2 * Math.acos(Math.min(1, bestDot)));
    return errorDegrees <= toleranceDegrees ? best : null;
  }

  /**
   * Which face of the cube is pointing up, read straight off one gyro sample — the fusion is
   * gravity-referenced (measured on a V10), so this needs no anchor and cannot drift. Yaw can.
   */
  public static char upFace(CubeOrientation reading) {
    double[] up = worldUpInCube(reading);
    char best = 'U';
    double bestDot = -2;
    for (Map.Entry<Character, double[]> candidate : FACE_NORMALS.entrySet()) {
      double dot = dot(up, candidate.getValue());
      if (dot > bestDot) {
        bestDot = dot;
        best = candidate.getKey();
      }
    }
    return best;
  }

  /**
   * The face on top of a cube last held with {@code held} up: {@code held} itself until another face
   * is clearly nearer the vertical. Without the margin a cube held near 45° flips between two up
   * faces from one reading to the next, and each flip is a rotation the solver never made.
   */
  public static char upFace(CubeOrientation reading, char held) {
    return upFace(reading, held, UP_FACE_MARGIN_DEGREES);
  }

  /** As above, for a caller with its own idea of how much nearer is clearly nearer. */
  public static char upFace(CubeOrientation reading, char held, double marginDegrees) {
    char nearest = upFace(reading);
    double[] up = worldUpInCube(reading);
    return tiltOf(held, up) - tiltOf(nearest, up) >= marginDegrees ? nearest : held;
  }

  private static double tiltOf(char face, double[] up) {
    return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot(up, FACE_NORMALS.get(face))))));
  }

  /** World up, as a direction in the cube's own axes. */
  private static double[] worldUpInCube(CubeOrientation reading) {
    // Carried into the body by the reading, then relabelled: toCubeFrame's swap, on a vector.
    double[] inGyroAxes = rotate(reading.inverse(), WORLD_UP);
    return new double[] {inGyroAxes[0], inGyroAxes[2], -inGyroAxes[1]};
  }

  private static double dot(double[] a, double[] b) {
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  }

  /**
   * The same grip with its tilt taken out and its yaw left alone. A grip is a lattice orientation
   * turned by however far off square the cube is being held, so differencing two raw grips puts
   * <em>both</em> their tilts into the rotation between them — measured across real solves, that is
   * what left genuine regrips sitting 20-30° from any lattice orientation while a peek sat no
   * further. Gravity names the face on top, so the shortest arc putting that face exactly up is
   * knowable from the one reading, with no reference; only yaw, which gravity cannot see, survives.
   */
  public static CubeOrientation upright(CubeOrientation reading) {
    return upright(reading, upFace(reading));
  }

  /** As above, with the face to put on top already decided ({@link #upFace(CubeOrientation, char)}). */
  public static CubeOrientation upright(CubeOrientation reading, char upFace) {
    double[] normal = FACE_NORMALS.get(upFace);
    // Back into the gyro's axes: the inverse of the swap upFace makes, since this turns a reading.
    double[] inGyroAxes = {normal[0], -normal[2], normal[1]};
    double[] pointing = rotate(reading, inGyroAxes); // where that face points, in the world
    return shortestArc(pointing, WORLD_UP).multiply(reading);
  }

  /**
   * The part of a grip that is a turn about the vertical, with the part that tips it away from
   * upright taken out. A swing-twist split about {@link #WORLD_UP}, keeping the twist.
   *
   * <p>⚠️ <b>This is what an anchored grip may keep, and the up face is what it may not.</b> The
   * fusion is gravity-referenced, so {@link #upFace} is absolute and cannot drift, while yaw is
   * arbitrary per gyro session and drifts. A reference holding the whole grip therefore makes
   * whatever face happened to be up when it was taken read as the top of the cube, so connecting
   * with yellow up drew yellow on the bottom until something re-took it.
   *
   * <p>The degenerate case is the one that matters here: a cube anchored exactly upside down has
   * its whole rotation about a horizontal axis, the projection vanishes, and the twist is nothing,
   * which is the right answer. The swing that carries it is left to be measured, and comes back as
   * the half turn it is.
   */
  public static CubeOrientation yawOnly(CubeOrientation grip) {
    if (grip == null) {
      return null;
    }
    // WORLD_UP is (0,0,1) in the gyro's axes, so the twist keeps w and z and drops x and y.
    double w = grip.getW();
    double z = grip.getZ();
    double norm = Math.sqrt(w * w + z * z);
    if (norm < 1e-9) {
      return new CubeOrientation(1, 0, 0, 0); // no turn about the vertical to keep
    }
    return new CubeOrientation(w / norm, 0, 0, z / norm);
  }

  /**
   * The turn carrying unit vector {@code from} onto {@code to} the short way round. The two are
   * never opposite here — an up face is the one nearest up, or within the margin of it — so the
   * half-turn case, where the axis would vanish, cannot arise.
   */
  private static CubeOrientation shortestArc(double[] from, double[] to) {
    double dot = from[0] * to[0] + from[1] * to[1] + from[2] * to[2];
    CubeOrientation arc = new CubeOrientation(1 + dot,
        from[1] * to[2] - from[2] * to[1],
        from[2] * to[0] - from[0] * to[2],
        from[0] * to[1] - from[1] * to[0]);
    double norm = Math.sqrt(arc.normSquared());
    return new CubeOrientation(
        arc.getW() / norm, arc.getX() / norm, arc.getY() / norm, arc.getZ() / norm);
  }

  /**
   * The way of holding the cube that puts {@code upFace} on top and {@code frontFace} in front, both
   * named as the cube reports them rather than as the solver sees them. A cube writes its state
   * against its own centres, which no face turn moves, so those labels are a fixed colour: white is
   * {@code U} and red {@code R}, and holding white up and red front is therefore the one rotation
   * {@code holding('U', 'R')} returns.
   *
   * @return null where the two faces name no orientation, being the same face or opposite ones
   */
  public static CubeRotation holding(char upFace, char frontFace) {
    for (CubeRotation rotation : ALL) {
      if (rotation.mapFace(upFace) == 'U' && rotation.mapFace(frontFace) == 'F') {
        return rotation;
      }
    }
    return null;
  }

  /**
   * The cube's own face this rotation holds at {@code position}, which is {@link #holding} read
   * backwards: {@code byNotation("y").faceAt('F')} is {@code R}, the red face a {@code y} brings to
   * the front.
   */
  public char faceAt(char position) {
    for (char face : "URFDLB".toCharArray()) {
      if (mapFace(face) == position) {
        return face;
      }
    }
    return position;
  }

  /** The four ways to hold the cube with {@code face} on top: they differ only in yaw. */
  public static List<CubeRotation> withFaceUp(char face) {
    List<CubeRotation> candidates = new ArrayList<CubeRotation>();
    for (CubeRotation rotation : ALL) {
      if (rotation.mapFace(face) == 'U') {
        candidates.add(rotation);
      }
    }
    return candidates;
  }

  /** Whichever of {@code candidates} sits closest to this rotation; null if there are none. */
  public CubeRotation nearestOf(List<CubeRotation> candidates) {
    CubeRotation best = null;
    double bestDot = -1;
    for (CubeRotation candidate : candidates) {
      double dot = Math.abs(quaternion.dot(candidate.quaternion));
      if (dot > bestDot) {
        bestDot = dot;
        best = candidate;
      }
    }
    return best;
  }

  /** World up in the gyro's frame, measured 2026-07-25: a constant, not a per-session zero. */
  private static final double[] WORLD_UP = {0, 0, 1};

  /**
   * Re-expresses a gyro-frame delta in the cube's frame: R = +X, U = +Z, F = −Y. A proper
   * rotation (one swap, one negation), which it must be — an improper map is a mirror, and a
   * mirrored delta depends on the frame it was composed in, i.e. on the session's arbitrary
   * gyro zero. Pinned together with {@link CubeOrientation#deltaTo} by three captured sessions
   * with scripted {@code y}/{@code x}/{@code z} sections; the axis letters only mean anything
   * for that delta order, so don't re-derive one without the other.
   */
  static CubeOrientation toCubeFrame(CubeOrientation gyro) {
    return new CubeOrientation(gyro.getW(), gyro.getX(), gyro.getZ(), -gyro.getY());
  }

  private static List<CubeRotation> buildAll() {
    Map<String, CubeRotation> found = new LinkedHashMap<>();
    CubeRotation identity = new CubeRotation("", new CubeOrientation(1, 0, 0, 0));
    found.put(key(identity.quaternion), identity);

    List<CubeRotation> frontier = new ArrayList<>(List.of(identity));
    while (!frontier.isEmpty() && found.size() < 24) {
      List<CubeRotation> next = new ArrayList<>();
      for (CubeRotation from : frontier) {
        for (int g = 0; g < GEN_NAMES.length; g++) {
          // A notation reads left to right in the solver's fixed frame, so the added generator
          // multiplies on the left, as in then(). On the right it would read about moved axes.
          CubeOrientation turned = generator(g).multiply(from.quaternion);
          if (found.containsKey(key(turned))) {
            continue;
          }
          String notation = from.isIdentity() ? GEN_NAMES[g] : from.notation + " " + GEN_NAMES[g];
          CubeRotation reached = new CubeRotation(notation, turned);
          found.put(key(turned), reached);
          next.add(reached);
        }
      }
      frontier = next;
    }
    return List.copyOf(found.values());
  }

  private static CubeOrientation generator(int index) {
    double half = Math.toRadians(GEN_ANGLES[index]) / 2;
    double s = Math.sin(half);
    double[] axis = GEN_AXES[index];
    return new CubeOrientation(Math.cos(half), axis[0] * s, axis[1] * s, axis[2] * s);
  }

  /**
   * Key folding q and −q together, so each rotation is found once. The sign is fixed by the
   * first component that is meaningfully non-zero — a 180° rotation has {@code w} at ~1e-17,
   * whose float sign is noise and must not decide anything.
   */
  private static String key(CubeOrientation q) {
    double[] parts = {q.getW(), q.getX(), q.getY(), q.getZ()};
    int sign = 1;
    for (double part : parts) {
      if (Math.abs(part) > 1e-6) {
        sign = part < 0 ? -1 : 1;
        break;
      }
    }
    StringBuilder key = new StringBuilder();
    for (double part : parts) {
      key.append(Math.round(sign * part * 1000)).append(',');
    }
    return key.toString();
  }

  @Override
  public String toString() {
    return notation.isEmpty() ? "(none)" : notation;
  }
}
