package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.PlainSkin;
import dev.freeframes.entity.SubmitParts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class PlayerSkinMixin {
    @WrapOperation(method = "getRenderType", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/model/EntityModel;renderType(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType freeframes$skipBlending(EntityModel<?> model, Identifier skin, Operation<RenderType> original) {
        var type = original.call(model, skin);
        if (!((Object) this instanceof AvatarRenderer<?>) || !EntityMeshes.takesPlayers() || type != RenderTypes.entityTranslucent(skin) || SubmitParts.drawnInStages(type)) return type;
        return Minecraft.getInstance().getTextureManager().getTexture(skin) instanceof PlainSkin texture && texture.freeframes$plain()
            ? RenderTypes.entityCutout(skin) : type;
    }
}
