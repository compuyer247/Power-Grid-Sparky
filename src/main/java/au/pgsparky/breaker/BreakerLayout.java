package au.pgsparky.breaker;

public record BreakerLayout(int ways, int mainModules, double width, double pitch, double railU, int[] rowFirst,
                            double supplyTerminalU, double firstTerminalU) {
    public static final BreakerLayout SMALL = new BreakerLayout(4, 1, 16, 2.4, 0.8, new int[]{0, 2, 3}, 2.4, 5.2);
    public static final BreakerLayout LARGE = new BreakerLayout(8, 2, 32, 2.6, 1.7, new int[]{0, 4, 6}, 4.8, 9.0);

    public static final double PITCH = 2.8;

    public static final double BOX_Y0 = 1, BOX_Y1 = 14, BOX_FRONT_Z = 10;

    public static final double BODY_Y0 = 5, BODY_Y1 = 10, BODY_FRONT_Z = 9.3;

    public static final double TOGGLE_Y = 7.1;

    public static final double TEST_HALF_WIDTH = 0.45, TEST_Y0 = 7.95, TEST_Y1 = 8.55;

    public static final double LABEL_Y = 9.25, NUMBER_Y = 11.7;

    public static final double TERMINAL_Y0 = 14, TERMINAL_Y1 = 15.6, TERMINAL_HALF_WIDTH = 0.9;
    public static final double ACTIVE_Z0 = 10.5, ACTIVE_Z1 = 12.5, NEUTRAL_Z0 = 13.3, NEUTRAL_Z1 = 15.3;

    public int rcdHole() {
        return ways;
    }

    public int columns() {
        return mainModules + ways + 1;
    }

    public double scale() {
        return pitch / PITCH;
    }

    public int rowOf(int slot) {
        return rowOf(slot, ways, rowFirst);
    }

    public static int rowOf(int slot, int ways, int[] rowFirst) {
        if (slot >= ways)
            return BreakerSections.V240;
        return slot < rowFirst[1] ? BreakerSections.V120 : slot < rowFirst[2] ? BreakerSections.V240 : BreakerSections.V12;
    }

    public int terminalCount() {
        return 2 + 2 * ways;
    }

    public static int activeTerminal(int way) {
        return 2 + 2 * way;
    }

    public static int neutralTerminal(int way) {
        return 3 + 2 * way;
    }

    private int order(int slot) {
        int first240 = rowFirst[BreakerSections.V240];
        return slot >= ways ? first240 : slot < first240 ? slot : slot + 1;
    }

    public double railEndU() {
        return railU + pitch * columns();
    }

    public double slotU(int slot) {
        return railU + pitch * (mainModules + order(slot));
    }

    public double slotCentreU(int slot) {
        return slotU(slot) + pitch / 2;
    }

    public double mainCentreU() {
        return railU + pitch * mainModules / 2;
    }

    public double rowCentreU(int row) {
        double lo = Double.MAX_VALUE, hi = 0;
        for (int slot = 0; slot <= ways; slot++)
            if (rowOf(slot) == row) {
                lo = Math.min(lo, slotU(slot));
                hi = Math.max(hi, slotU(slot) + pitch);
            }
        return (lo + hi) / 2;
    }

    public boolean onMain(double u) {
        return u >= railU && u < railU + pitch * mainModules;
    }

    public int slotAt(double u) {
        for (int slot = 0; slot <= ways; slot++)
            if (u >= slotU(slot) && u < slotU(slot) + pitch)
                return slot;
        return -1;
    }

    public double terminalU(int way) {
        return firstTerminalU + PITCH * way;
    }

    public static int blockOf(double u) {
        return u < 16 ? 0 : 1;
    }

    public static double modelX(double u) {
        return (blockOf(u) + 1) * 16 - u;
    }
}
