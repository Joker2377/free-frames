package dev.freeframes.tests;

import dev.freeframes.loading.ProgressTrial;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.spongepowered.asm.mixin.MixinEnvironment;

public final class Audit implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        try {
            ProgressTrial.run();
            MixinEnvironment.getCurrentEnvironment().audit();
            System.out.println("FREEFRAMES_AUDIT_OK");
            System.exit(0);
        } catch (Throwable err) {
            err.printStackTrace();
            System.exit(1);
        }
    }
}
