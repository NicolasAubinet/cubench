package com.cube.nanotimer.smartcube.step;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The algorithms worth showing for a last-layer case, and how many of the people who voted on them
 * use each.
 *
 * <p>Most cases have several good algorithms and no way to choose between them from first
 * principles, so the tie is broken by what people actually do: the counts come from SpeedCubeDB's
 * community votes, taken once by hand and committed, never fetched at run time. They rank the top
 * few algorithms a case is usually taught with rather than every algorithm that exists, so a share
 * here is a share of those, not of the whole world.
 *
 * <p><b>Which of them are listed</b>, and so which executions are worth pointing out, is decided by
 * {@link AlgorithmList}, by the same rules as an F2L pair's.
 *
 * <p>Every algorithm of a case is written for the cube held the way the case is drawn. The most
 * used one turns it nowhere first and {@link LastLayerDiagram} reads the picture off that, so the
 * rest carry whatever rotation picks the cube up the same way. Without that a listed algorithm can
 * be a quarter turn from the picture beside it and still be a correct algorithm for the case, which
 * is the one kind of wrong the case check below cannot see.
 *
 * <p>Every row is checked by {@code LastLayerCaseAlgorithmsTest}: an algorithm that does not solve
 * the case it is filed under fails the build, which is what makes taking a table off a website safe
 * at all. A vote count cannot be checked that way and is only ever used for ordering.
 */
public final class LastLayerCaseAlgorithms {

  /** One row per algorithm: the case it solves, the algorithm, and the votes it holds. */
  private static final String[][] ALGORITHMS = {
    {"pll_aa", "x R' U R' D2 R U' R' D2 R2 x'", "195"},
    {"pll_aa", "y' x L2 D2 L' U' L D2 L' U L'", "47"},
    {"pll_aa", "l' U R' D2 R U' R' D2 R2 x'", "42"},
    {"pll_aa", "y x' R2 D2 R' U' R D2 R' U R' x", "42"},
    {"pll_ab", "x R2 D2 R U R' D2 R U' R x'", "164"},
    {"pll_ab", "y' x L U' L D2 L' U L D2 L2", "31"},
    {"pll_ab", "y x' R U' R D2 R' U R D2 R2 x", "25"},
    {"pll_ab", "R' B' R U' R D R' U R D' R2 B R", "18"},
    {"pll_e", "x' R U' R' D R U R' D' R U R' D R U' R' D' x", "163"},
    {"pll_e", "R' U' R' D' R U' R' D R U R' D' R U R' D R2", "46"},
    {"pll_e", "y R2 U F' R' U R U' R' U R U' R' U R U' F U' R2", "31"},
    {"pll_e", "x' L' U L D' L' U' L D L' U' L D' L' U L D", "17"},
    {"pll_f", "R' U' F' R U R' U' R' F R2 U' R' U' R U R' U R", "193"},
    {"pll_f", "R' F R f' R' F R2 U R' U' R' F' R2 U R' S", "55"},
    {"pll_f", "y' R' U R U' R2 F' U' F U R F R' F' R2", "42"},
    {"pll_f", "R2 F R F' R' U' F' U F R2 U R' U' R", "16"},
    {"pll_ga", "R2 U R' U R' U' R U' R2 D U' R' U R D'", "119"},
    {"pll_ga", "R2 u R' U R' U' R u' R2 F' U F", "24"},
    {"pll_ga", "y R U R' F' R U R' U' R' F R U' R' F R2 U' R' U' R U R' F'", "15"},
    {"pll_ga", "D' R2 U R' U R' U' R U' R2 U' D R' U R", "11"},
    {"pll_gb", "D R' U' R U D' R2 U R' U R U' R U' R2", "143"},
    {"pll_gb", "R' U' R U D' R2 U R' U R U' R U' R2 D", "109"},
    {"pll_gb", "y F' U' F R2 u R' U R U' R u' R2", "57"},
    {"pll_gb", "R' d' F R2 u R' U R U' R u' R2", "36"},
    {"pll_gc", "R2 U' R U' R U R' U R2 D' U R U' R' D", "98"},
    {"pll_gc", "y2 R2 F2 R U2 R U2 R' F R U R' U' R' F R2", "91"},
    {"pll_gc", "D R2 U' R U' R U R' U R2 D' U R U' R'", "75"},
    {"pll_gc", "R2 u' R U' R U R' u R2 f R' f'", "22"},
    {"pll_gd", "R U R' U' D R2 U' R U' R' U R' U R2 D'", "113"},
    {"pll_gd", "D' R U R' U' D R2 U' R U' R' U R' U R2", "35"},
    {"pll_gd", "R U R' y' R2 u' R U' R' U R' u R2", "16"},
    {"pll_gd", "y R2 F' R U R U' R' F' R U2 R' U2 R' F2 R2", "13"},
    {"pll_h", "M2 U M2 U2 M2 U M2", "140"},
    {"pll_h", "M2 U' M2 U2 M2 U' M2", "137"},
    {"pll_h", "R2 S2 R2 U' R2 S2 R2", "17"},
    {"pll_h", "M2 U2 M2 U M2 U2 M2", "14"},
    {"pll_ja", "x R2 F R F' R U2 r' U r U2 x'", "151"},
    {"pll_ja", "y' R' U L' U2 R U' R' U2 R L", "68"},
    {"pll_ja", "y2 L' U' L F L' U' L U L F' L2 U L", "64"},
    {"pll_ja", "y2 R U' L' U R' U2 L U' L' U2 L", "22"},
    {"pll_jb", "R U R' F' R U R' U' R' F R2 U' R'", "211"},
    {"pll_jb", "R U2 R' U' R U2 L' U R' U' L", "13"},
    {"pll_jb", "r' F R F' r U2 R' U R U2 R'", "8"},
    {"pll_jb", "L' U R U' L U2 R' U R U2 R'", "7"},
    {"pll_na", "R U R' U R U R' F' R U R' U' R' F R2 U' R' U2 R U' R'", "149"},
    {"pll_na", "F' R U R' U' R' F R2 F U' R' U' R U F' R'", "61"},
    {"pll_na", "R F U' R' U R U F' R2 F' R U R U' R' F", "37"},
    {"pll_na", "r' D r U2 r' D r U2 r' D r U2 r' D r U2 r' D r", "31"},
    {"pll_nb", "R' U R U' R' F' U' F R U R' F R' F' R U' R", "128"},
    {"pll_nb", "r' D' F r U' r' F' D r2 U r' U' r' F r F'", "110"},
    {"pll_nb", "R' U L' U2 R U' L R' U L' U2 R U' L", "33"},
    {"pll_nb", "R' U R U' R' F' U' F R U R' U' R U' f R f'", "23"},
    {"pll_ra", "R U' R' U' R U R D R' U' R D' R' U2 R'", "151"},
    {"pll_ra", "R U R' F' R U2 R' U2 R' F R U R U2 R'", "62"},
    {"pll_ra", "y' L U2 L' U2 L F' L' U' L U L F L2", "31"},
    {"pll_ra", "R U' R' U' R U R' U R' D' R U' R' D R2 U R'", "18"},
    {"pll_rb", "R' U2 R U2 R' F R U R' U' R' F' R2", "113"},
    {"pll_rb", "y R2 F R U R U' R' F' R U2 R' U2 R", "74"},
    {"pll_rb", "R' U2 R' D' R U' R' D R U R U' R' U' R", "49"},
    {"pll_rb", "y R' U R U R' U' R' D' R U R' D R U2 R", "8"},
    {"pll_t", "R U R' U' R' F R2 U' R' U' R U R' F'", "220"},
    {"pll_t", "R U R' U' R' F R2 U' R' U F' L' U L", "19"},
    {"pll_t", "R2 u R2 u' R2 F2 u' F2 u F2", "19"},
    {"pll_ua", "M2 U M U2 M' U M2", "137"},
    {"pll_ua", "y2 R U R' U R' U' R2 U' R' U R' U R", "120"},
    {"pll_ua", "y' R2 U' S' U2 S U' R2", "81"},
    {"pll_ua", "y2 R2 U' R' U' R U R U R U' R", "73"},
    {"pll_ub", "M2 U' M U2 M' U' M2", "129"},
    {"pll_ub", "y2 R' U R' U' R' U' R' U R U R2", "56"},
    {"pll_ub", "R2 U R U R' U' R' U' R' U R'", "42"},
    {"pll_v", "R' U R' U' R D' R' D R' U D' R2 U' R2 D R2", "106"},
    {"pll_v", "R' U R U' R' f' U' R U2 R' U' R U' R' f R", "95"},
    {"pll_v", "R' U R' U' y R' F' R2 U' R' U R' F R F", "82"},
    {"pll_v", "y R U' R U R' D R D' R U' D R2 U R2 D' R2", "81"},
    {"pll_y", "F R U' R' U' R U R' F' R U R' U' R' F R F'", "169"},
    {"pll_y", "F R' F R2 U' R' U' R U R' F' R U R' U' F'", "59"},
    {"pll_y", "R2 U' R2 U' R2 U F U F' R2 F U' F'", "14"},
    {"pll_y", "F R' F' R U R U' R2 U' R U R f' U' f", "9"},
    {"pll_z", "M' U' M2 U' M2 U' M' U2 M2", "90"},
    {"pll_z", "M2 U M2 U M' U2 M2 U2 M'", "83"},
    {"pll_z", "y M2 U' M2 U' M' U2 M2 U2 M'", "43"},
    {"pll_z", "y M' U M2 U M2 U M' U2 M2", "41"},
    {"oll_1", "R U2 R2 F R F' U2 R' F R F'", "149"},
    {"oll_1", "y R U' R2 D' r U' r' D R2 U R'", "34"},
    {"oll_1", "f R U R' U' R f' U' r' U' R U M'", "12"},
    {"oll_1", "L' U2 L2 F' L' F U2 L F' L' F", "6"},
    {"oll_2", "R U' R2 D' r U r' D R2 U R'", "89"},
    {"oll_2", "y F R U R' U' S R U R' U' f'", "64"},
    {"oll_2", "y F R U R' U' F' f R U R' U' f'", "38"},
    {"oll_2", "y2 r U r' U2 R U2 R' U2 r U' r'", "38"},
    {"oll_3", "f R U R' U' f' U' F R U R' U' F'", "44"},
    {"oll_3", "y2 R' F2 R2 U2 R' F R U2 R2 F2 R", "36"},
    {"oll_3", "y r' R2 U R' U r U2 r' U M'", "29"},
    {"oll_3", "y M R U R' U r U2 r' U M'", "19"},
    {"oll_4", "R' F2 R2 U2 R' F' R U2 R2 F2 R", "42"},
    {"oll_4", "f R U R' U' f' U F R U R' U' F'", "26"},
    {"oll_4", "y R' F R F' U' S R' U' R U R S'", "16"},
    {"oll_4", "y2 F U R U' R' F' U' F R U R' U' F'", "14"},
    {"oll_5", "r' U2 R U R' U r", "77"},
    {"oll_5", "y2 l' U2 L U L' U l", "35"},
    {"oll_5", "y2 R' F2 r U r' F R", "22"},
    {"oll_5", "y2 R' F2 L F L' F R", "2"},
    {"oll_6", "r U2 R' U' R U' r'", "85"},
    {"oll_6", "F U' R2 D R' U' R D' R2 U F'", "3"},
    {"oll_6", "y2 l U2 L' U' L U' l'", "3"},
    {"oll_6", "L F2 l' U' l F' L'", "2"},
    {"oll_7", "r U R' U R U2 r'", "77"},
    {"oll_7", "S' R U R' U R U2 R' U S", "8"},
    {"oll_7", "L' U2 L U2 L F' L' F", "6"},
    {"oll_8", "r' U' R U' R' U2 r", "51"},
    {"oll_8", "y2 l' U' L U' L' U2 l", "46"},
    {"oll_8", "y2 R U2 R' U2 R' F R F'", "26"},
    {"oll_8", "y2 R' F' r U' r' F2 R", "22"},
    {"oll_9", "R U R' U' R' F R2 U R' U' F'", "89"},
    {"oll_9", "y' R U2 R' U' S' R U' R' S", "22"},
    {"oll_9", "y F' U' F r U' r' U r U r'", "7"},
    {"oll_9", "y2 L' U' L U' L F' L' F L' U2 L", "7"},
    {"oll_10", "R U R' U R' F R F' R U2 R'", "58"},
    {"oll_10", "y F U F' R' F R U' R' F' R", "16"},
    {"oll_10", "y M' R' U2 R U R' U R U M", "9"},
    {"oll_10", "y2 L' U' L U L F' L2 U' L U F", "6"},
    {"oll_11", "r' R2 U R' U R U2 R' U M'", "45"},
    {"oll_11", "y2 r U R' U R' F R F' R U2 r'", "37"},
    {"oll_11", "S R U R' U R U2 R' U2 S'", "29"},
    {"oll_11", "M R U R' U R U2 R' U M'", "29"},
    {"oll_12", "M' R' U' R U' R' U2 R U' M", "37"},
    {"oll_12", "y F R U R' U' F' U F R U R' U' F'", "29"},
    {"oll_12", "S R' U' R U' R' U2 R U2 S'", "18"},
    {"oll_12", "y2 M L' U' L U' L' U2 L U' M'", "11"},
    {"oll_13", "F U R U2 R' U' R U R' F'", "43"},
    {"oll_13", "F U R U' R2 F' R U R U' R'", "43"},
    {"oll_13", "r U' r' U' r U r' F' U F", "28"},
    {"oll_13", "y2 f R U R2 U' R' U R U' f'", "7"},
    {"oll_14", "R' F R U R' F' R F U' F'", "56"},
    {"oll_14", "r U R' U' r' F R2 U R' U' F'", "30"},
    {"oll_14", "l' U l U l' U' l F U' F'", "9"},
    {"oll_14", "F' U' L' U L2 F L' U' L' U L", "6"},
    {"oll_15", "r' U' r R' U' R U r' U r", "40"},
    {"oll_15", "y2 l' U' l L' U' L U l' U l", "35"},
    {"oll_15", "r' U' M' U' R U r' U r", "14"},
    {"oll_15", "y2 R' F' R L' U' L U R' F R", "12"},
    {"oll_16", "r U r' R U R' U' r U' r'", "76"},
    {"oll_16", "r U M U R' U' r U' r'", "11"},
    {"oll_16", "y2 R' F R U R' U' F' R U' R' U2 R", "7"},
    {"oll_16", "y2 l U l' L U L' U' l U' l'", "4"},
    {"oll_17", "R U R' U R' F R F' U2 R' F R F'", "58"},
    {"oll_17", "y2 F R' F' R U S' R U' R' S", "51"},
    {"oll_17", "y2 F R' F' R2 r' U R U' R' U' M'", "12"},
    {"oll_17", "y' F' r U r' U' S r' F r S'", "8"},
    {"oll_18", "R U2 R2 F R F' U2 M' U R U' r'", "42"},
    {"oll_18", "y' r U R' U R U2 r2 U' R U' R' U2 r", "23"},
    {"oll_18", "F S' R U' R' S R U2 R' U' F'", "23"},
    {"oll_18", "y' R D r' U' r D' R' U' R2 F R F' R", "10"},
    {"oll_19", "S' R U R' S U' R' F R F'", "48"},
    {"oll_19", "y' M U R U R' U' M' R' F R F'", "36"},
    {"oll_19", "y' R' U2 F R U R' U' F2 U2 F R", "14"},
    {"oll_19", "y' r' R U R U R' U' r R2 F R F'", "8"},
    {"oll_20", "r U R' U' M2 U R U' R' U' M'", "56"},
    {"oll_20", "M' U2 M U2 M' U M U2 M' U2 M", "42"},
    {"oll_20", "S' R U R' S U' M' U R U' r'", "28"},
    {"oll_20", "S R' U' R U R U R U' R' S'", "24"},
    {"oll_21", "R U R' U R U' R' U R U2 R'", "77"},
    {"oll_21", "y R U2 R' U' R U R' U' R U' R'", "48"},
    {"oll_21", "y F R U R' U' R U R' U' R U R' U' F'", "34"},
    {"oll_21", "R' U' R U' R' U R U' R' U2 R", "13"},
    {"oll_22", "R U2 R2 U' R2 U' R2 U2 R", "98"},
    {"oll_22", "R' U2 R2 U R2 U R2 U2 R'", "18"},
    {"oll_22", "f R U R' U' S' R U R' U' F'", "17"},
    {"oll_22", "f R U R' U' f' F R U R' U' F'", "4"},
    {"oll_23", "R2 D R' U2 R D' R' U2 R'", "104"},
    {"oll_23", "y2 R2 D' R U2 R' D R U2 R", "40"},
    {"oll_23", "R U R' U R U2 R2 U' R U' R' U2 R", "13"},
    {"oll_23", "y R U R' U' R U' R' U2 R U' R' U2 R U R'", "5"},
    {"oll_24", "r U R' U' r' F R F'", "117"},
    {"oll_24", "y2 R' F' r U R U' r' F", "14"},
    {"oll_24", "y' x' R U R' D R U' R' D' x", "12"},
    {"oll_24", "y R U R D R' U' R D' R2", "12"},
    {"oll_25", "R U2 R D R' U2 R D' R2", "100"},
    {"oll_25", "y F' r U R' U' r' F R", "77"},
    {"oll_25", "F R' F' r U R U' r'", "63"},
    {"oll_25", "x R' U R D' R' U' R D x'", "13"},
    {"oll_26", "R U2 R' U' R U' R'", "83"},
    {"oll_26", "y' R' U' R U' R' U2 R", "42"},
    {"oll_26", "y L' U' L U' L' U2 L", "24"},
    {"oll_26", "y L' U R U' L U R'", "4"},
    {"oll_27", "R U R' U R U2 R'", "112"},
    {"oll_27", "y' R' U2 R U R' U R", "15"},
    {"oll_27", "y L' U2 L U L' U L", "8"},
    {"oll_27", "y2 L U L' U L U2 L'", "7"},
    {"oll_28", "r U R' U' M U R U' R'", "113"},
    {"oll_28", "r U R' U' r' R U R U' R'", "26"},
    {"oll_28", "R' F R S R' F' R S'", "25"},
    {"oll_28", "y2 M' U M U2 M' U M", "17"},
    {"oll_29", "r2 D' r U r' D r2 U' r' U' r", "57"},
    {"oll_29", "y R U R' U' R U' R' F' U' F R U R'", "40"},
    {"oll_29", "y S' R U R' U' R' F R F' U S", "25"},
    {"oll_29", "M U R U R' U' R' F R F' M'", "19"},
    {"oll_30", "r' D' r U' r' D r2 U' r' U r U r'", "46"},
    {"oll_30", "y' F U R U2 R' U' R U2 R' U' F'", "44"},
    {"oll_30", "y' F R' F R2 U' R' U' R U R' F2", "29"},
    {"oll_30", "y2 S' R' U' R f R' U R U' F'", "14"},
    {"oll_31", "R' U' F U R U' R' F' R", "77"},
    {"oll_31", "y2 S' L' U' L U L F' L' f", "13"},
    {"oll_31", "y S R U R' U' f' U' F", "12"},
    {"oll_31", "y' F R' F' R U R U R' U' R U' R'", "7"},
    {"oll_32", "S R U R' U' R' F R f'", "74"},
    {"oll_32", "y2 L U F' U' L' U L F L'", "20"},
    {"oll_32", "R U B' U' R' U R B R'", "14"},
    {"oll_32", "y' R' F R F' U' r U' r' U r U r'", "6"},
    {"oll_33", "R U R' U' R' F R F'", "116"},
    {"oll_33", "y2 L' U' L U L F' L' F", "5"},
    {"oll_33", "y2 r' F' r U r U' r' F", "3"},
    {"oll_33", "R U R' F' U' F R U' R'", "2"},
    {"oll_34", "f R f' U' r' U' R U M'", "80"},
    {"oll_34", "y R U R2 U' R' F R U R U' F'", "55"},
    {"oll_34", "y' F R U R' U' R' F' r U R U' r'", "27"},
    {"oll_34", "y R U R' U' B' R' F R F' B", "18"},
    {"oll_35", "R U2 R2 F R F' R U2 R'", "56"},
    {"oll_35", "f R U R' U' f' R U R' U R U2 R'", "6"},
    {"oll_35", "y L' U2 L2 F' L' F L' U2 L", "2"},
    {"oll_36", "R U R2 F' U' F U R2 U2 R'", "58"},
    {"oll_36", "y L' U' L U' L' U L U L F' L' F", "53"},
    {"oll_36", "y R U R' F' R U R' U' R' F R U' R' F R F'", "33"},
    {"oll_36", "y R' F' U' F2 U R U' R' F' R", "16"},
    {"oll_37", "F R' F' R U R U' R'", "77"},
    {"oll_37", "F R U' R' U' R U R' F'", "72"},
    {"oll_37", "y F' r U r' U' r' F r", "8"},
    {"oll_38", "R U R' U R U' R' U' R' F R F'", "91"},
    {"oll_38", "y F R U' R' S U' R U R' f'", "7"},
    {"oll_38", "r U R' U' r' F R U R U' R' F'", "2"},
    {"oll_38", "y2 L U L' U L U' L' U' L' B L B'", "2"},
    {"oll_39", "f' r U r' U' r' F r S", "46"},
    {"oll_39", "R U R' F' U' F U R U2 R'", "42"},
    {"oll_39", "y2 L F' L' U' L U F U' L'", "32"},
    {"oll_39", "f' L F L' U' L' U L S", "17"},
    {"oll_40", "R' F R U R' U' F' U R", "68"},
    {"oll_40", "y2 f R' F' R U R U' R' S'", "38"},
    {"oll_40", "y2 L' U' L F U F' U' L' U2 L", "1"},
    {"oll_41", "R U R' U R U2 R' F R U R' U' F'", "54"},
    {"oll_41", "F U R2 D R' U' R D' R2 F'", "21"},
    {"oll_41", "y S U' R' F' U' F U R S'", "12"},
    {"oll_41", "y2 M U' F' L' U' L U F M'", "10"},
    {"oll_42", "R' U' R U' R' U2 R F R U R' U' F'", "41"},
    {"oll_42", "y F S' R U R' U' F' U S", "26"},
    {"oll_42", "y R' F R F' R' F R F' R U R' U' R U R'", "23"},
    {"oll_43", "R' U' F' U F R", "62"},
    {"oll_43", "y F' U' L' U L F", "26"},
    {"oll_43", "y' f' L' U' L U f", "24"},
    {"oll_43", "y' B' U' R' U R B", "7"},
    {"oll_44", "f R U R' U' f'", "75"},
    {"oll_44", "y2 F U R U' R' F'", "68"},
    {"oll_44", "y R U B U' B' R'", "6"},
    {"oll_44", "y' L U F U' F' L'", "2"},
    {"oll_45", "F R U R' U' F'", "104"},
    {"oll_45", "y R' F' U' F U R", "17"},
    {"oll_45", "y2 f U R U' R' f'", "5"},
    {"oll_45", "y2 F' L' U' L U F", "4"},
    {"oll_46", "R' U' R' F R F' U R", "76"},
    {"oll_46", "R' F' U' F R U' R' U2 R", "6"},
    {"oll_46", "y F R U R' U' F' U' R U R' U R U2 R'", "3"},
    {"oll_46", "l' U2 L2 F' L' F U L' U l", "3"},
    {"oll_47", "F' L' U' L U L' U' L U F", "38"},
    {"oll_47", "R' U' R' F R F' R' F R F' U R", "28"},
    {"oll_47", "y' R' F' U' F U F' U' F U R", "9"},
    {"oll_48", "F R U R' U' R U R' U' F'", "69"},
    {"oll_48", "y2 f U R U' R' U R U' R' f'", "8"},
    {"oll_48", "R U2 R' U' R U R' U2 R' F R F'", "3"},
    {"oll_48", "F R' F' U2 R U R' U R2 U2 R'", "1"},
    {"oll_49", "r U' r2 U r2 U r2 U' r", "59"},
    {"oll_49", "y2 l U' l2 U l2 U l2 U' l", "14"},
    {"oll_49", "y2 R B' R2 F R2 B R2 F' R", "8"},
    {"oll_49", "R' F R' F' R2 U2 B' R B R'", "4"},
    {"oll_50", "r' U r2 U' r2 U' r2 U r'", "51"},
    {"oll_50", "y2 R' F R2 B' R2 F' R2 B R'", "11"},
    {"oll_50", "y' R U2 R' U' R U' R' F R U R' U' F'", "11"},
    {"oll_50", "y2 l' U l2 U' l2 U' l2 U l'", "11"},
    {"oll_51", "F U R U' R' U R U' R' F'", "64"},
    {"oll_51", "y2 f R U R' U' R U R' U' f'", "53"},
    {"oll_51", "y R' U' R' F R F' R U' R' U2 R", "5"},
    {"oll_51", "y' r' F' U' F U F' U' F U r", "3"},
    {"oll_52", "R' F' U' F U' R U R' U R", "56"},
    {"oll_52", "y2 R U R' U R U' B U' B' R'", "44"},
    {"oll_52", "y2 R U R' U R d' R U' R' F'", "16"},
    {"oll_52", "y2 R U R' U R U' y R U' R' F'", "12"},
    {"oll_53", "r' U' R U' R' U R U' R' U2 r", "33"},
    {"oll_53", "y2 l' U' L U' L' U L U' L' U2 l", "25"},
    {"oll_53", "y r' U2 R U R' U' R U R' U r", "24"},
    {"oll_53", "y' l' U2 L U L' U' L U L' U l", "13"},
    {"oll_54", "r U R' U R U' R' U R U2 r'", "45"},
    {"oll_54", "y' r U2 R' U' R U R' U' R U' r'", "26"},
    {"oll_54", "y' r U r' R U R' U' R U R' U' r U' r'", "4"},
    {"oll_54", "y2 l U L' U L U' L' U L U2 l'", "3"},
    {"oll_55", "R' F U R U' R2 F' R2 U R' U' R", "52"},
    {"oll_55", "y R U2 R2 U' R U' R' U2 F R F'", "34"},
    {"oll_55", "R' F R U R U' R2 F' R2 U' R' U R U R'", "34"},
    {"oll_55", "y r U2 R2 F R F' U2 r' F R F'", "19"},
    {"oll_56", "r U r' U R U' R' U R U' R' r U' r'", "33"},
    {"oll_56", "r U r' U R U' R' M' U R U2 r'", "31"},
    {"oll_56", "F R U R' U' R F' r U R' U' r'", "19"},
    {"oll_56", "r' U' r U' R' U R U' R' U R r' U r", "17"},
    {"oll_57", "R U R' U' M' U R U' r'", "96"},
    {"oll_57", "y R U' R' S' R U R' S", "12"},
    {"oll_57", "y R U R' S' R U' R' S", "8"},
    {"oll_57", "R U R' U' R' r U R U' r'", "7"},
  };

  private static final Map<String, AlgorithmList> LISTS = new HashMap<String, AlgorithmList>();

  private LastLayerCaseAlgorithms() {
  }

  /**
   * The table's rows for a case, one per spelling and in the table's order, or an empty list for a
   * case with no algorithms. This is what the case's picture is drawn from, and which spelling comes
   * first decides which way round the layer is drawn. Anything showing a solver a list of algorithms
   * wants {@link #listed} instead.
   */
  public static List<Algorithm> forCase(String caseCode) {
    List<Algorithm> rows = new ArrayList<Algorithm>();
    for (String[] row : tableOf(caseCode)) {
      if (row[0].equals(caseCode)) {
        rows.add(new Algorithm(row[1], 0, false));
      }
    }
    return Collections.unmodifiableList(rows);
  }

  /** What to show a solver for a case: the spellings it is listed with, most voted first. */
  public static List<Algorithm> listed(String caseCode) {
    AlgorithmList list = listOf(caseCode);
    List<Algorithm> listed = new ArrayList<Algorithm>();
    for (AlgorithmList.Row row : list.listed()) {
      listed.add(new Algorithm(row.getMoves(), row.getShare(),
          listed.isEmpty() && list.leadIsClear()));
    }
    return Collections.unmodifiableList(listed);
  }

  /** A case's algorithms listed one per algorithm: see {@link AlgorithmList#byAlgorithm}. */
  static List<Algorithm> byAlgorithm(String caseCode) {
    List<Algorithm> listed = new ArrayList<Algorithm>();
    for (AlgorithmList.Row row : listOf(caseCode).byAlgorithm()) {
      listed.add(new Algorithm(row.getMoves(), row.getAlgorithmShare(), false));
    }
    return Collections.unmodifiableList(listed);
  }

  /** A case's spellings left off its sheet, most voted first. */
  public static List<Algorithm> unshown(String caseCode) {
    List<Algorithm> unshown = new ArrayList<Algorithm>();
    for (AlgorithmList.Row row : listOf(caseCode).unshown()) {
      unshown.add(new Algorithm(row.getMoves(), row.getShare(), false));
    }
    return Collections.unmodifiableList(unshown);
  }

  /**
   * Every algorithm of a case, one row per algorithm however many ways the table spells it, as its
   * most voted spelling writes it and with the share all its spellings hold, most held first.
   */
  public static List<Algorithm> folded(String caseCode) {
    List<Algorithm> folded = new ArrayList<Algorithm>();
    for (AlgorithmList.Row row : listOf(caseCode).folded()) {
      folded.add(new Algorithm(row.getMoves(), row.getAlgorithmShare(), false));
    }
    return Collections.unmodifiableList(folded);
  }

  /** Every case of the family the case is in ({@code oll_}, {@code pll_}, {@code cmll_}), itself included. */
  public static List<String> casesLike(String caseCode) {
    List<String> cases = new ArrayList<String>();
    int cut = caseCode == null ? -1 : caseCode.indexOf('_');
    if (cut < 0) {
      return cases;
    }
    String family = caseCode.substring(0, cut + 1);
    for (String[] row : tableOf(caseCode)) {
      if (row[0].startsWith(family) && !cases.contains(row[0])) {
        cases.add(row[0]);
      }
    }
    return cases;
  }

  /**
   * Which algorithm an execution was, listed or not, or null for one that is none of the case's.
   *
   * <p>Compared as {@link AlgorithmForm}s rather than as text, against every grip and its mirror. A
   * solver holds the cube where their hands want it, turns the layer to read it, and leaves it
   * wherever the next case wants it, so an execution equals the table's spelling almost never and
   * is the same turning constantly.
   *
   * @param executedMoves the moves that were turned, in the solver's own frame
   */
  public static Algorithm matching(String caseCode, String executedMoves) {
    if (caseCode == null || executedMoves == null) {
      return null;
    }
    AlgorithmList.Row row = listOf(caseCode).matching(executedMoves);
    return row == null ? null : new Algorithm(row.getMoves(), row.getShare(), false);
  }

  /** @see AlgorithmList#keptWide */
  static boolean keptWide(String caseCode, String moves) {
    return listOf(caseCode).keptWide(moves);
  }

  /** Whether an execution is off the case's list, and how long it is: see {@link AlgorithmList}. */
  public static AlgorithmExecution read(String caseCode, String executedMoves) {
    if (caseCode == null) {
      return new AlgorithmExecution(false, 0, 0);
    }
    return listOf(caseCode).read(executedMoves);
  }

  private static AlgorithmList listOf(String caseCode) {
    synchronized (LISTS) {
      AlgorithmList list = LISTS.get(caseCode);
      if (list == null) {
        List<String[]> rows = new ArrayList<String[]>();
        for (String[] row : tableOf(caseCode)) {
          if (row[0].equals(caseCode)) {
            rows.add(new String[] {row[1], row[2], ""});
          }
        }
        list = new AlgorithmList(rows, drawn(caseCode));
        LISTS.put(caseCode, list);
      }
      return list;
    }
  }

  /** A CMLL's rows are a table of their own, read by the same rules. */
  private static String[][] tableOf(String caseCode) {
    return caseCode != null && caseCode.startsWith(CmllCases.PREFIX)
        ? CmllCaseAlgorithms.ALGORITHMS : ALGORITHMS;
  }

  private static AlgorithmForm.Drawn drawn(final String caseCode) {
    return new AlgorithmForm.Drawn() {
      @Override
      public boolean solves(String moves) {
        return LastLayerCaseAlgorithms.solves(caseCode, moves);
      }
    };
  }

  /**
   * An execution with what is not the algorithm taken off it: the turn that squared the case up to
   * be read, whatever the last algorithm left over on the front, the one the next case wants on the
   * back, and a regrip turned and turned again in the middle.
   *
   * <p>Only for an execution no algorithm of the case matches. One that does is shown as the row it
   * matched, which is already spelled the way the case is drawn.
   *
   * <p><b>One frame first.</b> A rotation inside a recorded execution is nearly always the gyro
   * frame flickering, not a regrip, so the execution is first written from one frame as
   * {@link #inOneFrame} writes it: rotations and fake wides gone, the gyro's slices kept (or none
   * kept, where one would sit beside an unmarked pair of its own axis). Of the four grips that leave
   * the case on top, it takes the one turning most on R, L and U, so a solver's Sune is not handed
   * back written on B however long the flicker lasted.
   *
   * <p><b>Then as held.</b> Where no frame writes it, {@link AlgorithmForm#asHeld} keeps the letters
   * after a rotation the solver did not take back, then the plain fold is tried. Every reading is
   * held to still solving the case, and an execution none can tidy is handed straight back.
   */
  public static String tidied(String caseCode, String moves) {
    if (moves == null) {
      return null;
    }
    String sliced = asOneFrame(caseCode, moves, true);
    String oneFrame = asOneFrame(caseCode, moves, false);
    // a slice earns its place by standing for two faces, not by rewriting a fumble around it
    if (sliced != null && (oneFrame == null || turnsIn(sliced) <= turnsIn(oneFrame))) {
      oneFrame = sliced;
    }
    if (oneFrame != null) {
      return oneFrame;
    }
    String held;
    String tidy;
    try {
      held = AlgorithmForm.written(AlgorithmForm.withoutAlignment(
          AlgorithmForm.asHeld(AlgorithmForm.withoutOpeningGrip(moves))));
      tidy = AlgorithmForm.written(
          AlgorithmForm.withoutAlignment(AlgorithmForm.of(AlgorithmForm.withoutOpeningGrip(moves))));
    } catch (RuntimeException e) {
      return moves; // notation nothing can read is left the way the solver wrote it
    }
    if (solves(caseCode, held)) {
      return held;
    }
    return solves(caseCode, tidy) ? tidy : moves;
  }

  /**
   * An execution no algorithm of the case matches, written from one frame for the solve breakdown:
   * a rotation in front where that frame is not the one the recording starts in, one at the end
   * where it does not end in the recording's, and every move in between lettered from it. Null for
   * an execution that matches an algorithm ({@link #asListedExecution} spells those) or that this
   * cannot write.
   *
   * <p><b>Why one frame.</b> The gyro frame can flicker between two grips through a whole algorithm,
   * so a recording reads {@code y' L2 x' B' L x L S ...} where the solver turned
   * {@code R2 U' R2 S R2 S' U R2}. Rotations inside an execution are taken as that flicker and
   * dropped, and a wide as the face it turned, since nothing tells a real one from a flicker's off
   * the list. A slice is kept: the tracker writes one only where the gyro saw the cube turn at a fast
   * opposite pair. The frame is the one, of those that leave the case on top, keeping most of the
   * recording's letters. Each recorded turn stays one move, so the row's count is unchanged.
   *
   * @param moves one execution as recorded, rotations included
   */
  public static String inOneFrame(String caseCode, String moves) {
    if (caseCode == null || moves == null || moves.trim().isEmpty()
        || matching(caseCode, moves) != null) {
      return null;
    }
    try {
      String standing = standingFor(caseCode, moves, true);
      if (standing == null) {
        return null;
      }
      String spelled = join(standing,
          AlgorithmForm.written(AlgorithmForm.inOneFrame(moves, standing, true)));
      if (!AlgorithmForm.of(spelled).equals(AlgorithmForm.of(moves))) {
        return null;
      }
      String written = shortRotations(closed(spelled, AlgorithmForm.frameAfter(moves)));
      // like asListedExecution: only a recording the frame flickered through, never more rotations
      return flickered(moves) && rotationsIn(written) <= rotationsIn(moves) ? written : null;
    } catch (RuntimeException e) {
      return null;
    }
  }

  /** The case sheet's {@link #inOneFrame}: no rotations, same letters joined, alignment off. */
  private static String asOneFrame(String caseCode, String moves, boolean keepSlices) {
    try {
      String standing = standingFor(caseCode, moves, keepSlices);
      if (standing == null) {
        return null;
      }
      List<String> turns = sheetTurns(AlgorithmForm.inOneFrame(moves, standing, keepSlices));
      if (keepSlices && halfSliced(turns)) {
        return null; // S beside an unmarked F' B reads worse than faces throughout
      }
      String shown = AlgorithmForm.written(turns);
      return sameTurning(caseCode, shown, moves) ? shown : null;
    } catch (RuntimeException e) {
      return null;
    }
  }

  /** Of the standings that solve the case, most turns on R, L and U, then most letters kept. */
  private static String standingFor(String caseCode, String moves, boolean keepSlices) {
    List<String> recorded = new ArrayList<String>();
    for (String token : moves.trim().split("\\s+")) {
      if (!token.isEmpty() && !isRotation(token)) {
        recorded.add(token);
      }
    }
    String best = null;
    int most = -1;
    for (String standing : STANDINGS) {
      List<String> turns = AlgorithmForm.inOneFrame(moves, standing, keepSlices);
      List<String> shown = sheetTurns(turns);
      if (!solves(caseCode, AlgorithmForm.written(shown))) {
        continue;
      }
      int score = 0;
      for (int i = 0; i < shown.size(); i++) {
        boolean paired = i > 0 && across(shown.get(i - 1), shown.get(i))
            || i + 1 < shown.size() && across(shown.get(i), shown.get(i + 1));
        score += !paired && "RLU".indexOf(shown.get(i).charAt(0)) >= 0 ? 1000 : 0;
      }
      for (int i = 0; i < Math.min(turns.size(), recorded.size()); i++) {
        score += turns.get(i).equals(recorded.get(i)) ? 1 : 0;
      }
      if (score > most) {
        best = standing;
        most = score;
      }
    }
    return best;
  }

  /** Whether a rotation or a wide sits between the first turn and the last. */
  private static boolean flickered(String moves) {
    String[] tokens = AlgorithmForm.withoutOpeningGrip(moves).split("\\s+");
    for (int i = 0; i < tokens.length; i++) {
      char letter = tokens[i].isEmpty() ? ' ' : tokens[i].charAt(0);
      boolean wide = "rludfb".indexOf(letter) >= 0 || tokens[i].indexOf('w') > 0;
      if (isRotation(tokens[i]) && i < tokens.length - 1 || wide) {
        return true;
      }
    }
    return false;
  }

  private static int turnsIn(String moves) {
    return moves.trim().split("\\s+").length - rotationsIn(moves);
  }

  /** Whether two turns are of opposite faces: a slice the gyro did not mark, or two faces turned apart. */
  private static boolean across(String one, String two) {
    String pairs = "RLUDFB";
    int a = pairs.indexOf(one.charAt(0));
    int b = pairs.indexOf(two.charAt(0));
    return a >= 0 && b >= 0 && a / 2 == b / 2 && a != b;
  }

  /** Whether a slice is kept next to two opposite faces turned on its own axis. */
  private static boolean halfSliced(List<String> turns) {
    String[] faces = {"RL", "UD", "FB"};
    boolean[] sliced = new boolean[3];
    for (String turn : turns) {
      int slice = "MES".indexOf(turn.charAt(0));
      if (slice >= 0) {
        sliced[slice] = true;
      }
    }
    for (int i = 1; i < turns.size(); i++) {
      char one = turns.get(i - 1).charAt(0);
      char two = turns.get(i).charAt(0);
      for (int axis = 0; axis < 3; axis++) {
        if (sliced[axis] && one != two
            && faces[axis].indexOf(one) >= 0 && faces[axis].indexOf(two) >= 0) {
          return true;
        }
      }
    }
    return false;
  }

  private static List<String> sheetTurns(List<String> turns) {
    List<String> joined = AlgorithmForm.sameLettersJoined(turns);
    int from = 0;
    int to = joined.size();
    while (from < to && joined.get(from).charAt(0) == 'U') {
      from++;
    }
    while (to > from && joined.get(to - 1).charAt(0) == 'U') {
      to--;
    }
    return joined.subList(from, to);
  }

  /** The 24 ways to stand the cube, each spelled the shortest way, standing still first. */
  private static final List<String> STANDINGS = standings();
  private static final String[] ALIGNMENTS = {"", "U", "U'", "U2"};

  /** {@link #asListedExecution(String, String, String)} with no usual spelling known. */
  public static String asListedExecution(String caseCode, String moves) {
    return asListedExecution(caseCode, moves, null);
  }

  /**
   * An execution written as the spelling of the algorithm it turned, where that spelling needs
   * fewer rotations inside the algorithm than the recording (then fewer in all): the turn of the
   * cube before it and the alignment on either side kept, an overshot one as recorded. Null where the recording already reads as well, and for a mirror, a fumble or
   * anything else that is not exactly one of the case's algorithms.
   *
   * <p>For the solve breakdown. A recorded execution names each move in the frame the gyro read for
   * it, and that frame can flicker between two grips inside a fast algorithm, so a clean T perm comes
   * out as {@code R' x U R x'}. Its turns are the algorithm's all the same, so it is spelled as the
   * algorithm, stood the way the turns say. An execution with no flicker in it is never respelled,
   * so a solver's own way of turning a listed algorithm ({@code F U R U' R' F'} for
   * {@code f R U R' U' f'}) keeps its letters. It ends in the frame the recording ended in, a
   * rotation added where they differ, so the letters after it keep their meaning.
   *
   * <p><b>Which spelling.</b> The one {@link #matching} reads where a kept wide or slice sits at
   * the same turn in it. Otherwise the recording says nothing about the spelling, since the gyro's
   * frame can swallow a wide or make one, so it is written as the solver's usual spelling of that
   * algorithm, where one is known: the case sheet's "the one you use", so the two agree.
   *
   * @param moves one algorithm's moves as recorded, rotations included
   * @param usual the spelling the solver usually turns the case in, or null for none known
   */
  public static String asListedExecution(String caseCode, String moves, String usual) {
    if (caseCode == null || moves == null || moves.trim().isEmpty()) {
      return null;
    }
    // Each standing's view of the moves; the one equal to a spelling is that spelling stood there.
    Map<List<String>, String> stood = new LinkedHashMap<List<String>, String>();
    char[] ends;
    try {
      for (String standing : STANDINGS) {
        List<String> seen = AlgorithmForm.of(join(standing, moves));
        if (!stood.containsKey(seen)) {
          stood.put(seen, standing);
        }
      }
      ends = AlgorithmForm.frameAfter(moves);
    } catch (RuntimeException e) {
      return null; // notation nothing can read is left the way it was recorded
    }
    Algorithm read = matching(caseCode, moves);
    if (read == null) {
      return null;
    }
    String spelling = read.getMoves();
    if (usual != null && !keptWide(caseCode, moves)
        && sameTurning(caseCode, usual, spelling)) {
      spelling = usual;
    }
    String best = null;
    int fewest = flicker(moves);
    for (String before : alignments(moves, true)) {
      for (String after : alignments(moves, false)) {
        String spelled = join(before, join(spelling, after));
        String standing = stood.get(AlgorithmForm.of(spelled));
        if (standing == null) {
          continue;
        }
        String written = shortRotations(alignedFirst(
            shortRotations(closed(join(inverse(standing), spelled), ends))));
        if (flicker(written) < fewest) {
          best = written;
          fewest = flicker(written);
        }
      }
    }
    return best;
  }

  /** {@code y' U2 y R} as {@code U2 R}: a U turn between two y runs goes before them, y keeping U. */
  private static String alignedFirst(String moves) {
    List<String> tokens = new ArrayList<String>(Arrays.asList(moves.trim().split("\\s+")));
    int i = 0;
    while (i < tokens.size() && !tokens.get(i).startsWith("U")) {
      i++;
    }
    int from = i;
    while (from > 0 && tokens.get(from - 1).startsWith("y")) {
      from--;
    }
    int to = i;
    while (to < tokens.size() && tokens.get(to).startsWith("U")) {
      to++;
    }
    if (from == i || to >= tokens.size() || !tokens.get(to).startsWith("y")) {
      return moves;
    }
    List<String> turns = new ArrayList<String>(tokens.subList(i, to));
    tokens.subList(i, to).clear();
    tokens.addAll(from, turns);
    return String.join(" ", tokens);
  }

  /** The recording's own run of U turns at that end (an overshot AUF too), then the four. */
  private static List<String> alignments(String moves, boolean leading) {
    List<String> tokens = Arrays.asList(moves.trim().split("\\s+"));
    int from = leading ? 0 : tokens.size();
    int to = from;
    if (leading) {
      while (to < tokens.size() && tokens.get(to).charAt(0) == 'U') {
        to++;
      }
    } else {
      while (from > 0 && tokens.get(from - 1).charAt(0) == 'U') {
        from--;
      }
    }
    List<String> alignments = new ArrayList<String>();
    alignments.add(String.join(" ", tokens.subList(from, to))); // first, so it wins a tie
    for (String alignment : ALIGNMENTS) {
      if (!alignments.contains(alignment)) {
        alignments.add(alignment);
      }
    }
    return alignments;
  }

  /** Rotations between the first and last turn off the layer weigh most; the grip and close after. */
  private static int flicker(String moves) {
    String[] tokens = moves.trim().split("\\s+");
    int first = -1;
    int last = -1;
    for (int i = 0; i < tokens.length; i++) {
      if (!isRotation(tokens[i]) && tokens[i].charAt(0) != 'U') {
        first = first < 0 ? i : first;
        last = i;
      }
    }
    int inside = 0;
    for (int i = first + 1; i < last; i++) {
      inside += isRotation(tokens[i]) ? 1 : 0;
    }
    return inside * 100 + rotationsIn(moves);
  }

  private static int rotationsIn(String moves) {
    int rotations = 0;
    for (String token : moves.trim().split("\\s+")) {
      rotations +=isRotation(token) ? 1 : 0;
    }
    return rotations;
  }

  private static boolean isRotation(String token) {
    return !token.isEmpty() && "xyz".indexOf(token.charAt(0)) >= 0;
  }

  /** Every run of rotations written the shortest way it can be, or dropped where it turns nothing. */
  private static String shortRotations(String moves) {
    StringBuilder written = new StringBuilder();
    StringBuilder run = new StringBuilder();
    for (String token : (moves.trim() + " .").split("\\s+")) {
      if (isRotation(token)) {
        run.append(run.length() == 0 ? "" : " ").append(token);
        continue;
      }
      if (run.length() > 0) {
        String shortest = shortest(AlgorithmForm.frameAfter(run.toString()));
        written.append(written.length() == 0 || shortest.isEmpty() ? "" : " ").append(shortest);
        run.setLength(0);
      }
      if (!".".equals(token)) {
        written.append(written.length() == 0 ? "" : " ").append(token);
      }
    }
    return written.toString();
  }

  private static String shortest(char[] frame) {
    for (String standing : STANDINGS) {
      if (Arrays.equals(AlgorithmForm.frameAfter(standing), frame)) {
        return standing;
      }
    }
    throw new IllegalStateException("one of the 24 is every frame");
  }

  private static List<String> standings() {
    List<String> standings = new ArrayList<String>();
    List<char[]> frames = new ArrayList<char[]>();
    for (int tokens = 0; tokens <= 2; tokens++) {
      for (String tilt : new String[] {"", "x", "x'", "x2", "z", "z'"}) {
        for (String spin : new String[] {"", "y", "y'", "y2"}) {
          String standing = join(tilt, spin);
          int count = standing.isEmpty() ? 0 : standing.split(" ").length;
          char[] frame = AlgorithmForm.frameAfter(standing);
          if (count == tokens && !holds(frames, frame)) {
            standings.add(standing);
            frames.add(frame);
          }
        }
      }
    }
    return Collections.unmodifiableList(standings);
  }

  /** The spelling with the rotation that leaves it in {@code ends}, where it does not already. */
  private static String closed(String spelled, char[] ends) {
    for (String standing : STANDINGS) {
      if (Arrays.equals(AlgorithmForm.frameAfter(join(spelled, standing)), ends)) {
        return join(spelled, standing);
      }
    }
    return spelled; // unreachable: one of the 24 is every frame
  }

  private static boolean holds(List<char[]> frames, char[] frame) {
    for (char[] one : frames) {
      if (Arrays.equals(one, frame)) {
        return true;
      }
    }
    return false;
  }

  /** The rotations that take a standing back. */
  private static String inverse(String standing) {
    StringBuilder back = new StringBuilder();
    String[] tokens = standing.isEmpty() ? new String[0] : standing.split(" ");
    for (int i = tokens.length - 1; i >= 0; i--) {
      String token = tokens[i];
      String undone = token.endsWith("'") ? token.substring(0, token.length() - 1)
          : token.endsWith("2") ? token : token + "'";
      back.append(back.length() == 0 ? "" : " ").append(undone);
    }
    return back.toString();
  }

  private static String join(String first, String second) {
    String rest = second.trim();
    return first.isEmpty() ? rest : rest.isEmpty() ? first : first + " " + rest;
  }

  /**
   * Whether two spellings are the same algorithm turned, which comparing their text cannot say.
   *
   * <p>A solver's pick and an algorithm of their own are kept as the text they were, so a pick
   * spelled unlike its row would lose its star against a test that compares strings.
   */
  public static boolean sameTurning(String caseCode, String moves, String other) {
    if (moves == null || other == null) {
      return false;
    }
    if (moves.equals(other)) {
      return true;
    }
    String key = keyAsDrawn(caseCode, moves);
    return key != null && key.equals(keyAsDrawn(caseCode, other));
  }

  /**
   * One string naming what an execution turned, from the frame its case is drawn in: see
   * {@link AlgorithmForm#keyAsDrawn}. Four of the 24 grips draw a last layer case, the four that
   * differ only by which way the layer faces.
   */
  public static String keyAsDrawn(String caseCode, String moves) {
    return KeyCache.keyAsDrawn(caseCode, moves, drawn(caseCode));
  }

  /**
   * Whether an algorithm solves a case, which is the only thing that makes one worth keeping. Asked
   * of the table by its test, and of anything a user types in before it is stored against a case.
   *
   * <p>An OLL is solved when the layer is one colour and a PLL when the cube is: that is all each
   * claims to do, and holding an OLL algorithm to a solved cube would reject every correct one but
   * the particular one the case was scrambled with. Either has to leave the first two layers solved,
   * and a PLL the layer oriented.
   */
  public static boolean solves(String caseCode, String algorithm) {
    if (caseCode == null || algorithm == null || algorithm.trim().isEmpty()) {
      return false;
    }
    if (caseCode.startsWith(CmllCases.PREFIX)) {
      return CmllCases.solves(caseCode, algorithm); // corners against the blocks, slice left free
    }
    try {
      String state = Notation.caseState(algorithm);
      boolean oll = caseCode.startsWith("oll_");
      // The keys read only the layer: F2L kept, and a PLL's orientation, are checked here.
      if (!AlgorithmTrack.resting(state, Cubies.D, !oll)) {
        return false;
      }
      String name = oll ? LastLayerCases.orientation(state, Cubies.D)
          : LastLayerCases.permutation(state, Cubies.D);
      return name != null && caseCode.endsWith("_" + name);
    } catch (RuntimeException e) {
      return false; // unreadable notation, or a sequence that does not put the cube back down
    }
  }

  /** Every case there are algorithms for, in the order the table holds them. */
  static List<String[]> rows() {
    List<String[]> rows = new ArrayList<String[]>();
    for (String[] row : ALGORITHMS) {
      rows.add(row);
    }
    return rows;
  }

  /** One algorithm for a case, with how much of the case's vote it holds. */
  public static final class Algorithm {

    private final String moves;
    private final int share;
    private final boolean recommended;

    Algorithm(String moves, int share, boolean recommended) {
      this.moves = moves;
      this.share = share;
      this.recommended = recommended;
    }

    public String getMoves() {
      return moves;
    }

    /**
     * How many of the case's votes this spelling holds, in percent; from {@link #folded}, the
     * algorithm's, all its spellings together.
     */
    public int getShare() {
      return share;
    }

    /**
     * The one to learn first, said out loud only when the vote is not close. Everything here is in
     * most-used order whether or not anything carries this.
     */
    public boolean isRecommended() {
      return recommended;
    }
  }
}
