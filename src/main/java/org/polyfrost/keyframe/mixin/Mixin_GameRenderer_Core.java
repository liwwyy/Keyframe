package org.polyfrost.keyframe.mixin;

//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.GlStateManager;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.LevelRenderer;
import org.polyfrost.keyframe.compat.ArgentumCompat;
import org.polyfrost.keyframe.playback.CursorSample;
import net.minecraft.client.DeltaTracker;
import org.polyfrost.keyframe.export.Export;
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.export.PreviewFrame;
import org.polyfrost.keyframe.playback.Puppet;
import org.polyfrost.keyframe.recording.Recorder;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.polyfrost.keyframe.editor.TitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class Mixin_GameRenderer_Core {
	@Inject(method = "renderWorld(FJ)V", at = @At("HEAD"))
	private void keyframe$camera(float tickDelta, long renderTimeLimit, CallbackInfo ci) {
		DeltaTracker deltaTracker = new DeltaTracker(tickDelta);
		Puppet.INSTANCE.applyCamera(deltaTracker);
		Puppet.INSTANCE.markView();
		Recorder.INSTANCE.writeCamera(deltaTracker);
		Puppet.beginFreeCamera(tickDelta);
	}

	@Inject(method = "renderWorld(FJ)V", at = @At("RETURN"))
	private void keyframe$restoreCamera(float tickDelta, long renderTimeLimit, CallbackInfo ci) {
		Puppet.endFreeCamera();
	}

	@WrapWithCondition(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;pick(F)V"))
	private boolean keyframe$noFreeCameraTarget(GameRenderer renderer, float tickDelta) {
		if (!Puppet.getFreeCameraActive()) return true;
		Minecraft.getInstance().hitResult = null;
		return false;
	}

	@WrapOperation(
		method = "render(IFJ)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;setupRender(Lnet/minecraft/world/entity/Entity;DLnet/minecraft/client/renderer/culling/Frustum;IZ)V")
	)
	private void keyframe$cullForReplayCamera(LevelRenderer renderer, Entity camera, double tickDelta, Frustum culler, int frame, boolean spectator, Operation<Void> original) {
		if (!Keyframe.INSTANCE.getActive()) {
			original.call(renderer, camera, tickDelta, culler, frame, spectator);
			return;
		}
		Entity player = Minecraft.getInstance().player;
		boolean noClip = player.noClip;
		boolean free = Puppet.getFreeCameraActive();
		player.noClip = noClip || free;
		try {
			renderer.onViewChanged();
			original.call(renderer, camera, tickDelta, culler, frame, spectator || free);
			ArgentumCompat.finishCulling(renderer);
		} finally {
			player.noClip = noClip;
		}
	}

	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float keyframe$freeCameraFov(float fov) {
		return Puppet.freeCameraFov(fov);
	}

	@Inject(method = "transformCamera", at = @At("HEAD"))
	private void keyframe$freeCameraRoll(float tickDelta, CallbackInfo ci) {
		float roll = Puppet.freeCameraRoll();
		if (roll != 0f) GlStateManager.rotatef(roll, 0f, 0f, 1f);
	}

	@WrapWithCondition(method = "render(IFJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderItemInHand(FI)V"))
	private boolean keyframe$hideHandInFreeCamera(GameRenderer renderer, float tickDelta, int anaglyphRenderPass) {
		return !Puppet.getFreeCameraActive();
	}

	@WrapWithCondition(method = "render(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;render(IIF)V"))
	private boolean keyframe$hideScreenInFreeCamera(Screen screen, int mouseX, int mouseY, float tickDelta) {
		return ScreenReplay.showsReplayedScreen();
	}

	@ModifyExpressionValue(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;yRot:F", opcode = Opcodes.GETFIELD))
	private float keyframe$cameraYaw(float yaw, @Local Entity entity) {
		return Puppet.cameraYaw(entity, yaw);
	}

	@ModifyExpressionValue(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;xRot:F", opcode = Opcodes.GETFIELD))
	private float keyframe$cameraPitch(float pitch, @Local Entity entity) {
		return Puppet.cameraPitch(entity, pitch);
	}

	@ModifyExpressionValue(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;yRotO:F", opcode = Opcodes.GETFIELD))
	private float keyframe$cameraLastYaw(float yaw, @Local Entity entity) {
		return Puppet.cameraLastYaw(entity, yaw);
	}

	@ModifyExpressionValue(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;xRotO:F", opcode = Opcodes.GETFIELD))
	private float keyframe$cameraLastPitch(float pitch, @Local Entity entity) {
		return Puppet.cameraLastPitch(entity, pitch);
	}

	@WrapWithCondition(method = "render(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PostChain;process(F)V"))
	private boolean keyframe$skipPreviewPostChain(PostChain chain, float tickDelta) {
		return !Keyframe.INSTANCE.getPreviewing();
	}

	@WrapOperation(
		method = "render(FJ)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;render(F)V")
	)
	private void keyframe$fitHud(Gui gui, float tickDelta, Operation<Void> original) {
		PreviewFrame.fitGui(() -> {
			if (Export.renderHud()) original.call(gui, tickDelta);
			else Minecraft.getInstance().gameRenderer.setupGuiState();
			TitleOverlay.draw();
		});
	}

	@WrapOperation(
		method = "render(FJ)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;render(IIF)V")
	)
	private void keyframe$replayCursor(Screen screen, int mouseX, int mouseY, float tickDelta, Operation<Void> original) {
		DeltaTracker deltaTracker = new DeltaTracker(tickDelta);
		Recorder.INSTANCE.writeCursor(deltaTracker);
		CursorSample cursor = ScreenReplay.cursor(deltaTracker);
		if (cursor == null) {
			ScreenReplay.drawPreview(deltaTracker);
			ScreenReplay.drawPreviewToasts();
			original.call(screen, mouseX, mouseY, tickDelta);
		} else {
			ScreenReplay.aim(screen, cursor);
			try {
				original.call(screen, cursor.getMouseX(), cursor.getMouseY(), tickDelta);
			} catch (RuntimeException e) {
				ScreenReplay.INSTANCE.drop(e);
			}
			ScreenReplay.drawCursorOver(screen, cursor);
		}
	}
}
*///?}
