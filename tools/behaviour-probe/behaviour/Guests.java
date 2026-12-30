package behaviour;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

final class Guests {
    private static final int HEIGHT = 240;
    private static final int MOST_ENTITIES = 70;
    private static final int MOST_ITEMS = 240;
    private static final int ROW = 10;
    private static final int ITEM_ROW = 30;
    private static final String STILL = "{NoAI:1b,Silent:1b,NoGravity:1b,PersistenceRequired:1b,Invulnerable:1b}";

    private Guests() {}

    private static List<Identifier> added(Registry<?> registry, int most) {
        return registry.keySet().stream().filter(id -> !id.getNamespace().equals("minecraft")).sorted().limit(most).toList();
    }

    static boolean any() {
        return !added(BuiltInRegistries.ENTITY_TYPE, 1).isEmpty() || !added(BuiltInRegistries.ITEM, 1).isEmpty();
    }

    static List<String> commands() {
        var lines = new ArrayList<>(List.of("setblock 0 " + (HEIGHT - 1) + " 0 barrier", "tp @a 0.5 " + HEIGHT + " 0.5"));
        var entities = added(BuiltInRegistries.ENTITY_TYPE, MOST_ENTITIES);
        for (int i = 0; i < entities.size(); i++) {
            int row = i / ROW;
            lines.add("summon " + entities.get(i) + " " + (i % ROW - ROW / 2) * (2 + row) + " " + (HEIGHT - 2 + row) + " " + (-6 - row * 5) + " " + STILL);
        }
        var items = added(BuiltInRegistries.ITEM, MOST_ITEMS);
        for (int i = 0; i < items.size(); i++) {
            lines.add("summon item_display " + (i % ITEM_ROW - ITEM_ROW / 2) * 0.5 + " " + (HEIGHT + 4 + i / ITEM_ROW * 0.6) + " -8 {item:{id:\"" + items.get(i)
                + "\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[0.5f,0.5f,0.5f]}}");
        }
        System.out.println("PROBE guests entities=" + entities.size() + " items=" + items.size());
        return lines;
    }
}
