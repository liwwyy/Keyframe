package org.polyfrost.keyframe.mixin;

//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.render.Window;
import org.polyfrost.keyframe.export.Export;
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.playback.Puppet;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class Mixin_GameGui_Puppet {
	// The target GUI reads the shadowed timestamp when animating health.
	@SuppressWarnings("UnusedVariable")
	@Shadow
	private long lastHealthAnimationTime;

	@ModifyExpressionValue(
		method = "renderStatusBars",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;ticks:I", opcode = Opcodes.GETFIELD)
	)
	private int keyframe$recordedGuiTicks(int ticks) {
		return Puppet.INSTANCE.guiTicks(ticks);
	}

	@Inject(method = "resetPlayerTabOverlay", at = @At("TAIL"))
	private void keyframe$forgetHealthBlink(CallbackInfo ci) {
		this.lastHealthAnimationTime = 0L;
	}

	@ModifyExpressionValue(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z")
	)
	private boolean keyframe$replayTabList(boolean down) {
		return ScreenReplay.INSTANCE.tabListDown(down);
	}

	@WrapWithCondition(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;render(Lnet/minecraft/client/render/Window;)V")
	)
	private boolean keyframe$extractDebugOverlay(DebugScreenOverlay overlay, Window window) {
		return Export.renderHud() && !Keyframe.INSTANCE.getPreviewing();
	}
}
*///?}
