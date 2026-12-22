package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
//? if 1.8.9 {
/*import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.render.ItemInHandRenderer;
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemInHandRenderer.class, priority = 1500)
abstract class Mixin_ItemInHandRenderer_OverflowAnimations {
	@TargetHandler(
		mixin = "org.polyfrost.overflowanimations.mixins.legacy.firstperson.MixinItemInHandRenderer_Swing",
		name = "overflowanimations$itemUsageVisualInGUI"
	)
	@ModifyExpressionValue(
		method = "@MixinSquared:Handler",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;"),
		require = 0
	)
	private @Nullable Screen keyframe$recordedScreen(@Nullable Screen screen) {
		return Keyframe.INSTANCE.getPreviewing() ? ScreenReplay.INSTANCE.getPreviewed() : screen;
	}
}
*///?}
