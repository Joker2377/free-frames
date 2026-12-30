package fpsprobe.mixin;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class) abstract class Frame {
  @Inject(method="runTick",at=@At("RETURN")) private void f(boolean b,CallbackInfo ci){ try{ fpsprobe.Probe.frame((Minecraft)(Object)this);}catch(Throwable t){t.printStackTrace();System.exit(1);} }
  @Inject(method="tick",at=@At("HEAD")) private void th(CallbackInfo ci){ fpsprobe.Probe.tick(true); }
  @Inject(method="tick",at=@At("RETURN")) private void tr(CallbackInfo ci){ fpsprobe.Probe.tick(false); }
}
