package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.polyfrost.keyframe.playback.Puppet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerRenderer.class)
abstract class Mixin_PlayerRenderer_FreeCamera {
	@ModifyExpressionValue(
		method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;DDDFF)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;camera:Lnet/minecraft/world/entity/Entity;", opcode = Opcodes.GETFIELD)
	)
	private @Nullable Entity keyframe$showLocalPlayer(Entity camera) {
		return Puppet.viewedEntity(camera);
	}
}
*///?}
