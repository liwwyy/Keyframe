package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
//? if <26.2
//import net.minecraft.client.gui.screens.Screen;
//? if <1.21.11 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.polyfrost.keyframe.playback.LocalEvents;
*///?}
//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderTarget;
import net.minecraft.client.gui.ToastGui;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import org.objectweb.asm.Opcodes;
import org.polyfrost.keyframe.compat.GameClock;
import org.polyfrost.keyframe.editor.Editor;
import org.polyfrost.keyframe.editor.EditorExport;
import org.polyfrost.keyframe.export.Export;
import org.polyfrost.keyframe.export.PreviewFrame;
import org.polyfrost.keyframe.playback.InputGate;
import org.polyfrost.keyframe.playback.Puppet;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.polyfrost.keyframe.recording.Highlights;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
*///?}
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.recording.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Mixin_Minecraft_Core {
	//? if 1.8.9 {
	/*@Unique
	private @Nullable Connection keyframe$leaving;

	@Shadow
	public abstract ClientPacketListener getConnection();

	*///?}
	@Inject(method = "tick", at = @At("HEAD"))
	private void keyframe$tick(CallbackInfo ci) {
		//? if 1.8.9
		//InputGate.flush();
		Recorder.INSTANCE.tick();
		Keyframe.INSTANCE.pump();
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void keyframe$markTickEnd(CallbackInfo ci) {
		Keyframe.INSTANCE.endTick();
	}

	//? if >1.8.9 {
	@WrapMethod(method = "pauseGame")
	private void keyframe$gatePause(boolean suppressPauseMenu, Operation<Void> original) {
		if (!Keyframe.INSTANCE.getActive()) {
			original.call(suppressPauseMenu);
		}
	}
	//?} else {
	/*@WrapMethod(method = "pauseGame")
	private void keyframe$gatePause(Operation<Void> original) {
		if (!Keyframe.INSTANCE.getActive()) {
			original.call();
		}
	}
	*///?}

	//? if <26.2 {
	/*@WrapMethod(method = "setScreen")
	private void keyframe$gateScreen(Screen screen, Operation<Void> original) {
		if (Keyframe.INSTANCE.allowsScreen(screen)) {
			original.call(screen);
		}
	}

	@Inject(method = "setScreen", at = @At("RETURN"))
	private void keyframe$writeScreen(CallbackInfo ci) {
		Recorder.INSTANCE.writeScreen();
	}
	*///?}

	//? if >1.8.9 <1.21.11 {
	/*@WrapOperation(
		method = "continueAttack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;crack(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)V")
	)
	private void keyframe$recordBreaking(ParticleEngine particles, BlockPos pos, Direction direction, Operation<Void> original) {
		LocalEvents.breaking(pos, direction, false);
		original.call(particles, pos, direction);
	}
	*///?}

	//? if 1.8.9 {
	/*@WrapOperation(
		method = "continueAttack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;addBlockMiningParticles(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)V")
	)
	private void keyframe$recordBreaking(ParticleEngine particles, BlockPos pos, Direction face, Operation<Void> original) {
		LocalEvents.breaking(pos, face);
		original.call(particles, pos, face);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void keyframe$endTick(CallbackInfo ci) {
		Recorder.INSTANCE.writeSnapshot();
		Editor.INSTANCE.tick();
		EditorExport.INSTANCE.tick();
		Highlights.tick();
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z"))
	private boolean keyframe$gateMouse(Operation<Boolean> original) {
		return InputGate.mouse(original);
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Keyboard;next()Z"))
	private boolean keyframe$gateKeyboard(Operation<Boolean> original) {
		return InputGate.keyboard(original);
	}

	@Inject(method = "setWorld(Lnet/minecraft/client/multiplayer/ClientLevel;Ljava/lang/String;)V", at = @At("HEAD"))
	private void keyframe$rememberConnection(ClientLevel world, String message, CallbackInfo ci) {
		ClientPacketListener handler = getConnection();
		this.keyframe$leaving = world == null && handler != null ? handler.getConnection() : null;
	}

	@Inject(method = "setWorld(Lnet/minecraft/client/multiplayer/ClientLevel;Ljava/lang/String;)V", at = @At("TAIL"))
	private void keyframe$closeRecording(ClientLevel world, String message, CallbackInfo ci) {
		if (this.keyframe$leaving != null) Recorder.INSTANCE.close(this.keyframe$leaving);
		this.keyframe$leaving = null;
	}

	@Inject(method = "shutdown", at = @At("HEAD"))
	private void keyframe$finish(CallbackInfo ci) {
		Recorder.INSTANCE.finish();
		Export.INSTANCE.cancel();
	}

	@WrapMethod(method = "lockMouse")
	private void keyframe$gateGrab(Operation<Void> original) {
		if (!Keyframe.INSTANCE.getActive()) {
			original.call();
		}
	}

	@WrapOperation(
		method = "runGame",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;paused:Z", opcode = Opcodes.PUTFIELD)
	)
	private void keyframe$holdPause(Minecraft minecraft, boolean paused, Operation<Void> original) {
		boolean was = minecraft.isPaused();
		boolean now = paused || Puppet.getPaused();
		original.call(minecraft, now);
		if (was != now && Keyframe.INSTANCE.getActive()) {
			if (now) minecraft.getSoundManager().pause();
			else minecraft.getSoundManager().resume();
		}
	}

	@WrapWithCondition(method = "runGame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;sync(I)V"))
	private boolean keyframe$limitDisplayFps(int framerateLimit) {
		return !Export.getActive();
	}

	@WrapWithCondition(method = "runGame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/pipeline/RenderTarget;draw(II)V"))
	private boolean keyframe$blitPreview(RenderTarget target, int width, int height) {
		ScreenReplay.drawCursorOverCompose();
		Export.endFrame();
		return Export.presentPreview();
	}

	@ModifyExpressionValue(method = "updateWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;wasResized()Z"))
	private boolean keyframe$holdExportSize(boolean resized) {
		return resized && !Export.getActive();
	}

	@ModifyReturnValue(method = "getTime", at = @At("RETURN"))
	private static long keyframe$clock(long time) {
		return GameClock.millis(time);
	}

	@WrapOperation(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/ToastGui;render()V"))
	private void keyframe$fitToasts(ToastGui toasts, Operation<Void> original) {
		if (ScreenReplay.getDrewPreviewToasts()) {
			ScreenReplay.setDrewPreviewToasts(false);
			return;
		}
		PreviewFrame.fitGui(() -> {
			if (Export.renderHud()) original.call(toasts);
		});
	}
	*///?}
}
