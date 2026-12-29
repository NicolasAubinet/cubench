package com.cube.nanotimer.coach;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reference shares for the Solve tab and Coach.
 *
 * <p>The Solve tab uses community shares, with a fallback measured on 2026-12-29. Each of
 * 38 Cubench solvers contributed one 100-solve CFOP window. We divided each step mean by the
 * sum of the four means, then averaged those shares equally across solvers.
 *
 * <p>Coach uses CubeSkills' idealised CFOP targets. Its {@link StepShares} calculation weights
 * each mean by the number of occurrences, so skipped steps affect the comparison differently.
 */
public final class StepBaseline {

  /** Bumped whenever the Coach targets change, so a plan can record which table it used. */
  public static final int VERSION = 1;

  private static final String CFOP = "cfop";

  private static final Map<String, Map<String, Double>> SHARES;
  private static final Map<String, Double> TYPICAL_CFOP;

  static {
    Map<String, Double> cfop = new LinkedHashMap<String, Double>();
    cfop.put("cross", Double.valueOf(0.12));
    cfop.put("f2l", Double.valueOf(0.50));
    cfop.put("oll", Double.valueOf(0.165));
    cfop.put("pll", Double.valueOf(0.215));
    Map<String, Map<String, Double>> shares = new LinkedHashMap<String, Map<String, Double>>();
    shares.put(CFOP, Collections.unmodifiableMap(cfop));
    SHARES = Collections.unmodifiableMap(shares);

    Map<String, Double> typical = new LinkedHashMap<String, Double>();
    typical.put("cross", 0.13017);
    typical.put("f2l", 0.51842);
    typical.put("oll", 0.15286);
    typical.put("pll", 0.19855);
    TYPICAL_CFOP = Collections.unmodifiableMap(typical);
  }

  private StepBaseline() {
  }

  /**
   * Whether a method has been researched at all. Only CFOP has, so a Roux or a blind solve is left
   * alone rather than measured against somebody else's steps.
   */
  public static boolean has(String method) {
    return method != null && SHARES.containsKey(method);
  }

  /**
   * The shares a method's steps should take, renormalized over the ones asked for.
   *
   * <p>Dropping a step from the comparison has to drop it from the baseline too. A solver two-looking
   * the last layer spends far more than 16.5% on OLL, which makes every other step's share of the
   * whole look better than it is, and comparing what is left against un-renormalized figures would
   * hide a step that really is slow.
   *
   * @param method the method the solves were read as, "cfop"
   * @param families the steps being compared; ones the table does not know are ignored
   * @return each named step's share of the steps named, or empty when there is nothing to compare
   */
  public static Map<String, Double> shares(String method, Collection<String> families) {
    return normalized(SHARES.get(method), families);
  }

  /** Cubench's observed shares for the Solve tab, over just the steps shown. */
  public static Map<String, Double> typicalShares(String method, Collection<String> families) {
    return typicalShares(method, families, Collections.emptyMap());
  }

  /** Use the bundled comparison until the usage snapshot carries a valid population split. */
  public static Map<String, Double> typicalShares(String method, Collection<String> families,
      Map<String, Map<String, Double>> baselines) {
    Map<String, Double> table = baselines.get(method);
    Map<String, Double> result = normalized(table == null && CFOP.equals(method)
        ? TYPICAL_CFOP : table, families);
    return result.size() < 2 ? Collections.emptyMap() : result;
  }

  private static Map<String, Double> normalized(Map<String, Double> table,
      Collection<String> families) {
    if (table == null) {
      return Collections.emptyMap();
    }
    Map<String, Double> kept = new LinkedHashMap<String, Double>();
    double total = 0;
    for (String family : families) {
      Double share = table.get(family);
      if (share != null) {
        kept.put(family, share);
        total += share.doubleValue();
      }
    }
    if (total <= 0) {
      return Collections.emptyMap();
    }
    Map<String, Double> shares = new LinkedHashMap<String, Double>();
    for (Map.Entry<String, Double> entry : kept.entrySet()) {
      shares.put(entry.getKey(), Double.valueOf(entry.getValue().doubleValue() / total));
    }
    return Collections.unmodifiableMap(shares);
  }
}
