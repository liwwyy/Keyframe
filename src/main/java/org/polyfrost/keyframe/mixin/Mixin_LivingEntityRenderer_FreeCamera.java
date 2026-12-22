package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.polyfrost.keyframe.KeyframeConfig;
import org.polyfrost.keyframe.export.Export;
import org.polyfrost.keyframe.playback.Puppet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class Mixin_LivingEntityRenderer_FreeCamera {
	@ModifyExpressionValue(
		method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;camera:Lnet/minecraft/world/entity/Entity;", opcode = Opcodes.GETFIELD)
	)
	private @Nullable Entity keyframe$hideLocalNameTag(Entity camera) {
		return Puppet.viewedEntity(camera);
	}

	@ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
	private boolean keyframe$hideNameTags(boolean shown) {
		return shown && !Export.hides(KeyframeConfig.INSTANCE.getShowNameTags());
	}
}
*///?}
