package fpsprobe.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.SingleTickProfiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Minecraft.class) abstract class Frame {
  @Inject(method="runTick",at=@At("RETURN")) private void f(boolean b,CallbackInfo ci){ try{ fpsprobe.Probe.frame((Minecraft)(Object)this);}catch(Throwable t){t.printStackTrace();System.exit(1);} }
  @Inject(method="constructProfiler",at=@At("HEAD"),cancellable=true) private void sections(boolean b,SingleTickProfiler t,CallbackInfoReturnable<ProfilerFiller> ci){ if(fpsprobe.Sections.ACTIVE){ fpsprobe.Sections.INSTANCE.begin(); ci.setReturnValue(fpsprobe.Sections.INSTANCE); } }
  @Inject(method="tick",at=@At("HEAD")) private void th(CallbackInfo ci){ fpsprobe.Probe.tick(true); }
  @Inject(method="tick",at=@At("RETURN")) private void tr(CallbackInfo ci){ fpsprobe.Probe.tick(false); }
}
