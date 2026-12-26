package com.cube.nanotimer.smartcube.step;

/** SpeedCubeDB, 2026-11-22. Exact spellings in each slot's own grip, without pooling votes. */
final class SlotVotes {
  // Case, slot, first drillable votes, best other spelling, best rotating spelling,
  // then up to three distinct rotationless solutions in descending vote order.
  static void load(java.util.Map<String, F2LSlotAlgorithms.Votes> table) {
    table.put("1fr", new F2LSlotAlgorithms.Votes(143, 47, 16,
        "U R U' R'", "R' F R F'", "M' U R U' r'"));
    table.put("2fr", new F2LSlotAlgorithms.Votes(63, 27, 27,
        "F R' F' R", "U' F' U F", "r U R' U' M"));
    table.put("3fr", new F2LSlotAlgorithms.Votes(49, 29, 29,
        "F' U' F", "S U R U' R' S'", "U' R' F R U R U' R2 F' R"));
    table.put("4fr", new F2LSlotAlgorithms.Votes(61, 7, 7,
        "R U R'", "S' R U R' S"));
    table.put("5fr", new F2LSlotAlgorithms.Votes(72, 20, 3,
        "U' R U R' U2 R U' R'", "F2 L' U' L U F2", "U' R U R' U' R U2 R'"));
    table.put("6fr", new F2LSlotAlgorithms.Votes(52, 26, 26,
        "U' r U' R' U R U r'", "d R' U' R U2 R' U R", "U F' U' F U' F R' F' R"));
    table.put("7fr", new F2LSlotAlgorithms.Votes(37, 29, 1,
        "U' R U2 R' U' R U2 R'", "M' U' M U2 r U' r'", "U' R U2 R' U2 R U' R'"));
    table.put("8fr", new F2LSlotAlgorithms.Votes(40, 34, 12,
        "r' U2 R2 U R2 U r", "d R' U2 R U R' U2 R", "F' U' L' U2 L U' F"));
    table.put("9fr", new F2LSlotAlgorithms.Votes(40, 18, 7,
        "U' R U' R' U F' U' F", "F R U R' U' F' R U' R'", "d R' U' R U' R' U' R"));
    table.put("10fr", new F2LSlotAlgorithms.Votes(40, 16, 2,
        "U' R U R' U R U R'", "U2 R U' R' U' R U R'", "d R' U R d' R U R'"));
    table.put("11fr", new F2LSlotAlgorithms.Votes(44, 39, 39,
        "U' R U2 R' U F' U' F", "F' U L' U2 L U2 F", "R U2 R' U' r U' r' U2 r U r'"));
    table.put("12fr", new F2LSlotAlgorithms.Votes(37, 28, 3,
        "R U' R' U R U' R' U2 R U' R'", "R' U2 R2 U R2 U R", "U F' U2 F U' R U R'"));
    table.put("13fr", new F2LSlotAlgorithms.Votes(17, 41, 41,
        "M' U' R U R' U2 R U' r'", "d R' U R U' R' U' R", "R U' R' U R' F R F' R U' R'"));
    table.put("14fr", new F2LSlotAlgorithms.Votes(47, 4, 0,
        "U' R U' R' U R U R'", "R U2 R' U2 R U R' U2 R U' R'", "U' R2 D R' U R D' R2"));
    table.put("15fr", new F2LSlotAlgorithms.Votes(41, 39, 6,
        "M U r U' r' U' M'", "R U R' U2 R U' R' U R U' R'", "R' D' R U' R' D R U R U' R'"));
    table.put("16fr", new F2LSlotAlgorithms.Votes(35, 12, 12,
        "R U' R' U2 F' U' F", "U M' U R U' r' U' R U R'", "U F U R U' R' F' R U R'"));
    table.put("17fr", new F2LSlotAlgorithms.Votes(44, 2, 2,
        "R U2 R' U' R U R'", "R U R' U' R U2 R' U2 R U R'"));
    table.put("18fr", new F2LSlotAlgorithms.Votes(10, 27, 27,
        "F' U2 F U F' U' F", "R' F R F' R U' R' U R U' R'", "R U R' U' R U R' U' F R' F' R"));
    table.put("19fr", new F2LSlotAlgorithms.Votes(37, 3, 1,
        "U R U2 R' U R U' R'", "U R U2 R2 F R F'", "R U' R' U R U' R' U R U R'"));
    table.put("20fr", new F2LSlotAlgorithms.Votes(21, 32, 32,
        "U' R U' R2 F R F' R U' R'", "U' F' U2 F U' F' U F", "U' R U' R' F' U2 F R U R'"));
    table.put("21fr", new F2LSlotAlgorithms.Votes(27, 16, 2,
        "U2 R U R' U R U' R'", "R U' R' U2 R U R'", "R B U2 B' R'"));
    table.put("22fr", new F2LSlotAlgorithms.Votes(30, 22, 17,
        "r U' r' U2 r U r'", "F' L' U2 L F", "U2 R U R' F' U' F"));
    table.put("23fr", new F2LSlotAlgorithms.Votes(33, 17, 1,
        "U R U' R' U' R U' R' U R U' R'", "R U R' U2 R U R' U' R U R'", "U2 R2 U2 R' U' R U' R2"));
    table.put("24fr", new F2LSlotAlgorithms.Votes(37, 7, 6,
        "F U R U' R' F' R U' R'", "U' R U R2 F R F' R U' R'", "U F' L' U L F R U R'"));
    table.put("25fr", new F2LSlotAlgorithms.Votes(35, 14, 2,
        "U' R' F R F' R U R'", "R' F' R U R U' R' F", "U' F' U F U R U' R'"));
    table.put("26fr", new F2LSlotAlgorithms.Votes(24, 13, 6,
        "U R U' R' F R' F' R", "R S' R' U R S R'", "U R U' R' U' F' U F"));
    table.put("27fr", new F2LSlotAlgorithms.Votes(33, 3, 1,
        "R U' R' U R U' R'", "F' U' F U2 R U' R'", "R U' R2 F R F'"));
    table.put("28fr", new F2LSlotAlgorithms.Votes(24, 12, 12,
        "R U R' U' F R' F' R", "F' U F U' F' U F", "R U2 R' d R' U R"));
    table.put("29fr", new F2LSlotAlgorithms.Votes(22, 16, 16,
        "R' F R F' U R U' R'", "R' F R F' R' F R F'", "U R' F R F2 U' F"));
    table.put("30fr", new F2LSlotAlgorithms.Votes(34, 2, 0,
        "R U R' U' R U R'", "U' R U2 R' U2 R U R'", "U' F R' F' R2 U R'"));
    table.put("31fr", new F2LSlotAlgorithms.Votes(29, 7, 7,
        "U' R' F R F' R U' R'", "F' U F R U2 R'", "R U2 R' U' F R' F' R"));
    table.put("32fr", new F2LSlotAlgorithms.Votes(38, 25, 5,
        "U R U' R' U R U' R' U R U' R'", "R U R' U' R U R' U' R U R'", "R2 U R2 U R2 U2 R2"));
    table.put("33fr", new F2LSlotAlgorithms.Votes(32, 3, 3,
        "U' R U' R' U2 R U' R'", "R U R' U' R U' R' U R U' R'", "U' R U' R' U' R U2 R'"));
    table.put("34fr", new F2LSlotAlgorithms.Votes(29, 20, 7,
        "U R U R' U2 R U R'", "U' R U2 R' U R U R'", "U R' D' R U' R' D R"));
    table.put("35fr", new F2LSlotAlgorithms.Votes(25, 17, 5,
        "U' R U R' U F' U' F", "U2 R U R' F R' F' R", "r' D' r U' r' D r U R U' R'"));
    table.put("36fr", new F2LSlotAlgorithms.Votes(23, 14, 3,
        "U F' U' F U' R U R'", "U2 R' F R F' U2 R U R'", "R U R' U R U R' U' F' U' F"));
    table.put("37fr", new F2LSlotAlgorithms.Votes(39, 20, 7,
        "R2 U2 F R2 F' U2 R' U R'", "R' F R F' R U' R' U R U' R' U2 R U' R'", "R U2 R' U R U2 R' U F' U' F"));
    table.put("38fr", new F2LSlotAlgorithms.Votes(23, 13, 2,
        "R U' R' U' R U R' U2 R U' R'", "R U R' U' R U2 R' U' R U R'", "R2 U2 R' U' R U' R' U2 R'"));
    table.put("39fr", new F2LSlotAlgorithms.Votes(30, 7, 2,
        "R U' R' U R U2 R' U R U' R'", "R U2 R U R' U R U2 R2", "R U R' U2 R U' R' U R U R'"));
    table.put("40fr", new F2LSlotAlgorithms.Votes(27, 15, 9,
        "r U' r' U2 r U r' R U R'", "F' L' U2 L F R U R'", "R U' R' F R U R' U' F' R U' R'"));
    table.put("41fr", new F2LSlotAlgorithms.Votes(25, 9, 7,
        "R U' R' r U' r' U2 r U r'", "R U' R' F' L' U2 L F", "R U F R U R' U' F' R'"));
    table.put("1fl", new F2LSlotAlgorithms.Votes(37, 10, 6,
        "F' r U r'", "d R U' R'", "U2 L2 B L B' L"));
    table.put("2fl", new F2LSlotAlgorithms.Votes(29, 4, 0,
        "U' L' U L", "L F' L' F", "U r' U' F U F' r"));
    table.put("3fl", new F2LSlotAlgorithms.Votes(30, 3, 0,
        "L' U' L", "U2 R' F R U R' F' R"));
    table.put("4fl", new F2LSlotAlgorithms.Votes(16, 9, 9,
        "F U F'", "S' L F' L' f", "U' M L' U L U' M'"));
    table.put("5fl", new F2LSlotAlgorithms.Votes(33, 17, 3,
        "U R' F r U' r' F' R", "U2 F R U R' U2 F'", "d' L U L' U2 L U' L'"));
    table.put("6fl", new F2LSlotAlgorithms.Votes(6, 2, 0,
        "U L' U' L U2 L' U L", "F2 R U R' U' F2", "R' F2 R U R' U' F2 U R"));
    table.put("7fl", new F2LSlotAlgorithms.Votes(20, 5, 1,
        "F U R U2 R' U F'", "d' L U2 L' U2 L U' L'", "U' F U2 R U' R' U F'"));
    table.put("8fl", new F2LSlotAlgorithms.Votes(6, 2, 0,
        "U L' U2 L U L' U2 L", "U r' F2 r U2 r' F r", "U' R' U2 R U R' U R U2 L' U L"));
    table.put("9fl", new F2LSlotAlgorithms.Votes(13, 1, 0,
        "U L' U' L U' L' U' L", "F2 U R U' R' F2", "U' F U' F' U L' U' L"));
    table.put("10fl", new F2LSlotAlgorithms.Votes(9, 7, 2,
        "U L' U L U' F U F'", "F U' R U R' U2 F'", "d' L U L' U L U L'"));
    table.put("11fl", new F2LSlotAlgorithms.Votes(17, 9, 0,
        "L' U L U' L' U L U2 L' U L", "L U2 L2 U' L2 U' L'", "F U R U' R' U R U' R' U F'"));
    table.put("12fl", new F2LSlotAlgorithms.Votes(8, 3, 1,
        "U L' U2 L U' F U F'", "L' U2 L U l' U l U2 l' U' l", "F U' R U2 R' U2 F'"));
    table.put("13fl", new F2LSlotAlgorithms.Votes(17, 1, 1,
        "U L' U L U' L' U' L", "U L' U L U' L' U L U L' U L"));
    table.put("14fl", new F2LSlotAlgorithms.Votes(7, 5, 5,
        "d' L U' L' U L U L'", "M' U L' U' L U2 L' U l", "L' U L U' L F' L' F L' U L"));
    table.put("15fl", new F2LSlotAlgorithms.Votes(9, 9, 4,
        "F U2 R U R' U F'", "L' U L U2 F U F'", "U L' l U' l' U l U l' U L"));
    table.put("16fl", new F2LSlotAlgorithms.Votes(10, 4, 0,
        "F U' R U' R' U2 F'", "L' U' L U2 L' U L U' L' U L", "L' U2 L U' L' U' L U' L' U L"));
    table.put("17fl", new F2LSlotAlgorithms.Votes(6, 5, 5,
        "L F' L' F L' U L U' L' U L", "L' U2 L U2 l' U L U' L' U' l", "U' L' U L2 F' L' F U' L' U L"));
    table.put("18fl", new F2LSlotAlgorithms.Votes(7, 0, 0,
        "L' U2 L U L' U' L"));
    table.put("19fl", new F2LSlotAlgorithms.Votes(7, 2, 2,
        "U L' U L2 F' L' F L' U L", "d R U2 R' U R U' R'", "R U2 R' U2 R' F R U' F'"));
    table.put("20fl", new F2LSlotAlgorithms.Votes(12, 1, 0,
        "U' L' U2 L U' L' U L", "L' U L U' L' U L U' L' U' L"));
    table.put("21fl", new F2LSlotAlgorithms.Votes(8, 6, 2,
        "F R U2 R' F'", "l' U l U2 l' U' l"));
    table.put("22fl", new F2LSlotAlgorithms.Votes(6, 3, 0,
        "L' U L U2 L' U' L", "U2 L' U' L U' L' U L", "r' U' F2 U r"));
    table.put("23fl", new F2LSlotAlgorithms.Votes(14, 8, 2,
        "F' U' L' U L F L' U L", "U L' U' L2 F' L' F L' U L", "F U' R U R' U R U2 R' F'"));
    table.put("24fl", new F2LSlotAlgorithms.Votes(9, 5, 0,
        "U' L' U L U L' U L U' L' U L", "U' F' r U r' U' L' U' L", "L' U L U L' U' L U2 L' U' L"));
    table.put("25fl", new F2LSlotAlgorithms.Votes(11, 3, 1,
        "U' L' U L F' r U r'", "U' L' U L d R U' R'"));
    table.put("26fl", new F2LSlotAlgorithms.Votes(16, 6, 0,
        "r U r' U' r' F r F'", "U L F' L' F L' U' L", "U F L' U' L U L F' L'"));
    table.put("27fl", new F2LSlotAlgorithms.Votes(7, 4, 2,
        "L' U' L U F' r U r'", "U' F R U2 R' U F'"));
    table.put("28fl", new F2LSlotAlgorithms.Votes(11, 2, 0,
        "L' U L U' L' U L", "L' U L2 F' L' F"));
    table.put("29fl", new F2LSlotAlgorithms.Votes(12, 1, 0,
        "L' U' L U L' U' L", "U L' U2 L U2 L' U' L", "U F' L F L2 U' L"));
    table.put("30fl", new F2LSlotAlgorithms.Votes(6, 2, 2,
        "L F' L' F U' L' U L", "U' F U' R U2 R' F'"));
    table.put("31fl", new F2LSlotAlgorithms.Votes(10, 1, 1,
        "U L F' L' F L' U L", "L' U L F U2 F'", "U' F' L F L' F U' F'"));
    table.put("32fl", new F2LSlotAlgorithms.Votes(16, 2, 0,
        "U' L' U L U' L' U L U' L' U L", "U L' U L U' L' U2 L U L' U' L", "U2 F U' R U R' U F'"));
    table.put("33fl", new F2LSlotAlgorithms.Votes(7, 3, 0,
        "R' D R U' R' D' R", "U L' U2 L U' L' U' L", "U' L D L' U L D' L'"));
    table.put("34fl", new F2LSlotAlgorithms.Votes(5, 0, 0,
        "U L' U L U2 L' U L"));
    table.put("35fl", new F2LSlotAlgorithms.Votes(9, 4, 2,
        "U2 F U F' U' L' U L", "U2 L F' L' F U2 L' U' L", "U' F R' F R F' U F'"));
    table.put("36fl", new F2LSlotAlgorithms.Votes(7, 3, 2,
        "U L' U' L d' L U L'", "U2 L' U L U F U F'", "U2 L' U' L F' r U r'"));
    table.put("37fl", new F2LSlotAlgorithms.Votes(4, 3, 2,
        "L2 U2 F' L2 F U2 L U' L", "L' U2 L U' L' U2 L U' F U F'", "R' F R L' U' L U' R' F R L' U' L"));
    table.put("38fl", new F2LSlotAlgorithms.Votes(4, 1, 0,
        "L' U L U' L' U2 L U' L' U L", "F R U2 R' U' R U R' U2 F'"));
    table.put("39fl", new F2LSlotAlgorithms.Votes(3, 1, 0,
        "L' U' L U L' U2 L U L' U' L", "F' L F L2 U2 L U L' U' L", "L' U L U L' U' L U2 L' U L"));
    table.put("40fl", new F2LSlotAlgorithms.Votes(6, 3, 1,
        "L' U L F R U2 R' F'", "L' U L l' U l U2 l' U' l"));
    table.put("41fl", new F2LSlotAlgorithms.Votes(7, 1, 1,
        "l' U l U2 l' U' l L' U' L", "F R U2 R' F' L' U' L"));
    table.put("1bl", new F2LSlotAlgorithms.Votes(37, 2, 0,
        "U L U' L'", "L' f U f'", "U2 L U2 L'"));
    table.put("2bl", new F2LSlotAlgorithms.Votes(19, 16, 4,
        "U' f' L f", "l U L' U' M'", "B L' B' L"));
    table.put("3bl", new F2LSlotAlgorithms.Votes(14, 18, 18,
        "f' L' f", "U' R U B' U' B R'"));
    table.put("4bl", new F2LSlotAlgorithms.Votes(21, 1, 0,
        "L U L'"));
    table.put("5bl", new F2LSlotAlgorithms.Votes(12, 8, 0,
        "U' L U L' U2 L U' L'", "U' L U L' U' L U2 L'"));
    table.put("6bl", new F2LSlotAlgorithms.Votes(10, 7, 7,
        "U r U' r' U' L U F L'", "U' l U' L' U L U l'"));
    table.put("7bl", new F2LSlotAlgorithms.Votes(13, 6, 0,
        "U' L U2 L' U2 L U' L'", "U' L U2 L' U' L U2 L'", "M U' M' U2 l U' l'"));
    table.put("8bl", new F2LSlotAlgorithms.Votes(11, 3, 3,
        "l' U2 L2 U L2 U l", "d L' U2 L U2 L' U L", "F' L' U' L2 U L' F"));
    table.put("9bl", new F2LSlotAlgorithms.Votes(4, 12, 12,
        "U' L U' L' U f' L' f", "d L' U' L U' L' U' L", "L2 U F U' F' L2"));
    table.put("10bl", new F2LSlotAlgorithms.Votes(13, 1, 0,
        "U' L U L' U L U L'", "U2 L U' L' U' L U L'"));
    table.put("11bl", new F2LSlotAlgorithms.Votes(9, 3, 2,
        "U' L U2 L' U f' L' f", "L U2 L' U' l U' l' U2 l U l'"));
    table.put("12bl", new F2LSlotAlgorithms.Votes(5, 1, 0,
        "L' U2 L2 U L2 U L", "d L' U2 L U' F U F'", "U2 R' U2 R U2 L U L' U2 R' U R"));
    table.put("13bl", new F2LSlotAlgorithms.Votes(7, 6, 6,
        "d L' U L U' L' U' L", "U L U' L F' L2 U' L U F U L'"));
    table.put("14bl", new F2LSlotAlgorithms.Votes(14, 1, 0,
        "U' L U' L' U L U L'", "U' L U' L' U L U' L' U' L U' L'"));
    table.put("15bl", new F2LSlotAlgorithms.Votes(11, 6, 0,
        "L U L' U2 L U' L' U L U' L'", "M' U l U' l' U' M", "f' L f U2 L U L'"));
    table.put("16bl", new F2LSlotAlgorithms.Votes(10, 5, 3,
        "L U' L' U2 f' L' f", "L2 F' L' F L' U2 L U' L'", "U M U L U' l' U' L U L'"));
    table.put("17bl", new F2LSlotAlgorithms.Votes(11, 1, 0,
        "L U2 L' U' L U L'", "L U L' U' L U2 L' U2 L U L'"));
    table.put("18bl", new F2LSlotAlgorithms.Votes(7, 8, 8,
        "U F U R U' R' F' L U L'", "L U2 F' L' U' L U F L'", "L U2 L' U2 l U' L' U L U l'"));
    table.put("19bl", new F2LSlotAlgorithms.Votes(13, 1, 0,
        "U L U2 L' U L U' L'", "L U' L' U L U' L' U L U L'"));
    table.put("20bl", new F2LSlotAlgorithms.Votes(4, 6, 6,
        "U' L F U2 F' L' U' L U L'", "d' R' U2 R U' R' U R", "U' L U L' U l U' l' U2 l U l'"));
    table.put("21bl", new F2LSlotAlgorithms.Votes(6, 6, 0,
        "L U' L' U2 L U L'", "U2 L U L' U L U' L'", "l U' L' U2 L U l'"));
    table.put("22bl", new F2LSlotAlgorithms.Votes(10, 2, 1,
        "l U' l' U2 l U l'", "f' U' L2 U f"));
    table.put("23bl", new F2LSlotAlgorithms.Votes(12, 8, 0,
        "U L U' L' U' L U' L' U L U' L'", "L U L' U2 L U L' U' L U L'", "L' U' L U' L' U2 L2 U2 L'"));
    table.put("24bl", new F2LSlotAlgorithms.Votes(11, 2, 1,
        "U2 r U R' U R U2 B r'", "U' L F' L F L2 U L U' L'", "U2 F U R U' R' F' U2 L U' L'"));
    table.put("25bl", new F2LSlotAlgorithms.Votes(11, 10, 1,
        "R D' R' U' R D R' L U L'", "L U' L' U' L U' L' U L U L'", "U' f' L' f U L U L'"));
    table.put("26bl", new F2LSlotAlgorithms.Votes(5, 3, 3,
        "L S L' U L S' L'", "U L U' M U L' U' M'", "U2 F' L2 U' L2 U L2 F"));
    table.put("27bl", new F2LSlotAlgorithms.Votes(9, 0, 0,
        "L U' L' U L U' L'"));
    table.put("28bl", new F2LSlotAlgorithms.Votes(4, 2, 2,
        "L U2 L F' L' F L'", "L U L' U' l U L' U' M'", "L U2 L' U f' L f"));
    table.put("29bl", new F2LSlotAlgorithms.Votes(3, 7, 7,
        "U2 L U' L' f' L' f", "f' L' f U f' L' f"));
    table.put("30bl", new F2LSlotAlgorithms.Votes(8, 1, 0,
        "L U L' U' L U L'", "U' L U2 L' U2 L U L'"));
    table.put("31bl", new F2LSlotAlgorithms.Votes(6, 2, 0,
        "L U' L F' L' F L'", "f' L f U' L U' L'", "B' U B L U2 L'"));
    table.put("32bl", new F2LSlotAlgorithms.Votes(15, 4, 0,
        "L U L' U' L U L' U' L U L'", "U L U' L' U L U' L' U L U' L'", "L2 U L2 U L2 U2 L2"));
    table.put("33bl", new F2LSlotAlgorithms.Votes(10, 2, 0,
        "U' L U' L' U2 L U' L'", "U' L U' L' U' L U2 L'"));
    table.put("34bl", new F2LSlotAlgorithms.Votes(5, 3, 0,
        "U L U L' U2 L U L'", "U L' D' L U' L' D L", "U' L U2 L' U L U L'"));
    table.put("35bl", new F2LSlotAlgorithms.Votes(7, 2, 1,
        "U' L U L' U f' L' f", "U2 L U L' U' L F U F' L'", "U2 L U M U L' U' M'"));
    table.put("36bl", new F2LSlotAlgorithms.Votes(9, 3, 1,
        "U f' L' f U' L U L'", "U2 f' L' f U L U' L'", "L F' L F L' U' L' U L U L'"));
    table.put("37bl", new F2LSlotAlgorithms.Votes(6, 1, 0,
        "L U' L' l' U2 L2 U L2 U l", "f' L f U' L U2 L' U2 L U' L'", "L U2 L' U L U2 L' U f' L' f"));
    table.put("38bl", new F2LSlotAlgorithms.Votes(5, 2, 0,
        "L U L' U' L U2 L' U' L U L'", "L2 U2 L' U' L U' L' U2 L'", "L U' L' U' L U L' U' L U2 L'"));
    table.put("39bl", new F2LSlotAlgorithms.Votes(8, 2, 0,
        "L U L' U2 L U' L' U L U L'", "L U' L' U L U2 L' U L U' L'", "L U2 L' U L U' L' U L U L'"));
    table.put("40bl", new F2LSlotAlgorithms.Votes(6, 2, 0,
        "l U' l' U2 l U l' L U L'", "f' L f L F U2 F' L'", "f' L f U2 L U L' U L U' L'"));
    table.put("41bl", new F2LSlotAlgorithms.Votes(2, 1, 0,
        "f' L f U' L U L' U L U L'", "L2 F U F' U' L' U L'", "L F U2 F' L' f' L' f"));
    table.put("1br", new F2LSlotAlgorithms.Votes(29, 25, 5,
        "U f R' f'", "r' U' R U M'", "U R' F' U' F R"));
    table.put("2br", new F2LSlotAlgorithms.Votes(24, 2, 0,
        "U' R' U R", "R f' U' f", "U2 R' U2 R"));
    table.put("3br", new F2LSlotAlgorithms.Votes(23, 0, 0,
        "R' U' R"));
    table.put("4br", new F2LSlotAlgorithms.Votes(21, 6, 6,
        "f R f'", "U' r R2 U R U' M"));
    table.put("5br", new F2LSlotAlgorithms.Votes(19, 5, 1,
        "U' R' F R U R' U' F' R", "R2 F' U' F U R2", "U r' U R U' R' U' r"));
    table.put("6br", new F2LSlotAlgorithms.Votes(17, 0, 0,
        "U R' U' R U2 R' U R"));
    table.put("7br", new F2LSlotAlgorithms.Votes(13, 3, 2,
        "r U2 R2 U' R2 U' r'", "F R U R2 U' R F'"));
    table.put("8br", new F2LSlotAlgorithms.Votes(4, 2, 0,
        "U R' U2 R U R' U2 R", "U R' U2 R U2 R' U R"));
    table.put("9br", new F2LSlotAlgorithms.Votes(11, 0, 0,
        "U R' U' R U' R' U' R"));
    table.put("10br", new F2LSlotAlgorithms.Votes(6, 3, 2,
        "U R' U R U' f R f'", "R2 U' F' U F R2", "d' R U R' U R U R'"));
    table.put("11br", new F2LSlotAlgorithms.Votes(7, 6, 0,
        "R U2 R2 U' R2 U' R'", "R' U R U' R' U R U2 R' U R", "R' U R U' R' U R U R' U2 R"));
    table.put("12br", new F2LSlotAlgorithms.Votes(9, 2, 0,
        "U R' U2 R U' f R f'", "f R' U R2 U' R2 f'", "U R' U2 R M U2 R' U R U M'"));
    table.put("13br", new F2LSlotAlgorithms.Votes(18, 1, 0,
        "U R' U R U' R' U' R", "U R' U R U' R' U R U R' U R"));
    table.put("14br", new F2LSlotAlgorithms.Votes(5, 7, 7,
        "d' R U' R' U R U R'", "M U R' U' R U2 R' U r", "U' F U R U' R' S R f'"));
    table.put("15br", new F2LSlotAlgorithms.Votes(12, 5, 2,
        "R' U R U2 f R f'", "R2 F R F' R U R' U2 R", "R2 F R F' R U2 R' U R"));
    table.put("16br", new F2LSlotAlgorithms.Votes(10, 6, 0,
        "R' U' R U2 R' U R U' R' U R", "M' U' r' U r U M", "U2 R' U' R U R D R' U' R D' R'"));
    table.put("17br", new F2LSlotAlgorithms.Votes(5, 4, 4,
        "R' U2 F R U R' U' F' R", "l U' R' U l' U R U' R' U R", "f R2 f' U' f R f'"));
    table.put("18br", new F2LSlotAlgorithms.Votes(6, 0, 0,
        "R' U2 R U R' U' R"));
    table.put("19br", new F2LSlotAlgorithms.Votes(7, 12, 12,
        "U R' F' U2 F R U R' U' R", "d L U2 L' U L U' L'", "U2 f R2 U R2 U' R f'"));
    table.put("20br", new F2LSlotAlgorithms.Votes(8, 1, 0,
        "U' R' U2 R U' R' U R", "R' U R U' R' U R U' R' U' R"));
    table.put("21br", new F2LSlotAlgorithms.Votes(9, 2, 2,
        "r' U r U2 r' U' r", "U2 R' U' R S R f' U' F", "U f U R U' R f'"));
    table.put("22br", new F2LSlotAlgorithms.Votes(7, 7, 0,
        "R' U R U2 R' U' R", "U2 R' U' R U' R' U R", "R' F' U2 F R"));
    table.put("23br", new F2LSlotAlgorithms.Votes(11, 5, 2,
        "U R' F R' F' R2 U' R' U R", "U2 l' U' L U' L' U2 B' l", "R' F' U' F U2 R U' R' U' R"));
    table.put("24br", new F2LSlotAlgorithms.Votes(10, 4, 0,
        "R' U' R U2 R' U' R U R' U' R", "U2 R2 U2 R U R' U R2", "R U R' U R U2 R2 U2 R"));
    table.put("25br", new F2LSlotAlgorithms.Votes(7, 5, 0,
        "U' R' U M U' R U M'", "R' S' R U' R' S R", "d' R' F R F' R U R'"));
    table.put("26br", new F2LSlotAlgorithms.Votes(12, 9, 0,
        "U f R f' U' R' U' R", "R' U R U R' U R U' R' U' R", "R U R U R U' R' U' R'"));
    table.put("27br", new F2LSlotAlgorithms.Votes(7, 4, 2,
        "R' U2 R' F R F' R", "R' U' R U r' U' R U M'", "R' U' R U f' U f R'"));
    table.put("28br", new F2LSlotAlgorithms.Votes(8, 0, 0,
        "R' U R U' R' U R"));
    table.put("29br", new F2LSlotAlgorithms.Votes(11, 3, 0,
        "R' U' R U R' U' R", "U R' U2 R U2 R' U' R"));
    table.put("30br", new F2LSlotAlgorithms.Votes(4, 6, 6,
        "f R f' U' f R f'", "U2 R' U R f R f'"));
    table.put("31br", new F2LSlotAlgorithms.Votes(7, 1, 1,
        "R' U R' F R F' R", "R' U R f R2 f'"));
    table.put("32br", new F2LSlotAlgorithms.Votes(9, 8, 0,
        "U' R' U R U' R' U R U' R' U R", "R' U' R U R' U' R U R' U' R", "U2 f R' U R U' R f'"));
    table.put("33br", new F2LSlotAlgorithms.Votes(8, 1, 0,
        "U' R D R' U R D' R'", "U R' U2 R U' R' U' R", "U' R' U' R U2 R' U' R"));
    table.put("34br", new F2LSlotAlgorithms.Votes(6, 0, 0,
        "U R' U R U R' U2 R"));
    table.put("35br", new F2LSlotAlgorithms.Votes(6, 3, 1,
        "U' f R f' U R' U' R", "R' F R' F' R U R U' R' U' R", "U2 f R f' U' R' U R"));
    table.put("36br", new F2LSlotAlgorithms.Votes(4, 3, 1,
        "U R' U' R U' f R f'", "U2 R' U' R U R' F' U' F R"));
    table.put("37br", new F2LSlotAlgorithms.Votes(5, 2, 0,
        "R' U R r U2 R2 U' R2 U' r'", "R' U2 R U' R' U2 R U' f R f'", "R' U R f R U R2 U' R f'"));
    table.put("38br", new F2LSlotAlgorithms.Votes(4, 3, 0,
        "R' U' R U2 R' U R U' R' U' R", "R' U R U' R' U2 R U' R' U R"));
    table.put("39br", new F2LSlotAlgorithms.Votes(6, 3, 0,
        "R' U' R U R' U2 R U R' U' R", "R' U R U R' U' R U2 R' U R", "f R2 U R' U' F R' f' U F'"));
    table.put("40br", new F2LSlotAlgorithms.Votes(6, 2, 1,
        "R' U R r' U r U2 r' U' r", "R' F' U2 F R f R f'", "R' U R f U R2 U' f'"));
    table.put("41br", new F2LSlotAlgorithms.Votes(5, 1, 1,
        "r' U r U2 r' U' r R' U' R", "R' U R' U' F' U F R2", "f R' f' U2 R' U' R U' R' U R"));
  }
}
