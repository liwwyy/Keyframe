@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.keyframe.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.KeyframeConfig
import org.polyfrost.keyframe.playback.DAY_TICKS
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.Chip
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.NumberField
import org.polyfrost.oneconfig.api.ui.v1.components.Slider
import org.polyfrost.oneconfig.api.ui.v1.components.fadingEdges
import org.polyfrost.oneconfig.api.ui.v1.components.onClick
import org.polyfrost.oneconfig.api.ui.v1.components.rememberInteractionSource
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import kotlin.math.roundToInt

private val FADES = listOf(0 to "Off", 10 to "0.5s", 20 to "1s", 40 to "2s")
private const val MAX_TITLE_LENGTH = 80
private const val TITLE_HEIGHT_STEP = 0.005f
private val TITLE_COLORS = listOf(
	TITLE_WHITE to "White",
	0xFFFFFF55.toInt() to "Yellow",
	0xFFFFAA00.toInt() to "Gold",
	0xFFFF5555.toInt() to "Red",
	0xFF55FF55.toInt() to "Green",
	0xFF55FFFF.toInt() to "Aqua",
	0xFF5555FF.toInt() to "Blue",
	0xFFFF55FF.toInt() to "Pink",
	0xFF000000.toInt() to "Black",
)
private val MENU_WIDTH = 190.dp
private val MENU_ITEM_HEIGHT = 28.dp
private const val MAX_TRACK_VOLUME = 2f
private const val TRACK_VOLUME_STEP = 0.05f
private const val WORLD_LIMIT = 30_000_000f
private const val ANGLE_LIMIT = 3600f
private const val TIME_OF_DAY_STEP = 250
private val TIMES_OF_DAY = listOf(0 to "Sunrise", 6000 to "Noon", 12000 to "Sunset", 18000 to "Midnight")

internal val inspecting: Boolean get() = Editor.selected != null || Editor.selectedTitle != null || Editor.selectedKey != null

@Composable
internal fun ColumnScope.Inspector() {
	val clipIndex = Editor.selected
	val titleIndex = Editor.selectedTitle
	val clip = clipIndex?.let(Editor.clips::getOrNull)
	val title = titleIndex?.let(Editor.titles::getOrNull)
	val keyRef = Editor.selectedKey
	val key = keyRef?.let(Editor::cameraKey)
	Row(Modifier.fillMaxWidth().padding(bottom = PANEL_GAP), verticalAlignment = Alignment.CenterVertically) {
		Label(
			when {
				clip != null -> Editor.label(clip, clipIndex)
				title != null -> "Title"
				key != null -> "Camera keyframe"
				else -> ""
			},
			Modifier.weight(1f),
			size = 15.sp,
			weight = FontWeight.SemiBold,
		)
		PanelIcon("close", "Close") {
			Editor.selected = null
			Editor.selectedTitle = null
			Editor.selectedKey = null
		}
	}
	val scroll = rememberScrollState()
	Column(Modifier.weight(1f).fadingEdges(scroll, OneConfigTheme.current.sidebarBackground).verticalScroll(scroll).padding(bottom = 12.dp)) {
		when {
			clip != null -> ClipInspector(clipIndex, clip)
			title != null -> key(titleIndex) { TitleInspector(titleIndex, title) }
			key != null -> key(keyRef) { KeyInspector(keyRef, key) }
		}
	}
}

@Composable
private fun ClipInspector(index: Int, clip: TimelineClip) {
	val info = Editor.info(clip)
	Label(info?.let(Editor::label) ?: clip.file, color = muted(), size = 12.sp)
	Label("${formatTimecode(clip.duration)} long", color = muted(), size = 11.sp)
	SmallHeading("Speed")
	ChipRow {
		SPEEDS.forEach { speed -> Chip(formatSpeed(speed), clip.speed == speed, { Editor.changeClip(index) { it.copy(speed = speed) } }) }
	}
	SmallHeading("Fade in")
	FadeChips(clip.fadeIn) { ticks -> Editor.changeClip(index) { it.copy(fadeIn = ticks) } }
	SmallHeading("Fade out")
	FadeChips(clip.fadeOut) { ticks -> Editor.changeClip(index) { it.copy(fadeOut = ticks) } }
	if (index < Editor.clips.lastIndex) {
		SmallHeading("Blend into the next clip")
		FadeChips(clip.crossfade) { ticks -> Editor.changeClip(index) { it.copy(crossfade = ticks) } }
	}
	val tracks = info?.tracks.orEmpty()
	if (tracks.isNotEmpty()) {
		SmallHeading("Audio tracks")
		tracks.forEach { track -> key(track) { TrackVolume(index, clip, track) } }
	}
	SmallHeading("Camera")
	val keys = clip.shownCamera.size
	Label(
		when (keys) {
			0 -> "Shows what the player saw. Press F to fly the camera and I to save a keyframe. Press I without flying to switch back to the player's view."
			1 -> "Holds 1 keyframe for the whole clip. Add another to move the camera."
			else -> "Follows a path through $keys keyframes."
		},
		color = muted(),
		size = 11.sp,
		lines = 3,
	)
	if (clip.camera.isNotEmpty()) {
		ChipRow {
			CameraEase.entries.forEach { ease -> Chip(ease.label, clip.cameraEase == ease, { Editor.changeClip(index) { it.copy(cameraEase = ease) } }) }
		}
		ActionButton("Use the player's view", "eye", Modifier.padding(top = 6.dp)) { Editor.clearCamera(index) }
	}
	SmallHeading("Time of day")
	ChipRow {
		Chip("Recorded", clip.timeOfDay == null, { Editor.changeClip(index) { it.copy(timeOfDay = null) } })
		TIMES_OF_DAY.forEach { (ticks, label) -> Chip(label, clip.timeOfDay == ticks, { Editor.changeClip(index) { it.copy(timeOfDay = ticks) } }) }
	}
	clip.timeOfDay?.let { TimeOfDaySlider(index, it) }
	settingsVersion
	if (KeyframeConfig.motionBlur) {
		SmallHeading("Motion blur")
		ChipRow {
			Chip("On", !clip.skipBlur, { Editor.changeClip(index) { it.copy(skipBlur = false) } })
			Chip("Off", clip.skipBlur, { Editor.changeClip(index) { it.copy(skipBlur = true) } })
		}
	}
	Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(PANEL_GAP)) {
		ActionButton("Duplicate", "copy-plus") { Editor.duplicate(index) }
		ActionButton("Delete", "trash") { Editor.deleteSelected() }
	}
}

@Composable
private fun TimeOfDaySlider(index: Int, saved: Int) {
	var ticks by remember(saved) { mutableStateOf(saved.toFloat()) }
	Slider(
		ticks,
		{ ticks = it },
		Modifier.fillMaxWidth().padding(top = 6.dp),
		range = 0f..(DAY_TICKS - TIME_OF_DAY_STEP).toFloat(),
		step = TIME_OF_DAY_STEP.toFloat(),
		valueText = { formatTimeOfDay(it.roundToInt()) },
		onValueChangeFinished = { Editor.changeClip(index) { it.copy(timeOfDay = ticks.roundToInt()) } },
	)
}

private fun formatTimeOfDay(ticks: Int): String {
	val minutes = (ticks + DAY_TICKS / 4) % DAY_TICKS * 60 / 1000
	return "%02d:%02d".format(minutes / 60, minutes % 60)
}

@Composable
private fun TrackVolume(index: Int, clip: TimelineClip, track: String) {
	val saved = clip.volumes[track] ?: 1f
	var volume by remember(saved) { mutableStateOf(saved) }
	Slider(
		volume,
		{ volume = it },
		Modifier.fillMaxWidth().padding(bottom = 6.dp),
		range = 0f..MAX_TRACK_VOLUME,
		step = TRACK_VOLUME_STEP,
		label = track,
		valueText = { "${(it * 100).roundToInt()}%" },
		onValueChangeFinished = { Editor.changeClip(index) { it.copy(volumes = it.volumes + (track to volume)) } },
	)
}

@Composable
private fun FadeChips(current: Int, onPick: (Int) -> Unit) {
	ChipRow {
		FADES.forEach { (ticks, label) -> Chip(label, current == ticks, { onPick(ticks) }) }
	}
}

@Composable
private fun TitleSlider(index: Int, value: Float, range: ClosedFloatingPointRange<Float>, label: String, valueText: (Float) -> String, step: Float = 0f, change: TimelineTitle.(Float) -> TimelineTitle) {
	var before by remember { mutableStateOf<List<TimelineTitle>?>(null) }
	Slider(
		value,
		{ next ->
			if (before == null) before = Editor.titles
			Editor.previewTitles(Editor.titles.toMutableList().apply { set(index, this[index].change(next)) })
		},
		Modifier.fillMaxWidth().padding(top = 8.dp),
		range = range,
		step = step,
		label = label,
		valueText = valueText,
		onValueChangeFinished = {
			before?.let(Editor::finishTitleEdit)
			before = null
		},
	)
}

@Composable
private fun TitleInspector(index: Int, title: TimelineTitle) {
	SmallHeading("Text")
	var before by remember { mutableStateOf<List<TimelineTitle>?>(null) }
	DisposableEffect(Unit) { onDispose { before?.let(Editor::finishTitleEdit) } }
	TextInput(
		title.text,
		Modifier.fillMaxWidth(),
		filter = { it.take(MAX_TITLE_LENGTH) },
		onChange = { text ->
			if (before == null) before = Editor.titles
			Editor.previewTitles(Editor.titles.toMutableList().apply { set(index, this[index].copy(text = text)) })
		},
	) { text ->
		before?.let(Editor::finishTitleEdit)
		before = null
		text
	}
	SmallHeading("Position")
	TitleSlider(index, title.x, 0f..1f, "X", { "${(it * 100).roundToInt()}%" }) { copy(x = it) }
	TitleSlider(index, title.y, 0f..1f, "Y", { "${(it * 100).roundToInt()}%" }) { copy(y = it) }
	TitleSlider(index, title.height, TITLE_HEIGHTS, "Size", { "${(it / DEFAULT_TITLE_HEIGHT * 100).roundToInt()}%" }, TITLE_HEIGHT_STEP) { copy(height = it) }
	SmallHeading("Background")
	ChipRow {
		TitleBackground.entries.forEach { bg -> Chip(bg.label, title.background == bg, { Editor.changeTitle(index) { it.copy(background = bg) } }) }
	}
	SmallHeading("Color")
	ChipRow {
		TITLE_COLORS.forEach { (color, label) -> Chip(label, title.color == color, { Editor.changeTitle(index) { it.copy(color = color) } }) }
	}
	Label(
		"Shows from ${formatTimecode(title.start)} for ${formatTimecode(title.end - title.start)}. Drag it on the timeline to move it.",
		Modifier.padding(top = 12.dp),
		muted(),
		11.sp,
		lines = 3,
	)
	Row(Modifier.padding(top = 16.dp)) {
		ActionButton("Delete", "trash") { Editor.deleteSelected() }
	}
}

@Composable
private fun KeyInspector(ref: KeyRef, key: CameraKey) {
	val pose = key.pose
	Label("At ${Editor.keyTime(ref)?.let(::formatTimecode) ?: "?"}", color = muted(), size = 12.sp)
	if (key.player) {
		Label(
			"Switches to the player's view here. The next keyframe switches the free camera back on.",
			Modifier.padding(top = 8.dp),
			muted(),
			11.sp,
			lines = 3,
		)
		EaseChips(ref, key)
		Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(PANEL_GAP)) {
			ActionButton("Use this view", "eye") { Editor.setKeyToView(ref) }
			ActionButton("Delete", "trash") { Editor.deleteSelected() }
		}
		return
	}
	SmallHeading("Position")
	Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
		PoseField("X", pose.x.toFloat(), -WORLD_LIMIT..WORLD_LIMIT, 2, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(x = v.toDouble())) } }
		PoseField("Y", pose.y.toFloat(), -WORLD_LIMIT..WORLD_LIMIT, 2, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(y = v.toDouble())) } }
		PoseField("Z", pose.z.toFloat(), -WORLD_LIMIT..WORLD_LIMIT, 2, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(z = v.toDouble())) } }
	}
	SmallHeading("Rotation")
	Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
		PoseField("Yaw", pose.yaw, -ANGLE_LIMIT..ANGLE_LIMIT, 1, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(yaw = v)) } }
		PoseField("Pitch", pose.pitch, -90f..90f, 1, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(pitch = v)) } }
		PoseField("Tilt", pose.roll, -180f..180f, 1, Modifier.weight(1f)) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(roll = v)) } }
	}
	SmallHeading("Field of view")
	PoseField("FOV", pose.fov, MIN_FOV..MAX_FOV, 0, Modifier.fillMaxWidth()) { v -> Editor.changeCameraKey(ref) { it.copy(pose = it.pose.copy(fov = v)) } }
	EaseChips(ref, key)
	Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(PANEL_GAP)) {
		ActionButton("Use this view", "eye") { Editor.setKeyToView(ref) }
		ActionButton("Delete", "trash") { Editor.deleteSelected() }
	}
	Label(
		"Use this view copies what the preview shows right now, so fly there first.",
		Modifier.padding(top = 8.dp),
		muted(),
		11.sp,
		lines = 3,
	)
}

@Composable
private fun EaseChips(ref: KeyRef, key: CameraKey) {
	SmallHeading("Easing to the next keyframe")
	ChipRow {
		KeyEase.entries.forEach { ease -> Chip(ease.label, key.ease == ease, { Editor.changeCameraKey(ref) { it.copy(ease = ease) } }) }
	}
}

@Composable
private fun PoseField(label: String, value: Float, range: ClosedFloatingPointRange<Float>, decimals: Int, modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
	Column(modifier) {
		Label(label, color = muted(), size = 11.sp)
		NumberField(value, onChange, Modifier.fillMaxWidth(), range = range, step = if (decimals == 0) 1f else 0.1f, decimals = decimals, commitOnType = false)
	}
}

private class MenuEntry(val label: String, val icon: String?, val enabled: Boolean = true, val action: () -> Unit)

private fun entries(menu: ContextMenu): List<MenuEntry> = when {
	menu.clip != null -> {
		val clip = Editor.clips.getOrNull(menu.clip)
		listOfNotNull(
			MenuEntry("Split here", "scissors") { Editor.cutAt(menu.time) },
			MenuEntry("Duplicate", "copy-plus") { Editor.duplicate(menu.clip) },
			MenuEntry("Copy", "copy") { Editor.copySelected() },
			MenuEntry("Delete", "trash") { Editor.deleteSelected() },
			clip?.let { MenuEntry("Show in folder", "folder") { Editor.reveal(Recorder.replayFile(it.file)) } },
		)
	}
	menu.title != null -> listOf(
		MenuEntry("Delete title", "trash") { Editor.deleteSelected() },
	)
	menu.key != null -> listOf(
		MenuEntry("Go to keyframe", KEYFRAME_ICON) { Editor.jumpToKey(menu.key) },
		MenuEntry("Use the current view", "eye") { Editor.setKeyToView(menu.key) },
		MenuEntry("Delete keyframe", "trash") { Editor.deleteSelected() },
	)
	else -> listOf(
		MenuEntry("Add a title here", "text") { Editor.addTitle(menu.time) },
		MenuEntry("Add a camera keyframe at the playhead", KEYFRAME_ICON, Editor.clips.isNotEmpty()) { Editor.addCameraKey() },
		MenuEntry("Paste", "clipboard", Editor.canPaste) { Editor.paste() },
		MenuEntry("Cut out menus", "eye-off", Editor.hasMenuTime) { Editor.removeMenus() },
		MenuEntry("Set export start here", null, Editor.clips.isNotEmpty()) { Editor.markIn(menu.time) },
		MenuEntry("Set export end here", null, Editor.clips.isNotEmpty()) { Editor.markOut(menu.time) },
		MenuEntry("Clear export range", null, Editor.project.range != null) { Editor.clearRange() },
	)
}

@Composable
internal fun ContextMenuLayer(menu: ContextMenu) {
	val theme = OneConfigTheme.current
	val items = entries(menu)
	BoxWithConstraints(Modifier.fillMaxSize().pointerInput(menu) { detectTapGestures { Editor.menu = null } }) {
		val density = LocalDensity.current
		val width = with(density) { MENU_WIDTH.toPx() }
		val height = with(density) { (MENU_ITEM_HEIGHT * items.size + 8.dp).toPx() }
		val x = minOf(menu.x, constraints.maxWidth - width).toInt()
		val y = minOf(menu.y, constraints.maxHeight - height).toInt()
		Column(
			Modifier.offset { IntOffset(x, y) }
				.width(MENU_WIDTH)
				.clip(theme.buttonShape)
				.background(theme.popupBackground)
				.border(1.dp, theme.borderColor, theme.buttonShape)
				.pointerInput(Unit) { detectTapGestures {} }
				.padding(4.dp),
		) {
			items.forEach { MenuItem(it) }
		}
	}
}

@Composable
private fun MenuItem(entry: MenuEntry) {
	val theme = OneConfigTheme.current
	val source = rememberInteractionSource()
	val hovered by source.collectIsHoveredAsState()
	val background by animateColorAsState(if (hovered && entry.enabled) theme.chipBackground else Color.Transparent)
	val color = if (entry.enabled) theme.textColor else theme.textColorSecondary
	Row(
		Modifier.fillMaxWidth()
			.height(MENU_ITEM_HEIGHT)
			.clip(theme.buttonShape)
			.background(background)
			.hoverable(source)
			.onClick(source, entry.enabled) {
				Editor.menu = null
				entry.action()
			}
			.padding(horizontal = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Box(Modifier.size(14.dp)) { if (entry.icon != null) Icon(entry.icon, null, Modifier.size(14.dp), color) }
		Label(entry.label, color = color, size = 12.sp)
	}
}
