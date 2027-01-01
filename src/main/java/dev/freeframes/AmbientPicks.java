package dev.freeframes;

import java.util.concurrent.atomic.AtomicLong;

public final class AmbientPicks {
    private static final int ROUNDS = 667;
    private static final int NEAR_BITS = 4;
    private static final int FAR_BITS = 5;
    private static final int SEED_BITS = 48;
    private static final long MASK = (1L << SEED_BITS) - 1;
    private static final long MULTIPLIER = 25214903917L;
    private static final long INCREMENT = 11;

    public interface Filter {
        boolean hasEffect(int x, int y, int z);
    }

    public interface Visitor {
        void visit(int reach);
    }

    private AmbientPicks() {}

    public static void run(AtomicLong random, int x, int y, int z, Filter filter, Visitor visitor) {
        long seed = random.get();
        for (int pick = 0; pick < 2 * ROUNDS; pick++) {
            int bits = (pick & 1) == 0 ? NEAR_BITS : FAR_BITS;
            int shift = SEED_BITS - bits;
            long x1 = next(seed), x2 = next(x1), y1 = next(x2), y2 = next(y1), z1 = next(y2), z2 = next(z1);
            if (filter.hasEffect(x + (int) (x1 >>> shift) - (int) (x2 >>> shift), y + (int) (y1 >>> shift) - (int) (y2 >>> shift),
                z + (int) (z1 >>> shift) - (int) (z2 >>> shift))) {
                random.set(seed);
                visitor.visit(1 << bits);
                seed = random.get();
            } else {
                seed = z2;
            }
        }
        random.set(seed);
    }

    private static long next(long seed) {
        return seed * MULTIPLIER + INCREMENT & MASK;
    }
}
