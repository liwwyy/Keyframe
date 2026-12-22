package org.polyfrost.keyframe.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.TitleScreen
import org.polyfrost.keyframe.KeyframeMod
import org.polyfrost.keyframe.KeyframeConfig
//? if <1.21.1 {
/*import org.polyfrost.keyframe.compat.execute
import org.polyfrost.keyframe.compat.isWindowActive
import org.polyfrost.keyframe.compat.open
import org.polyfrost.keyframe.compat.tick
*///?}
//? if <26.2 {
/*import org.polyfrost.keyframe.compat.screen
import org.polyfrost.keyframe.compat.setScreen
*///?}
//? if >=1.21.11 <26.2 {
/*import org.polyfrost.keyframe.compat.map
*///?}
import org.polyfrost.keyframe.export.Export
import org.polyfrost.keyframe.export.Ffmpeg
import org.polyfrost.keyframe.export.PreviewTexture
import org.polyfrost.keyframe.export.SizeTarget
import org.polyfrost.keyframe.export.ffmpegInstallRoot
import org.polyfrost.keyframe.export.formatProblem
import org.polyfrost.keyframe.export.hideHome
import org.polyfrost.keyframe.playback.FreeCamera
import org.polyfrost.keyframe.playback.Keyframe
import org.polyfrost.keyframe.playback.LocalEvents
import org.polyfrost.keyframe.playback.Voice
import org.polyfrost.keyframe.recording.Clip
import org.polyfrost.keyframe.recording.HighlightKind
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.recording.RecordingInfo
import org.polyfrost.keyframe.recording.ReplayFile
import org.polyfrost.keyframe.recording.ReplayReader
import org.polyfrost.keyframe.recording.copyRecords
import org.polyfrost.keyframe.recording.decodeClip
import org.polyfrost.keyframe.recording.THUMBNAIL_TICKS
import org.polyfrost.keyframe.recording.recordedTime
import org.polyfrost.keyframe.recording.scanRecording
import org.polyfrost.keyframe.recording.thumbnailAt
import org.polyfrost.keyframe.recording.thumbnailFile
import org.polyfrost.keyframe.recording.Thumbnails
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.oneconfig.utils.v1.NetworkUtils
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.concurrent.thread
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension

private const val MAX_SHUTTLE = 8
private const val REVERSE_STEP_TICKS = TICKS_PER_SECOND / 2
internal const val MAX_ZOOM = 64f
private const val TITLE_TICKS = 3 * TICKS_PER_SECOND
private const val SWEEP_DELAY_TICKS = 2 * TICKS_PER_SECOND
private const val STUCK_TICKS = 10 * TICKS_PER_SECOND

private const val MENU_SOUND_TICKS = 3

data class ContextMenu(val x: Float, val y: Float, val clip: Int?, val title: Int?, val time: Int, val key: KeyRef? = null)

data class KeyRef(val clip: Int, val key: Int)

private data class EditorPrefs(val names: Map<String, String> = emptyMap(), val starred: List<String>? = null, val project: String? = null)

private const val DEFAULT_PROJECT = "Untitled"
internal const val NAME_UNSAFE = "<>:\"/\\|?*"

enum class LibraryTab(val title: String) {
	ALL("All"),
	RECORDINGS("Recordings"),
	CLIPS("Clips"),
	STARRED("Favorites"),
}

internal enum class ClipFilter(val title: String, val matches: (HighlightKind?) -> Boolean) {
	ALL("All", { true }),
	MANUAL("Manual", { it == null }),
	AUTO("Auto", { it != null }),
	COMBO("Combos", { it == HighlightKind.COMBO }),
	KILL("Kills", { it == HighlightKind.KILL || it == HighlightKind.FINAL_KILL }),
	BED("Beds", { it == HighlightKind.BED }),
}

object Editor {
	private val LOGGER = LoggerFactory.getLogger(KeyframeMod.MOD_ID)
	private val GSON = Gson()

	private val history = History()
	private val scans = HashMap<Path, RecordingInfo>()
	private var opened = false
	var away = false
		private set
	private var previewFile: Path? = null
	private var pendingFile: Path? = null
	private var pendingTick = 0
	private var probedFfmpeg: String? = null
	private var scrubbing = false
	private var clipboard: TimelineClip? = null
	private var playingIndex = -1
	private var detour: Pair<Path, Int>? = null
	private var detourTicks = 0
	private var quietTicks = 0
	private val unreachable = HashSet<Pair<Path, Int>>()
	private var projectLoaded = false

	var frozen = false
		private set

	var project by mutableStateOf(Project())
		private set
	var projectName by mutableStateOf(DEFAULT_PROJECT)
		private set
	var projects by mutableStateOf(emptyList<String>())
		private set
	val clips: List<TimelineClip> get() = project.clips
	val titles: List<TimelineTitle> get() = project.titles
	var library by mutableStateOf(emptyList<RecordingInfo>())
		private set
	var scanning by mutableStateOf(true)
		private set
	private var selectedClip by mutableStateOf<Int?>(null)
	private var selectedTitleIndex by mutableStateOf<Int?>(null)
	private var selectedKeyRef by mutableStateOf<KeyRef?>(null)
	var marked by mutableStateOf(emptySet<Int>())
		private set
	val clipSelection: Set<Int> get() = marked.ifEmpty { setOfNotNull(selected) }
	var selected: Int?
		get() = selectedClip
		set(value) {
			selectedClip = value
			marked = emptySet()
			if (value != null) {
				selectedTitleIndex = null
				selectedKeyRef = null
			}
		}
	var selectedTitle: Int?
		get() = selectedTitleIndex
		set(value) {
			selectedTitleIndex = value
			if (value != null) {
				selectedClip = null
				marked = emptySet()
				selectedKeyRef = null
			}
		}
	var selectedKey: KeyRef?
		get() = selectedKeyRef
		set(value) {
			selectedKeyRef = value
			if (value != null) {
				selectedClip = null
				marked = emptySet()
				selectedTitleIndex = null
			}
		}
	var flying by mutableStateOf(false)
		private set
	var steering by mutableStateOf(false)
		private set
	var flySpeed by mutableFloatStateOf(FreeCamera.speed.toFloat())
		private set
	var menu by mutableStateOf<ContextMenu?>(null)
	var playhead by mutableIntStateOf(0)
		private set
	var playing by mutableStateOf(false)
		private set
	var canUndo by mutableStateOf(false)
		private set
	var canRedo by mutableStateOf(false)
		private set
	var zoom by mutableFloatStateOf(1f)
	var moreSettings by mutableStateOf(false)
	var exportPage by mutableStateOf(false)
	var blade by mutableStateOf(false)
	var deleting by mutableStateOf<List<RecordingInfo>?>(null)
	var shortcuts by mutableStateOf(false)
	var guides by mutableStateOf(false)
	var libraryTab by mutableStateOf(LibraryTab.ALL)
	internal var clipFilter by mutableStateOf(ClipFilter.ALL)
	var worldFilter by mutableStateOf<String?>(null)
	var starred by mutableStateOf(emptySet<String>())
		private set
	var picked by mutableStateOf(emptySet<String>())
	var speed by mutableIntStateOf(1)
		private set
	var reversing by mutableStateOf(false)
		private set
	var waiting by mutableStateOf(false)
		private set
	var live by mutableStateOf(false)
		private set
	var exportWidth by mutableIntStateOf(KeyframeConfig.width)
		private set
	var exportHeight by mutableIntStateOf(KeyframeConfig.height)
		private set
	var exportFps by mutableIntStateOf(KeyframeConfig.frameRate)
		private set
	var exportProblem by mutableStateOf<String?>(null)
		private set

	private val names = mutableStateMapOf<String, String>()

	val scroll = ScrollState(0)

	val total: Int get() = totalTicks(clips)
	val exportRange: Clip get() = exportRange(project)
	val canExport: Boolean get() = clips.isNotEmpty() && exportProblem == null

	private val recordings: Path get() = Recorder.directory
	private val keyframeDir: Path get() = Minecraft.getInstance().gameDirectory.toPath().resolve("keyframe")
	private val projectsDir: Path get() = keyframeDir.resolve("projects")
	private val projectFile: Path get() = projectFileOf(projectName)
	private val prefsFile: Path
		get() = Minecraft.getInstance().gameDirectory.toPath().resolve("keyframe/editor.json")

	fun open() {
		Recorder.finish()
		opened = true
		load()
		scanLibrary()
		probeEncoders()
		Minecraft.getInstance().gui.setScreen(EditorScreen())
		seek(playhead)
	}

	fun openElsewhere(open: () -> Unit) {
		stepAside()
		open()
	}

	fun stepAside() {
		if (!opened || away) return
		stop()
		releaseMouse()
		away = true
	}

	fun close() {
		exportPage = false
		leave()
		if (Keyframe.active) Keyframe.stop() else Minecraft.getInstance().gui.setScreen(TitleScreen())
	}

	fun export() {
		val settings = try {
			KeyframeConfig.exportSettings()
		} catch (e: InvalidPathException) {
			Notifications.error("Keyframe", "The output folder isn't a valid path: ${e.reason}")
			return
		}
		EditorExport.start(project, settings)?.let { problem ->
			Notifications.error("Keyframe", hideHome(problem))
			return
		}
		leave()
		if (Keyframe.active) Keyframe.stop()
	}

	private fun leave() {
		FreeCamera.stopFlying()
		syncFlying()
		selectedKey = null
		opened = false
		away = false
		playing = false
		reversing = false
		deleting = null
		menu = null
		pendingFile = null
		previewFile = null
		detour = null
		frozen = false
		PreviewTexture.close()
		HudManager.viewport = null
		KeyframeConfig.save()
	}

	fun tick() {
		if (!opened) return
		if (away) return comeBack()
		exportProblem = formatProblem(KeyframeConfig.chosenEncoder(), KeyframeConfig.container, KeyframeConfig.colorFormat, KeyframeConfig.sizeTarget != SizeTarget.BEST)
		update()
		if (FreeCamera.steering && !Minecraft.getInstance().isWindowActive) FreeCamera.releaseMouse()
		syncFlying()
		flySpeed = FreeCamera.speed.toFloat()
		waiting = !frozen && (pendingFile != null || (Keyframe.previewing && !Keyframe.settled && !scrubbing))
		live = Keyframe.previewing || frozen
	}

	private fun comeBack() {
		val mc = Minecraft.getInstance()
		when (mc.gui.screen()) {
			null, is TitleScreen -> mc.gui.setScreen(EditorScreen())
			!is EditorScreen -> return
		}
		away = false
	}

	private fun update() {
		val mc = Minecraft.getInstance()
		val file = pendingFile
		if (file != null) {
			if (!Keyframe.active && mc.level == null) startPreview(file)
			return
		}
		if (!Keyframe.previewing) return
		if (Thumbnails.packsChanged()) {
			quietTicks = 0
			if (detour != null) return leaveDetour()
		}
		if (Keyframe.loaded && mc.gui.screen() !is EditorScreen) mc.gui.setScreen(EditorScreen())
		if (playing || reversing || scrubbing) {
			quietTicks = 0
			if (detour != null) return leaveDetour()
		}
		Keyframe.playing = playing && !scrubbing
		Keyframe.speed = speed
		Keyframe.clipSpeed = clips.getOrNull(playingIndex)?.speed ?: 1f
		Keyframe.timeOfDay = clips.getOrNull(playingIndex)?.timeOfDay
		Voice.volumes = clips.getOrNull(playingIndex)?.volumes.orEmpty()
		val cameraClip = clips.getOrNull(playingIndex)?.takeIf { detour == null }
		FreeCamera.load(cameraClip?.camera.orEmpty(), cameraClip?.cameraEase ?: CameraEase.SMOOTH)
		if (!Keyframe.settled) return
		if (detour == null) frozen = false
		when {
			scrubbing -> followScrub()
			reversing -> stepBack()
			playing -> follow()
			else -> sweep()
		}
	}

	private fun sweep() {
		if (FreeCamera.fly != null) return run { quietTicks = 0 }
		if (quietTicks < SWEEP_DELAY_TICKS) return run { quietTicks++ }
		if (!Thumbnails.working) return
		val next = nextMissing() ?: return run { if (detour != null) leaveDetour() }
		if (next == detour) {
			if (++detourTicks > STUCK_TICKS) unreachable += next
			return
		}
		if (detour == null && !Export.ready()) return
		detour = next
		detourTicks = 0
		frozen = true
		show(next.first, next.second)
	}

	private fun nextMissing(): Pair<Path, Int>? {
		val here = Keyframe.tick
		return clips.flatMap { clip ->
			val info = info(clip) ?: return@flatMap emptyList()
			val thumbnails = Thumbnails.of(info)
			(clip.start until clip.end step THUMBNAIL_TICKS)
				.map { minOf(it + THUMBNAIL_TICKS / 2, clip.end - 1) }
				.filter { thumbnailAt(thumbnails, it) == null }
				.map { info.path to it }
		}.filter { it !in unreachable }.minWithOrNull(compareBy({ it.first != previewFile }, { it.second < here }, { it.second }))
	}

	private fun leaveDetour() {
		detour = null
		val (index, file, tick) = target() ?: return release()
		playingIndex = index
		show(file, tick)
	}

	private fun stepBack() {
		if (playhead <= 0 || !Keyframe.canRewind) return stop()
		seek(playhead - speed * REVERSE_STEP_TICKS)
	}

	private fun followScrub() {
		val (index, file, tick) = target() ?: return
		if (file != previewFile) return
		playingIndex = index
		if (tick < Keyframe.tick && !Keyframe.held) return
		Keyframe.moveTo(tick)
	}

	private fun follow() {
		val clip = clips.getOrNull(playingIndex) ?: return play(false)
		val start = startTime(clips, playingIndex)
		val next = if (playingIndex < clips.lastIndex) startTime(clips, playingIndex + 1) else Int.MAX_VALUE
		val time = start + clip.timelineOffset(Keyframe.tick)
		when {
			Keyframe.tick < clip.end && time < next -> playhead = time
			playingIndex < clips.lastIndex -> {
				val after = clips[playingIndex + 1]
				if (after.file != clip.file || after.start != clip.end) LocalEvents.stopWorldSounds()
				seek(next)
			}
			else -> {
				playhead = total
				play(false)
			}
		}
	}

	private fun startPreview(file: Path) {
		val info = scans[file] ?: scanRecording(file, protocol())
		pendingFile = null
		try {
			Keyframe.start(file, range = Clip(pendingTick, info.lastTick), preview = true, entries = info.entries, worlds = info.worlds)
			previewFile = file
		} catch (e: Exception) {
			LOGGER.error("Could not load {}", file, e)
			Notifications.error("Keyframe", hideHome("This recording could not be loaded: ${e.message}"))
		}
	}

	fun togglePlaying() {
		if (clips.isEmpty()) return
		if (reversing) return stop()
		speed = 1
		if (!playing && playhead >= total) seek(0)
		play(!playing)
	}

	fun stop() {
		reversing = false
		speed = 1
		play(false)
	}

	fun shuttleForward() {
		if (clips.isEmpty()) return
		if (reversing && speed > 1) return run { speed /= 2 }
		speed = if (playing) minOf(speed * 2, MAX_SHUTTLE) else 1
		reversing = false
		if (!playing && playhead >= total) seek(0)
		play(true)
	}

	fun shuttleBack() {
		if (clips.isEmpty()) return
		if (playing && speed > 1) return run { speed /= 2 }
		speed = if (reversing) minOf(speed * 2, MAX_SHUTTLE) else 1
		play(false)
		reversing = true
	}

	private fun play(value: Boolean) {
		playing = value
		Keyframe.playing = value
	}

	fun step(ticks: Int) {
		stop()
		seek(playhead + ticks)
	}

	fun previousEdit() = seek(editBefore(clips, playhead))

	fun nextEdit() = seek(editAfter(clips, playhead))

	fun zoomBy(factor: Float) {
		zoom = Math.clamp(zoom * factor, 1f, MAX_ZOOM)
	}

	fun scrub(time: Int) {
		scrubbing = true
		movePlayhead(time)
	}

	private fun movePlayhead(time: Int) {
		playhead = Math.clamp(time.toLong(), 0, total)
	}

	private fun target(): Triple<Int, Path, Int>? {
		val (index, offset) = locate(clips, playhead) ?: return null
		val clip = clips[index]
		return Triple(index, Recorder.replayFile(clip.file), clip.sourceTick(offset).coerceAtMost(clip.lastPlayable))
	}

	fun seek(time: Int) {
		scrubbing = false
		detour = null
		frozen = false
		quietTicks = 0
		movePlayhead(time)
		val (index, file, tick) = target() ?: return release()
		playingIndex = index
		show(file, tick)
	}

	private fun show(file: Path, tick: Int) {
		if (Keyframe.previewing && previewFile == file && Keyframe.moveTo(tick)) return
		pendingFile = file
		pendingTick = tick
		if (Keyframe.active) Keyframe.stop(EditorScreen())
	}

	private fun release() {
		FreeCamera.stopFlying()
		pendingFile = null
		previewFile = null
		play(false)
		if (Keyframe.active) Keyframe.stop(EditorScreen())
	}

	fun add(info: RecordingInfo) = add(listOf(info))

	fun add(infos: List<RecordingInfo>) {
		val added = infos.flatMap { info ->
			info.clips.ifEmpty { listOf(Clip(info.firstTick, info.lastTick)) }.map { TimelineClip(info.fileName, it.start, it.end) }
		}
		commitClips(clips + added)
		selected = clips.lastIndex
	}

	val worlds: List<String> get() = library.map { it.world }.filter { it.isNotEmpty() }.distinct().sorted()

	val activeWorld: String? get() = worldFilter?.takeIf { it in worlds }

	fun shown(tab: LibraryTab): List<RecordingInfo> {
		val world = activeWorld
		val inWorld = if (world == null) library else library.filter { it.world == world }
		return when (tab) {
			LibraryTab.ALL -> inWorld
			LibraryTab.RECORDINGS -> inWorld.filter { !it.isClipFile }
			LibraryTab.CLIPS -> inWorld.filter { it.isClipFile && clipFilter.matches(it.highlightKind) }
			LibraryTab.STARRED -> inWorld.filter { it.key in starred }
		}
	}

	fun toggleStar(info: RecordingInfo) {
		starred = if (info.key in starred) starred - info.key else starred + info.key
		savePrefs()
	}

	fun togglePick(info: RecordingInfo) {
		picked = if (info.key in picked) picked - info.key else picked + info.key
	}

	val pickedInfos: List<RecordingInfo> get() = library.filter { it.key in picked }

	fun addPicked() {
		add(pickedInfos)
		picked = emptySet()
	}

	fun cutAt(time: Int) = commitClips(split(clips, time))

	val hasMenuTime: Boolean
		get() = clips.any { clip -> info(clip)?.screens.orEmpty().any { it.start < clip.end && it.end > clip.start } }

	fun removeMenus() {
		val before = total
		selected = null
		selectedKey = null
		commitClips(clips.flatMap { withoutSpans(it, info(it)?.screens.orEmpty().map { span -> Clip(span.start - MENU_SOUND_TICKS, span.end + MENU_SOUND_TICKS) }) })
		val removed = before - total
		if (removed > 0) Notifications.info("Keyframe", "Removed ${formatTimecode(removed)} where a menu was open")
	}

	fun changeClip(index: Int, change: (TimelineClip) -> TimelineClip) {
		val clip = clips.getOrNull(index) ?: return
		commitClips(clips.toMutableList().apply { set(index, change(clip)) })
	}

	fun duplicate(index: Int) {
		val clip = clips.getOrNull(index) ?: return
		commitClips(clips.take(index + 1) + clip.copy(fadeIn = 0) + clips.drop(index + 1))
		selected = index + 1
	}

	fun addTitle(at: Int = playhead) {
		val start = at.coerceAtMost(maxOf(total - 1, 0))
		val title = TimelineTitle("Title", start, maxOf(minOf(start + TITLE_TICKS, total), start + 1))
		commit(project.copy(titles = titles + title))
		selectedTitle = titles.lastIndex
	}

	fun changeTitle(index: Int, change: (TimelineTitle) -> TimelineTitle) {
		val title = titles.getOrNull(index) ?: return
		commit(project.copy(titles = titles.toMutableList().apply { set(index, change(title)) }))
	}

	fun previewTitles(next: List<TimelineTitle>) {
		project = project.copy(titles = next)
	}

	fun finishTitleEdit(before: List<TimelineTitle>) {
		if (titles == before) return
		history.push(project.copy(titles = before))
		afterEdit()
	}

	fun markIn(at: Int = playhead) {
		val end = exportRange.end
		setRange(Clip(at, if (end > at) end else total))
	}

	fun markOut(at: Int = playhead) {
		val start = exportRange.start
		setRange(Clip(if (start < at) start else 0, at))
	}

	fun clearRange() = commit(project.copy(range = null))

	private fun setRange(range: Clip) {
		val end = minOf(range.end, total)
		if (range.start >= end) return
		commit(project.copy(range = Clip(range.start, end).takeIf { it != Clip(0, total) }))
	}

	fun trimToPlayhead(atEnd: Boolean) {
		val (index, offset) = locate(clips, playhead) ?: return
		val clip = clips[index]
		val cut = clip.sourceTick(offset)
		val next = if (atEnd) {
			trimEnd(clips, index, cut, info(clip)?.lastTick ?: clip.end)
		} else {
			trimStart(clips, index, cut, info(clip)?.firstTick ?: clip.start)
		}
		if (!atEnd) movePlayhead(startTime(clips, index))
		commitClips(next)
	}

	val canPaste: Boolean get() = clipboard != null

	fun copySelected() {
		clipboard = selected?.let(clips::getOrNull)
	}

	fun cutSelected() {
		copySelected()
		deleteSelected()
	}

	fun paste() {
		val clip = clipboard ?: return
		val index = locate(clips, playhead)?.let { it.index + 1 } ?: 0
		commitClips(clips.take(index) + clip + clips.drop(index))
		selected = index
	}

	fun selectClips(indices: Set<Int>) {
		selected = indices.minOrNull()
		if (indices.size > 1) marked = indices
	}

	fun deleteSelected() {
		selectedKey?.let { ref ->
			selectedKey = null
			changeClip(ref.clip) { it.copy(camera = it.camera.filterIndexed { i, _ -> i != ref.key }) }
			return
		}
		selectedTitle?.let { index ->
			selectedTitle = null
			commit(project.copy(titles = titles.filterIndexed { i, _ -> i != index }))
			return
		}
		val doomed = clipSelection.ifEmpty { return }
		selected = null
		commitClips(clips.filterIndexed { i, _ -> i !in doomed })
	}

	fun clear() {
		selected = null
		selectedTitle = null
		selectedKey = null
		commit(Project())
	}

	val canFly: Boolean get() = Keyframe.previewing && Keyframe.settled && !waiting

	fun toggleFlying() {
		if (FreeCamera.fly != null) FreeCamera.stopFlying() else if (canFly) FreeCamera.startFlying(null)
		syncFlying()
	}

	fun grabMouse() {
		if (canFly) FreeCamera.grabMouse()
		syncFlying()
	}

	fun releaseMouse() {
		FreeCamera.releaseMouse()
		syncFlying()
	}

	private fun syncFlying() {
		flying = FreeCamera.fly != null
		steering = FreeCamera.steering
	}

	fun changeFlySpeed(steps: Float) {
		FreeCamera.changeSpeed(steps)
		flySpeed = FreeCamera.speed.toFloat()
	}

	fun addCameraKey() {
		val (index, offset) = locate(clips, playhead) ?: return
		val pose = FreeCamera.seen
		if (!canFly || pose == null) {
			Notifications.info("Keyframe", "Wait for the preview to catch up, then add the keyframe")
			return
		}
		val tick = clips[index].sourceTick(offset).coerceAtMost(clips[index].lastPlayable)
		val camera = clips[index].camera
		val player = FreeCamera.fly == null && camera.any { !it.player && it.tick < tick }
		val keys = withKey(camera, CameraKey(tick, pose, player))
		changeClip(index) { it.copy(camera = keys) }
		selectedKey = KeyRef(index, keys.indexOfFirst { it.tick == tick })
	}

	fun cameraKey(ref: KeyRef): CameraKey? = clips.getOrNull(ref.clip)?.camera?.getOrNull(ref.key)

	fun changeCameraKey(ref: KeyRef, change: (CameraKey) -> CameraKey) {
		val key = cameraKey(ref) ?: return
		val next = change(key)
		val keys = withKey(clips[ref.clip].camera.filterIndexed { i, _ -> i != ref.key }, next)
		changeClip(ref.clip) { it.copy(camera = keys) }
		selectedKey = KeyRef(ref.clip, keys.indexOf(next))
	}

	fun setKeyToView(ref: KeyRef) {
		val pose = FreeCamera.seen ?: return
		changeCameraKey(ref) { it.copy(pose = pose, player = false) }
	}

	fun keyTime(ref: KeyRef): Int? {
		val clip = clips.getOrNull(ref.clip) ?: return null
		val key = clip.camera.getOrNull(ref.key) ?: return null
		return startTime(clips, ref.clip) + clip.timelineOffset(key.tick)
	}

	fun jumpToKey(ref: KeyRef) {
		keyTime(ref)?.let(::seek)
	}

	private fun keyTimes(): List<Int> = clips.flatMapIndexed { index, clip ->
		clip.camera.indices.filter { clip.camera[it].tick in clip.start..clip.end }.mapNotNull { keyTime(KeyRef(index, it)) }
	}.sorted()

	fun previousKey() {
		keyTimes().lastOrNull { it < playhead }?.let(::seek)
	}

	fun nextKey() {
		keyTimes().firstOrNull { it > playhead }?.let(::seek)
	}

	fun clearCamera(index: Int) {
		if (selectedKey?.clip == index) selectedKey = null
		changeClip(index) { it.copy(camera = emptyList()) }
	}

	fun finishCameraEdit(before: List<TimelineClip>, ref: KeyRef?) {
		if (clips == before) return
		history.push(project.copy(clips = before))
		afterEdit()
		selectedKey = ref
	}

	fun moveClip(from: Int, slot: Int) {
		val next = move(clips, from, slot)
		selected = next.indexOfFirst { it === clips[from] }
		commitClips(next)
	}

	fun preview(next: List<TimelineClip>) {
		project = project.copy(clips = next)
	}

	fun finishTrim(before: List<TimelineClip>, index: Int, atEnd: Boolean) {
		if (clips == before) return
		history.push(project.copy(clips = before))
		afterEdit()
		seek(startTime(clips, index) + if (atEnd) clips[index].duration - 1 else 0)
	}

	fun undo() {
		project = history.undo(project) ?: return
		restored()
	}

	fun redo() {
		project = history.redo(project) ?: return
		restored()
	}

	private fun restored() {
		selected = null
		selectedTitle = null
		selectedKey = null
		afterEdit()
		seek(playhead)
	}

	private fun commitClips(next: List<TimelineClip>) = commit(project.copy(clips = next))

	private fun commit(next: Project) {
		if (next == project) return
		history.push(project)
		project = next
		marked = emptySet()
		afterEdit()
		seek(playhead)
	}

	private fun afterEdit() {
		canUndo = history.canUndo
		canRedo = history.canRedo
		save(projectFile, project)
	}

	private fun save(file: Path, value: Any) {
		try {
			Files.createDirectories(file.parent)
			Files.writeString(file, GSON.toJson(value))
		} catch (e: IOException) {
			LOGGER.warn("Could not save {}", file, e)
		}
	}

	fun info(clip: TimelineClip): RecordingInfo? = scans[Recorder.replayFile(clip.file)]

	fun label(info: RecordingInfo): String = names[info.key] ?: info.label

	fun label(clip: TimelineClip, index: Int): String {
		val info = info(clip) ?: return "Clip ${index + 1}"
		return label(info.splitClips().firstOrNull { part -> part.clip?.let { clip.start in it.start..it.end } == true } ?: info)
	}

	fun reveal(file: Path) {
		val os = System.getProperty("os.name").lowercase()
		val command = when {
			"win" in os -> listOf("explorer.exe", "/select,", file.toString())
			"mac" in os -> listOf("open", "-R", file.toString())
			else -> listOf(
				"dbus-send", "--session", "--print-reply", "--dest=org.freedesktop.FileManager1", "/org/freedesktop/FileManager1",
				"org.freedesktop.FileManager1.ShowItems", "array:string:${file.toUri()}", "string:",
			)
		}
		thread(name = "Keyframe Reveal", isDaemon = true) {
			val shown = try {
				val process = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
				process.waitFor() == 0 || "win" in os
			} catch (_: IOException) {
				false
			}
			if (!shown) NetworkUtils.browseLink(file.parent.toUri().toString())
		}
	}

	fun openFolder() {
		Files.createDirectories(keyframeDir)
		NetworkUtils.browseLink(keyframeDir.toUri().toString())
	}

	fun rename(info: RecordingInfo, name: String) {
		val trimmed = name.trim()
		if (trimmed.isEmpty() || trimmed == info.label) names.remove(info.key) else names[info.key] = trimmed
		savePrefs()
	}

	private fun keepsFile(info: RecordingInfo): Boolean {
		val clip = info.clip ?: return false
		return scans[info.path]?.clips.orEmpty().any { it.start !in clip.start..clip.end }
	}

	fun clipsUsing(infos: List<RecordingInfo>): Int {
		val files = infos.filter { !keepsFile(it) }.mapTo(HashSet()) { it.fileName }
		return clips.count { it.file in files }
	}

	fun confirmDelete() {
		val doomed = deleting ?: return
		deleting = null
		picked = emptySet()
		doomed.forEach(::delete)
		savePrefs()
		seek(playhead)
	}

	private fun delete(info: RecordingInfo) {
		if (pendingFile == info.path) pendingFile = null
		if (previewFile == info.path) {
			previewFile = null
			if (Keyframe.active) Keyframe.stop(EditorScreen())
		}
		val keepFile = keepsFile(info)
		try {
			if (keepFile) removeClip(info.path, info.clip!!) else {
				Files.deleteIfExists(info.path)
				Files.deleteIfExists(thumbnailFile(info.path))
			}
		} catch (e: IOException) {
			LOGGER.warn("Could not delete {}", info.path, e)
			Notifications.error("Keyframe", hideHome("Could not delete ${label(info)}: ${e.message}"))
			return
		}
		library = library - info
		names.remove(info.key)
		starred -= info.key
		if (keepFile) return
		scans.remove(info.path)
		Thumbnails.forget(info.path)
		history.forget(info.fileName)
		if (clipboard?.file == info.fileName) clipboard = null
		selected = null
		project = project.copy(clips = clips.filter { it.file != info.fileName })
		afterEdit()
	}

	private fun removeClip(path: Path, clip: Clip) {
		val file = scans.getValue(path)
		val span = clip.start..clip.end
		copyRecords(path, path, protocol()) {
			when (it.type) {
				ReplayFile.CLIP -> decodeClip(it.payload).let { stored -> maxOf(stored.start, file.firstTick) < clip.start || stored.end > clip.end }
				ReplayFile.MARKER -> maxOf(it.tick, file.firstTick) !in span
				else -> true
			}
		}
		scans[path] = file.withClips(file.clips.filter { it.start !in span })
	}

	private fun savePrefs() = save(prefsFile, EditorPrefs(names.toMap(), starred.toList(), projectName))

	private fun projectFileOf(name: String): Path = projectsDir.resolve("$name.json")

	private fun nameTaken(name: String) = projects.any { it.equals(name, ignoreCase = true) && !it.equals(projectName, ignoreCase = true) }

	fun openProject(name: String) {
		if (name == projectName) return
		switchProject(name, readProject(projectFileOf(name)))
	}

	fun newProject() {
		val name = generateSequence(1) { it + 1 }.map { if (it == 1) DEFAULT_PROJECT else "$DEFAULT_PROJECT $it" }.first { n -> projects.none { it.equals(n, ignoreCase = true) } }
		switchProject(name, Project())
	}

	fun renameProject(name: String) {
		val clean = name.filterNot { it in NAME_UNSAFE || it.isISOControl() }.trim().trimEnd('.')
		if (clean.isEmpty() || clean == projectName) return
		if (nameTaken(clean)) {
			Notifications.info("Keyframe", "There's already a project called $clean")
			return
		}
		try {
			Files.createDirectories(projectsDir)
			if (projectFile.exists()) Files.move(projectFile, projectFileOf(clean))
		} catch (e: IOException) {
			LOGGER.warn("Could not rename {}", projectFile, e)
			Notifications.error("Keyframe", hideHome("Could not rename the project: ${e.message}"))
			return
		}
		projectName = clean
		afterEdit()
		projects = listProjects()
		savePrefs()
	}

	private fun switchProject(name: String, next: Project) {
		stop()
		menu = null
		selected = null
		selectedTitle = null
		selectedKey = null
		history.clear()
		projectName = name
		project = next
		afterEdit()
		projects = listProjects()
		savePrefs()
		seek(0)
	}

	private fun listProjects(): List<String> = try {
		if (!projectsDir.exists()) emptyList() else projectsDir.listDirectoryEntries("*.json").map { it.nameWithoutExtension }.sortedWith(String.CASE_INSENSITIVE_ORDER)
	} catch (e: IOException) {
		LOGGER.warn("Could not list projects", e)
		emptyList()
	}

	private fun readProject(file: Path): Project {
		if (!file.exists()) return Project()
		return try {
			val saved = (GSON.fromJson(Files.readString(file), Project::class.java) ?: return Project()).normalized()
			val present = saved.clips.filter { readable(Recorder.replayFile(it.file)) }
			if (present.size < saved.clips.size) Notifications.info("Keyframe", "Some clips were removed because their recordings are gone or from another version")
			saved.copy(clips = present)
		} catch (e: Exception) {
			LOGGER.warn("Could not read {}", file, e)
			Project()
		}
	}

	private fun migrateOldEdit() {
		val old = keyframeDir.resolve("edit.json")
		if (!old.exists() || projectsDir.exists()) return
		try {
			Files.createDirectories(projectsDir)
			Files.move(old, projectFileOf(DEFAULT_PROJECT))
		} catch (e: IOException) {
			LOGGER.warn("Could not move the saved edit into the projects folder", e)
		}
	}

	fun setFrame(width: Int, height: Int) {
		exportWidth = width
		exportHeight = height
		KeyframeConfig.width = width
		KeyframeConfig.height = height
		KeyframeConfig.save()
	}

	fun setFrameRate(fps: Int) {
		exportFps = fps
		KeyframeConfig.fps = fps
		KeyframeConfig.save()
	}

	private fun load() {
		exportWidth = KeyframeConfig.width
		exportHeight = KeyframeConfig.height
		exportFps = KeyframeConfig.frameRate
		val last = loadPrefs()
		if (projectLoaded) return
		projectLoaded = true
		migrateOldEdit()
		projects = listProjects()
		projectName = last?.takeIf { it in projects } ?: projects.firstOrNull() ?: DEFAULT_PROJECT
		project = readProject(projectFile)
	}

	private fun loadPrefs(): String? {
		if (!prefsFile.exists()) return null
		return try {
			val prefs = GSON.fromJson(Files.readString(prefsFile), EditorPrefs::class.java) ?: return null
			names.clear()
			names.putAll(prefs.names)
			starred = prefs.starred.orEmpty().toSet()
			prefs.project
		} catch (e: Exception) {
			LOGGER.warn("Could not read the editor settings", e)
			null
		}
	}

	private fun probeEncoders() {
		val path = KeyframeConfig.ffmpegPath
		if (path == probedFfmpeg) return
		probedFfmpeg = path
		val mc = Minecraft.getInstance()
		thread(name = "Keyframe Encoders", isDaemon = true) {
			try {
				val supported = Ffmpeg.supportedEncoders(Ffmpeg.resolve(path, ffmpegInstallRoot))
				if (supported.isNotEmpty()) mc.execute { KeyframeConfig.limitEncoders(supported) }
			} catch (e: IOException) {
				LOGGER.warn("Could not check which encoders work", e)
				mc.execute { probedFfmpeg = null }
			}
		}
	}

	private fun scanLibrary() {
		scanning = true
		val mc = Minecraft.getInstance()
		val protocol = protocol()
		thread(name = "Keyframe Library", isDaemon = true) {
			val found = try {
				listOf(recordings, Recorder.clipsDirectory).flatMap { dir ->
					Files.createDirectories(dir)
					dir.listDirectoryEntries().filter { it.extension == ReplayFile.EXTENSION }
				}.sortedWith(compareBy(nullsLast(reverseOrder())) { recordedTime(it) })
			} catch (e: IOException) {
				LOGGER.warn("Could not list recordings", e)
				emptyList()
			}
			for (path in found) {
				if (path in scans) continue
				val info = scanRecording(path, protocol)
				mc.execute {
					scans[path] = info
					library = libraryOf(found)
				}
			}
			mc.execute {
				library = libraryOf(found)
				scanning = false
			}
		}
	}

	private fun libraryOf(found: List<Path>) = found.mapNotNull(scans::get).filter { it.playable }.flatMap { it.splitClips() }
		.sortedWith(compareBy(nullsLast(reverseOrder())) { it.recordedAt })

	private fun readable(path: Path) = try {
		ReplayReader(path, protocol()).close()
		true
	} catch (_: IOException) {
		false
	}

	private fun protocol() = SharedConstants.getCurrentVersion().protocolVersion()
}
