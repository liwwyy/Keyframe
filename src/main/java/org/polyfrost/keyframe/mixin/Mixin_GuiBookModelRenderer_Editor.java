package org.polyfrost.keyframe.mixin;

//? if >=1.21.11 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiBookModelRenderer.class)
abstract class Mixin_GuiBookModelRenderer_Editor {
	@ModifyReturnValue(method = "getTranslateY", at = @At("RETURN"))
	private float keyframe$previewBookAnchor(float translateY) {
		return translateY * ScreenReplay.bookScale;
	}
}
//?}
