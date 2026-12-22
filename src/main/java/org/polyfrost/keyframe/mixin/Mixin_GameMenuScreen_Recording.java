package org.polyfrost.keyframe.mixin;

//? if 1.8.9 {
/*import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import org.polyfrost.keyframe.recording.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
abstract class Mixin_GameMenuScreen_Recording extends Screen {
	@Unique
	private static final int RECORD_BUTTON = 0x4B47;

	@Unique
	private static final int PAUSE_BUTTON = 0x4B48;

	@Unique
	private static final int CANCEL_BUTTON = 0x4B49;

	@Inject(method = "init", at = @At("TAIL"))
	private void keyframe$addRecordButton(CallbackInfo ci) {
		if (!Recorder.INSTANCE.getWriting()) return;
		this.buttons.add(new Button(RECORD_BUTTON, this.width / 2 + 104, this.height / 4 + 32, 20, 20, Recorder.INSTANCE.getRecording() ? "■" : "§c●"));
		if (!Recorder.INSTANCE.getRecording()) return;
		this.buttons.add(new Button(PAUSE_BUTTON, this.width / 2 + 128, this.height / 4 + 32, 20, 20, Recorder.INSTANCE.getPaused() ? "▶" : "||"));
		this.buttons.add(new Button(CANCEL_BUTTON, this.width / 2 + 152, this.height / 4 + 32, 20, 20, "✕"));
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void keyframe$renderRecordTooltip(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		for (Button button : this.buttons) {
			if (!button.isHovered()) continue;
			if (button.id == RECORD_BUTTON) this.renderTooltip(Recorder.INSTANCE.getRecording() ? "Stop Recording" : "Start Recording", mouseX, mouseY);
			if (button.id == PAUSE_BUTTON) this.renderTooltip(Recorder.INSTANCE.getPaused() ? "Resume Recording" : "Pause Recording", mouseX, mouseY);
			if (button.id == CANCEL_BUTTON) this.renderTooltip("Cancel Recording", mouseX, mouseY);
		}
	}

	@Inject(method = "buttonClicked", at = @At("HEAD"))
	private void keyframe$toggleRecording(Button button, CallbackInfo ci) {
		if (button.id == RECORD_BUTTON) Recorder.INSTANCE.toggle();
		else if (button.id == PAUSE_BUTTON) Recorder.INSTANCE.togglePause();
		else if (button.id == CANCEL_BUTTON) Recorder.INSTANCE.cancel();
		else return;
		this.minecraft.setScreen(null);
	}
}
*///?}
