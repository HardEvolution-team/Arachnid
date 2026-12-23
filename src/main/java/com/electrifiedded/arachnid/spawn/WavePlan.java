package com.electrifiedded.arachnid.spawn;

import com.electrifiedded.arachnid.common.Species;
import java.util.ArrayList;
import java.util.List;

/**
 * Which species the n-th wave brings, and how many. Waves walk through the species in order, one round per
 * seven waves. Rounds 1 and 3 send one species at a time, rounds 2 and 4 two, later rounds three; the
 * numbers double from round 3 and triple from round 6.
 */
public final class WavePlan {
    /** the further species of a wave, as steps along the order from its leading one; one row per round */
    private static final int[][] COMPANIONS = {{}, {3}, {}, {3}, {2, 5}};

    private WavePlan() {}

    public static List<Group> of(int n) {
        Kind[] order = Kind.values();
        int wave = Math.max(0, n - 1);
        int round = wave / order.length;
        int lead = wave % order.length;
        int[] extra = COMPANIONS[Math.min(round, COMPANIONS.length - 1)];
        int packs = round < 2 ? 1 : round < 5 ? 2 : 3;
        List<Group> groups = new ArrayList<>(1 + extra.length);
        groups.add(order[lead].group(packs, round));
        for (int step : extra) groups.add(order[(lead + step) % order.length].group(packs, round));
        return groups;
    }

    public static final class Group {
        public final Kind kind;
        public final int count;

        Group(Kind kind, int count) {
            this.kind = kind;
            this.count = count;
        }
    }

    public enum Kind {
        CELLAR("cellar_spider", Species.CELLAR, 1, 4),
        JUMPER("jumping_spider", Species.JUMPER, 1, 4),
        WIDOW("black_widow", Species.WIDOW, 5, 14),
        GIANT("giant_spider", Species.GIANT, 1, 3),
        WOLF("wolf_spider", Species.WOLF, 1, 4),
        BIRDEATER("goliath_birdeater", Species.BIRDEATER, 1, 3),
        TITANOBOA("titanoboa", null, 1, 2);

        public final String id;
        public final Species species;
        private final int pack, limit;

        Kind(String id, Species species, int pack, int limit) {
            this.id = id;
            this.species = species;
            this.pack = pack;
            this.limit = limit;
        }

        public int index() { return species == null ? Species.ALL.length : species.index; }

        Group group(int packs, int round) {
            // widows breed up: one extra per finished round, four at most
            int bonus = this == WIDOW ? Math.min(round, 4) : 0;
            return new Group(this, Math.min(limit, pack * packs + bonus));
        }
    }
}
