package org.polyfrost.keyframe.mixin;

//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Timer;
import org.polyfrost.keyframe.playback.Keyframe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Timer.class)
abstract class Mixin_TickTimer_Core {
	@ModifyExpressionValue(method = "advance", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Timer;tpsScale:F"))
	private float keyframe$playbackSpeed(float tpsScale) {
		return tpsScale * Keyframe.INSTANCE.getTickScale();
	}
}
*///?}
