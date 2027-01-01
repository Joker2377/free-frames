package fpsprobe;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class Crowd {
    static final boolean ACTIVE = Boolean.getBoolean("probe.crowd");
    private static final double SPRINT = 0.2806;
    private static final double RADIUS = 3;
    private static final int UPDATE_INTERVAL = 2;
    private static final List<RemotePlayer> players = new ArrayList<>();
    private static final List<Vec3> homes = new ArrayList<>();
    private static int time;

    private Crowd() {}

    static void gather(Minecraft client) {
        for (var entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity model) || entity instanceof Player || players.size() == Probe.PLAYERS) continue;
            int number = players.size();
            var player = new RemotePlayer(client.level, new GameProfile(new UUID(0, number), "Player_%02d".formatted(number)));
            player.setId(-1000 - number);
            player.snapTo(model.position(), 0, 0);
            for (var slot : EquipmentSlot.values()) if (slot.getType() != EquipmentSlot.Type.SADDLE) player.setItemSlot(slot, model.getItemBySlot(slot).copy());
            players.add(player);
            homes.add(model.position());
        }
        players.forEach(client.level::addEntity);
        var server = client.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kill @e[type=!player]"));
        System.out.println("PROBE crowd players=" + players.size());
    }

    static void tick() {
        if (++time % UPDATE_INTERVAL != 0) return;
        for (int i = 0; i < players.size(); i++) {
            double angle = time * SPRINT / RADIUS + i;
            var home = homes.get(i);
            float facing = (float) Math.toDegrees(angle);
            players.get(i).moveOrInterpolateTo(new Vec3(home.x + Math.cos(angle) * RADIUS, home.y, home.z + Math.sin(angle) * RADIUS), facing, (float) Math.sin(angle) * 20);
            players.get(i).lerpHeadTo(facing, 3);
        }
    }
}
