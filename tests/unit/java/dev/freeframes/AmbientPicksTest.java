package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.junit.jupiter.api.Test;

class AmbientPicksTest {
    private record Pick(int x, int y, int z, int reach) {}

    private static final int X = -1234567, Y = 71, Z = 29_999_990;

    private static Pick draw(RandomSource random, int reach) {
        return new Pick(X + random.nextInt(reach) - random.nextInt(reach), Y + random.nextInt(reach) - random.nextInt(reach),
            Z + random.nextInt(reach) - random.nextInt(reach), reach);
    }

    private static boolean hasEffect(int x, int y, int z) {
        return (x * 31 + y * 17 + z) % 23 == 0;
    }

    private static void playEffect(RandomSource random, Pick pick, List<Pick> played) {
        played.add(pick);
        if (random.nextInt(10) == 0) random.nextDouble();
    }

    private static List<Pick> playLikeTheGame(RandomSource random) {
        var played = new ArrayList<Pick>();
        for (int i = 0; i < 667; i++) {
            for (int reach : new int[] {16, 32}) {
                var pick = draw(random, reach);
                if (hasEffect(pick.x, pick.y, pick.z)) playEffect(random, pick, played);
            }
        }
        return played;
    }

    private static final class Exposed extends LegacyRandomSource {
        final AtomicLong state;

        Exposed(long seed) {
            super(seed);
            state = new AtomicLong((seed ^ 25214903917L) & (1L << 48) - 1);
        }

        @Override
        public int next(int bits) {
            long next = state.get() * 25214903917L + 11 & (1L << 48) - 1;
            state.set(next);
            return (int) (next >> 48 - bits);
        }
    }

    @Test
    void picksTheSameBlocksAndLeavesTheSameRandomState() {
        for (long seed = 0; seed < 200; seed++) {
            var game = new LegacyRandomSource(seed * 7919);
            var ours = new Exposed(seed * 7919);
            for (int tick = 0; tick < 3; tick++) {
                var expected = playLikeTheGame(game);
                var played = new ArrayList<Pick>();
                AmbientPicks.run(ours.state, X, Y, Z, AmbientPicksTest::hasEffect, reach -> playEffect(ours, draw(ours, reach), played));
                assertFalse(expected.isEmpty());
                assertEquals(expected, played);
                assertEquals(game.nextLong(), ours.nextLong());
            }
        }
    }
}
