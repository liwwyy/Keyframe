package org.polyfrost.keyframe

import net.fabricmc.api.ClientModInitializer
import org.polyfrost.keyframe.editor.Editor
import org.polyfrost.keyframe.editor.EditorExport
import org.polyfrost.keyframe.recording.Highlights
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.recording.RecordingHud
//? if >=1.21.1 {
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractStringWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component
//? if <26.2 {
/*import org.polyfrost.keyframe.compat.toggle
*///?}
//? if >=1.21.1 <26.2 {
/*import org.polyfrost.keyframe.compat.screen
import org.polyfrost.keyframe.compat.setScreen
*///?}
//? if >=1.21.11 <26.2 {
/*import org.polyfrost.keyframe.compat.map
*///?}
//?}

object KeyframeMod : ClientModInitializer {
	const val MOD_ID: String = "keyframe"

	override fun onInitializeClient() {
		KeyframeConfig.preload()
		RecordingHud.register(KeyframeConfig.id) { Recorder.recording && !Recorder.paused }
		Channels.install()
		//? if >=1.21.1 {
		Highlights.register()
		ClientLifecycleEvents.CLIENT_STOPPING.register { Recorder.finish() }
		ClientTickEvents.END_CLIENT_TICK.register {
			Editor.tick()
			EditorExport.tick()
		}
		ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
			if (screen is TitleScreen && KeyframeConfig.enabled) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("Edit")) { Editor.open() }.bounds(4, 4, 60, 20).build())
			}
			if (screen is PauseScreen && screen.showsPauseMenu() && Recorder.writing) {
				val widgets = Screens.getWidgets(screen)
				val menu = widgets.filter { it !is AbstractStringWidget }
				val right = menu.maxOfOrNull { it.right } ?: return@register
				val rows = menu.filter { it.right == right }.map { it.y }.distinct().sorted()
				val recording = Recorder.recording
				val y = rows[if (rows.size >= 4) 1 else 0]
				fun add(index: Int, label: String, tooltip: String, action: () -> Unit) {
					widgets.add(Button.builder(Component.literal(label)) {
						action()
						Minecraft.getInstance().gui.setScreen(null)
					}.bounds(right + 4 + index * 24, y, 20, 20).tooltip(Tooltip.create(Component.literal(tooltip))).build())
				}
				add(0, if (recording) "■" else "§c●", if (recording) "Stop Recording" else "Start Recording", Recorder::toggle)
				if (recording) {
					add(1, if (Recorder.paused) "▶" else "||", if (Recorder.paused) "Resume Recording" else "Pause Recording", Recorder::togglePause)
					add(2, "✕", "Cancel Recording", Recorder::cancel)
				}
			}
		}
		//?}
	}
}
