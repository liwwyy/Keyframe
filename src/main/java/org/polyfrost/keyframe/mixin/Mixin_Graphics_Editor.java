package org.polyfrost.keyframe.mixin;

//? if >1.8.9 {
//? if >=1.21.11 {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fc;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiGraphicsExtractor.class)
abstract class Mixin_Graphics_Editor {
	//? if >=26.1 {
	@Unique private static final String ENTITY = "entity";
	@Unique private static final String BOOK = "book";
	//?} else {
	/*@Unique private static final String ENTITY = "submitEntityRenderState";
	@Unique private static final String BOOK = "submitBookModelRenderState";
	*///?}

	@WrapWithCondition(
		method = "blurBeforeThisStratum",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;blurBeforeThisStratum()V")
	)
	private boolean keyframe$skipPreviewBlur(GuiRenderState state) {
		return !ScreenReplay.INSTANCE.getExtractingPreview();
	}

	@ModifyVariable(method = ENTITY, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float keyframe$previewEntityScale(float scale) {
		return ScreenReplay.INSTANCE.getExtractingPreview() ? scale * keyframe$pose().m11() : scale;
	}

	@ModifyVariable(method = ENTITY, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int keyframe$previewEntityX0(int x) {
		return keyframe$previewX(x);
	}

	@ModifyVariable(method = ENTITY, at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private int keyframe$previewEntityY0(int y) {
		return keyframe$previewY(y);
	}

	@ModifyVariable(method = ENTITY, at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int keyframe$previewEntityX1(int x) {
		return keyframe$previewX(x);
	}

	@ModifyVariable(method = ENTITY, at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private int keyframe$previewEntityY1(int y) {
		return keyframe$previewY(y);
	}

	@ModifyVariable(method = BOOK, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float keyframe$previewBookScale(float scale) {
		float poseScale = ScreenReplay.INSTANCE.getExtractingPreview() ? keyframe$pose().m11() : 1f;
		ScreenReplay.bookScale = poseScale;
		return scale * poseScale;
	}

	@ModifyVariable(method = BOOK, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int keyframe$previewBookX0(int x) {
		return keyframe$previewX(x);
	}

	@ModifyVariable(method = BOOK, at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private int keyframe$previewBookY0(int y) {
		return keyframe$previewY(y);
	}

	@ModifyVariable(method = BOOK, at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int keyframe$previewBookX1(int x) {
		return keyframe$previewX(x);
	}

	@ModifyVariable(method = BOOK, at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private int keyframe$previewBookY1(int y) {
		return keyframe$previewY(y);
	}

	@Unique
	private int keyframe$previewX(int x) {
		if (!ScreenReplay.INSTANCE.getExtractingPreview()) return x;
		Matrix3x2fc pose = keyframe$pose();
		return Math.round(pose.m00() * x + pose.m20());
	}

	@Unique
	private int keyframe$previewY(int y) {
		if (!ScreenReplay.INSTANCE.getExtractingPreview()) return y;
		Matrix3x2fc pose = keyframe$pose();
		return Math.round(pose.m11() * y + pose.m21());
	}

	@Unique
	private Matrix3x2fc keyframe$pose() {
		return ((GuiGraphicsExtractor) (Object) this).pose();
	}
}
//?}
//?}
