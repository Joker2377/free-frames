package dev.freeframes;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

final class Commands {
    private Commands() {}

    static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal("freeframes").executes(command -> {
            Minecraft client = command.getSource().getClient();
            client.schedule(() -> client.gui.setScreen(new OptionsScreen(null)));
            return 1;
        }));
    }
}
