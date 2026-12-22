package org.polyfrost.keyframe.mixin;

import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.playback.LocalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"dev.deftu.oofmod.platform.Platform", "dev.deftu.oofmod.sound.SoundPlayer"}, remap = false)
abstract class Mixin_Platform_OofMod {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true, require = 0)
	private void keyframe$replayRecordedCue(@Coerce Object sound, float volume, float pitch, CallbackInfo ci) {
		if (Keyframe.INSTANCE.getActive()) ci.cancel();
		else LocalEvents.setModCue(true);
	}

	@Inject(method = "play", at = @At("RETURN"), require = 0)
	private void keyframe$endCue(@Coerce Object sound, float volume, float pitch, CallbackInfo ci) {
		LocalEvents.setModCue(false);
	}
}
