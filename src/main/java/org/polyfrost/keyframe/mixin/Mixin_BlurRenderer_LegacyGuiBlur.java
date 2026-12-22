package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "eu.midnightdust.blur.BlurRenderer", remap = false)
abstract class Mixin_BlurRenderer_LegacyGuiBlur {
	@ModifyExpressionValue(
		method = {"render", "renderBackground"},
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;", remap = true),
		require = 0
	)
	private static @Nullable Screen keyframe$recordedScreen(@Nullable Screen screen) {
		return Keyframe.INSTANCE.getPreviewing() ? ScreenReplay.INSTANCE.getPreviewed() : screen;
	}
}
*///?}
