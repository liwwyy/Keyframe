package org.polyfrost.keyframe

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.keyframe.editor.MAX_FRAME_RATE
import org.polyfrost.keyframe.editor.MIN_FRAME_RATE
import org.polyfrost.keyframe.editor.clampFrameRate
import org.polyfrost.keyframe.editor.settingsVersion
import org.polyfrost.keyframe.export.ColorFormat
import org.polyfrost.keyframe.export.Container
import org.polyfrost.keyframe.export.ExportSettings
import org.polyfrost.keyframe.export.SizeTarget
import org.polyfrost.keyframe.export.VideoEncoder
import org.polyfrost.keyframe.export.bestEncoder
import org.polyfrost.keyframe.playback.ScreenReplay
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.recording.ShadowReplay
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle
import org.polyfrost.oneconfig.api.config.v1.annotations.Number as NumberOption
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.OptionWidgets
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind

object KeyframeConfig : Config("keyframe-standalone.json", "assets/keyframe/icon.svg", "Keyframe", Category.UTILITY) {
	@MasterToggle
	var enabled = true

	@NumberOption(title = "Width", unit = "px", min = 2f, max = 16384f, category = "Export")
	var width = 1920

	@NumberOption(title = "Height", unit = "px", min = 2f, max = 16384f, category = "Export")
	var height = 1080

	@NumberOption(title = "Frame rate", unit = "fps", min = MIN_FRAME_RATE.toFloat(), max = MAX_FRAME_RATE.toFloat(), category = "Export")
	var fps = 60

	@NumberOption(title = "Keyframe interval", description = "Longest gap between keyframes. Lower seeks faster, higher makes smaller files", unit = "s", min = 0.1f, max = 60f, category = "Export")
	var keyframeInterval = 2f

	@Switch(title = "Pick encoder automatically", description = "Uses the fastest encoder that works on this PC with the chosen file type and color format", category = "Export")
	var autoEncoder = true

	@Dropdown(
		title = "Encoder",
		description = "Encoders that do not work on this PC are hidden",
		options = ["H.264 (x264)", "HEVC (x265)", "AV1 (SVT-AV1)", "VP9", "H.264 (NVENC)", "HEVC (NVENC)", "AV1 (NVENC)", "H.264 (AMF)", "HEVC (AMF)", "H.264 (Quick Sync)", "HEVC (Quick Sync)", "H.264 (VAAPI)", "HEVC (VAAPI)", "H.264 (VideoToolbox)", "HEVC (VideoToolbox)", "AV1 (VAAPI)", "ProRes", "FFV1"],
		category = "Export",
	)
	var encoder = VideoEncoder.X264

	@NumberOption(title = "Quality", description = "Lower is better. The scale depends on the encoder, and ProRes and FFV1 ignore it", min = 0f, max = 63f, category = "Export")
	var quality = 18

	@Dropdown(
		title = "Color format",
		description = "4:2:0 8-bit plays almost everywhere",
		options = ["4:2:0 8-bit", "4:2:2 8-bit", "4:4:4 8-bit", "4:2:0 10-bit", "4:2:2 10-bit", "4:4:4 10-bit"],
		category = "Export",
	)
	var colorFormat = ColorFormat.YUV420

	@Dropdown(title = "File type", options = ["MP4", "MKV", "MOV", "WebM"], category = "Export")
	var container = Container.MP4

	@Dropdown(
		title = "File size",
		description = "Aims the whole video at a size you can upload. Lower sizes look worse on long videos",
		options = ["Best quality", "20 MB (Discord)", "50 MB (Nitro Basic)", "100 MB (Boosted Server)", "1 GB (Nitro)"],
		category = "Export",
	)
	var sizeTarget = SizeTarget.BEST

	@Switch(title = "Motion blur", description = "Blends several rendered frames into each video frame, like a real camera. Exports take longer", category = "Export", subcategory = "Motion blur")
	var motionBlur = false

	@NumberOption(title = "Blur samples", description = "Frames rendered for each video frame. More is smoother but slower to export", min = 2f, max = 32f, category = "Export", subcategory = "Motion blur")
	var blurSamples = 8

	@NumberOption(title = "Shutter angle", description = "How much of each frame's motion is blended. 180° looks like film, 360° blurs the most", unit = "°", min = 15f, max = 360f, category = "Export", subcategory = "Motion blur")
	var shutterAngle = 180

	@Text(title = "Output folder", description = "Empty saves to keyframe/exports", category = "Export")
	var outputFolder = ""

	@Switch(title = "Export game sound", description = "Uses your volume sliders. Music is picked during the export, so it can differ from the recording", category = "Export")
	var audio = true

	@Switch(title = "Show HUD and hand", category = "Export")
	var hud = true

	@Switch(title = "Show chat", category = "Export", subcategory = "Replay view")
	var showChat = true

	@Switch(title = "Show scoreboard", category = "Export", subcategory = "Replay view")
	var showScoreboard = true

	@Switch(title = "Show boss bars", category = "Export", subcategory = "Replay view")
	var showBossBars = true

	@Switch(title = "Show titles", category = "Export", subcategory = "Replay view")
	var showTitles = true

	@Switch(title = "Show action bar", category = "Export", subcategory = "Replay view")
	var showActionBar = true

	@Switch(title = "Show hotbar", description = "Also hides health, hunger and experience", category = "Export", subcategory = "Replay view")
	var showHotbar = true

	@Switch(title = "Show name tags", category = "Export", subcategory = "Replay view")
	var showNameTags = true

	@Switch(title = "Show particles", description = "Particles that already exist stay until they fade", category = "Export", subcategory = "Replay view")
	var showParticles = true

	@Switch(title = "Show preview while exporting", description = "Off shows only the status text", category = "Export")
	var preview = true

	@Text(title = "Extra ffmpeg arguments", description = "Added after the options above, so they can override them", category = "Export")
	var extraArgs = ""

	@Text(title = "ffmpeg path", description = "Empty uses your system ffmpeg if it can encode on the GPU, and otherwise installs one", category = "Export")
	var ffmpegPath = ""

	@Switch(title = "Free camera collision", description = "Stops the free camera from flying through blocks", category = "Editor")
	var freeCameraCollision = false

	@Switch(title = "Keep recording through the main menu", description = "Leaving a server doesn't finish the recording, so the main menu and the next server you join end up in the same replay", category = "Recording")
	var recordMainMenu = true

	@Switch(title = "Record voice chat", description = "Saves what you hear and say in Simple Voice Chat and PolyPlus party voice", category = "Recording")
	var recordVoice = true

	@Switch(title = "Record microphone", description = "Saves your default microphone as its own track", category = "Recording")
	var recordMicrophone = false

	@Keybind(title = "Toggle recording", description = "Starts or stops recording. Works on the title screen, where it finishes the recording", category = "Recording")
	var recordKey: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_F9).name("Toggle recording").category("Keyframe").inScreens()
		.action(unlessTyping(Recorder::toggle)).register()

	@Switch(title = "Shadow Replay", description = "Lets you save the last few seconds at any time, even when you are not recording", category = "Shadow Replay")
	var shadowReplay = true

	@Keybind(title = "Save Shadow Replay", description = "Saves the last few seconds as a clip, using your clip length. Tap twice to save twice as much", category = "Shadow Replay")
	var saveKey: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_F8).name("Save Shadow Replay").category("Keyframe").inScreens()
		.action(unlessTyping(ShadowReplay::saveLast)).register()

	@Keybind(title = "Save last 15 seconds", description = "Saves the last 15 seconds as a clip, ignoring your clip length", category = "Shadow Replay")
	var save15Key: OneConfigKeybind = KeybindHelper.builder().name("Save last 15 seconds").category("Keyframe").inScreens()
		.action(unlessTyping { ShadowReplay.save(15) }).register()

	@Keybind(title = "Save last 30 seconds", description = "Saves the last 30 seconds as a clip, ignoring your clip length", category = "Shadow Replay")
	var save30Key: OneConfigKeybind = KeybindHelper.builder().name("Save last 30 seconds").category("Keyframe").inScreens()
		.action(unlessTyping { ShadowReplay.save(30) }).register()

	@Keybind(title = "Pause Shadow Replay", description = "Stops Shadow Replay from keeping the last few seconds. Press again to resume", category = "Shadow Replay")
	var pauseKey: OneConfigKeybind = KeybindHelper.builder().name("Pause Shadow Replay").category("Keyframe").inScreens()
		.action(unlessTyping(ShadowReplay::togglePause)).register()

	@Keybind(title = "Add marker", description = "Adds a marker to the timeline so you can find this moment later", category = "Shadow Replay")
	var markerKey: OneConfigKeybind = KeybindHelper.builder().name("Add marker").category("Keyframe").inScreens()
		.action(unlessTyping(ShadowReplay::addMarker)).register()

	@Slider(title = "Clip length", description = "Seconds of gameplay in each clip", min = 5f, max = 120f, step = 5f, category = "Shadow Replay")
	var clipLength = 30

	@Switch(title = "Notify when a clip is saved", category = "Shadow Replay")
	var clipNotifications = true

	@Text(title = "Clips folder", description = "Empty saves to keyframe/clips", category = "Shadow Replay")
	var clipsFolder = ""

	@Keybind(title = "Save highlight", description = "Keeps the highlight clip Keyframe just offered", category = "Shadow Replay", subcategory = "Highlights")
	var acceptHighlightKey: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_Y).name("Save highlight").category("Keyframe").inScreens()
		.action(unlessTyping(ShadowReplay::acceptOffer)).register()

	@Keybind(title = "Skip highlight", description = "Throws away the highlight clip Keyframe just offered", category = "Shadow Replay", subcategory = "Highlights")
	var declineHighlightKey: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_N).name("Skip highlight").category("Keyframe").inScreens()
		.action(unlessTyping(ShadowReplay::declineOffer)).register()

	@Slider(title = "Seconds after highlight", description = "How much of each highlight clip comes after the event", min = 0f, max = 15f, step = 1f, category = "Shadow Replay", subcategory = "Highlights")
	var afterHighlight = 3

	@Switch(title = "Clip combos", category = "Shadow Replay", subcategory = "Highlights")
	var clipCombos = true

	@Slider(title = "Combo hits", description = "Hits in a row that count as a combo", min = 3f, max = 20f, step = 1f, category = "Shadow Replay", subcategory = "Highlights")
	var comboHits = 5

	@Switch(title = "Clip kills", category = "Shadow Replay", subcategory = "Highlights")
	var clipKills = true

	@Switch(title = "Clip bed breaks", category = "Shadow Replay", subcategory = "Highlights")
	var clipBeds = false

	init {
		addCallback<Boolean>("enabled") {
			if (!it) Recorder.finish(wait = false)
			false
		}
		addCallback<VideoEncoder>("encoder") {
			if (colorFormat !in it.formats) setOption("colorFormat") { colorFormat = it.formats.first() }
			if (container !in it.codec.containers) setOption("container") { container = it.codec.containers.first() }
			false
		}
		addCallback<Boolean>("autoEncoder") { pickEncoder(auto = it); false }
		addCallback<Container>("container") { pickEncoder(container = it); false }
		addCallback<ColorFormat>("colorFormat") { pickEncoder(colorFormat = it); false }
		addCallback<SizeTarget>("sizeTarget") { pickEncoder(sizeTarget = it); false }
		listOf(
			"width", "height", "fps", "keyframeInterval", "autoEncoder", "encoder", "quality", "colorFormat", "container", "sizeTarget",
			"motionBlur", "blurSamples", "shutterAngle", "outputFolder", "audio", "hud", "showChat", "showScoreboard", "showBossBars",
			"showTitles", "showActionBar", "showHotbar", "showNameTags", "showParticles", "preview", "extraArgs", "ffmpegPath",
		).forEach { hideIf(it) { true } }
	}

	@OptIn(ExperimentalOneConfigUiApi::class)
	private fun setOption(name: String, set: () -> Unit) {
		set()
		OptionWidgets.refresh(getTree().getProp(name))
		settingsVersion++
	}

	val frameRate: Int get() = clampFrameRate(fps)

	@Transient
	private var supportedEncoders = emptyList<VideoEncoder>()

	@OptIn(ExperimentalOneConfigUiApi::class)
	fun limitEncoders(supported: List<VideoEncoder>) {
		supportedEncoders = supported
		val property = getTree().getProp("encoder")
		val labels = property.getMetadata<Array<String>>("options")!!
		property.addMetadata("optionValues", supported)
		property.addMetadata("optionLabels", supported.map { labels[it.ordinal] })
		if (encoder !in supported) encoder = supported.first()
		pickEncoder()
		OptionWidgets.refresh(property)
		settingsVersion++
	}

	private fun pickEncoder(auto: Boolean = autoEncoder, container: Container = this.container, colorFormat: ColorFormat = this.colorFormat, sizeTarget: SizeTarget = this.sizeTarget) {
		if (!auto) return
		val best = bestEncoder(supportedEncoders, container, colorFormat, sizeTarget != SizeTarget.BEST) ?: return
		if (best != encoder) setOption("encoder") { encoder = best }
	}

	fun chosenEncoder(): VideoEncoder =
		if (autoEncoder) bestEncoder(supportedEncoders, container, colorFormat, sizeTarget != SizeTarget.BEST) ?: encoder else encoder

	fun exportSettings(): ExportSettings {
		val exports = FabricLoader.getInstance().gameDir.resolve(outputFolder.trim().ifEmpty { "keyframe/exports" })
		return ExportSettings(
			width, height, frameRate, keyframeInterval, chosenEncoder(), quality, colorFormat, container, extraArgs, audio, hud, preview, ffmpegPath, exports, autoEncoder,
			blurSamples = if (motionBlur) Math.clamp(blurSamples.toLong(), 2, 32) else 1,
			shutter = Math.clamp(shutterAngle.toLong(), 15, 360) / 360f,
		)
	}
}

private fun unlessTyping(action: () -> Unit) = Runnable { if (!ScreenReplay.typing) action() }
