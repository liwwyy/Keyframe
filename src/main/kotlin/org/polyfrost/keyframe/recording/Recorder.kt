package org.polyfrost.keyframe.recording

import com.mojang.authlib.GameProfile
//? if >=1.21.1 {
import io.netty.buffer.ByteBuf
import io.netty.buffer.ByteBufUtil
//?}
import net.minecraft.SharedConstants
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.network.Connection
//? if >=1.21.1 {
import net.minecraft.network.ConnectionProtocol
import net.minecraft.network.ProtocolInfo
import net.minecraft.network.protocol.PacketFlow
//?}
import org.polyfrost.keyframe.Channels
import org.polyfrost.keyframe.KeyframeMod
import org.polyfrost.keyframe.KeyframeConfig
import org.polyfrost.keyframe.compat.PolyPlusCompat
import org.polyfrost.keyframe.compat.currentWorldName
//? if <1.21.1 {
/*import org.polyfrost.keyframe.compat.execute
import org.polyfrost.keyframe.compat.gameWindow
import org.polyfrost.keyframe.compat.isMemoryConnection
import org.polyfrost.keyframe.compat.open
import org.polyfrost.keyframe.compat.tick
*///?}
//? if <26.2 {
/*import org.polyfrost.keyframe.compat.screen
import org.polyfrost.keyframe.compat.toggle
*///?}
//? if >=1.21.11 <26.2 {
/*import org.polyfrost.keyframe.compat.submit
*///?}
import org.polyfrost.keyframe.export.Export
import org.polyfrost.keyframe.playback.CapturedWorld
import org.polyfrost.keyframe.playback.ChangedPayload
import org.polyfrost.keyframe.playback.Keyframe
import org.polyfrost.keyframe.playback.LocalEvents
import org.polyfrost.keyframe.playback.Puppet
import org.polyfrost.keyframe.playback.ScreenReplay
import org.polyfrost.keyframe.playback.WorldRecord
import org.polyfrost.keyframe.playback.encodeTransition
import org.polyfrost.keyframe.playback.packetId
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

private const val WORLD_TICKS = 6000

object Recorder {
	private val LOGGER = LoggerFactory.getLogger(KeyframeMod.MOD_ID)

	val directory: Path
		get() = Minecraft.getInstance().gameDirectory.toPath().resolve("keyframe/recordings")

	val clipsDirectory: Path
		get() = Minecraft.getInstance().gameDirectory.toPath().resolve(KeyframeConfig.clipsFolder.trim().ifEmpty { "keyframe/clips" })

	private const val CLIP_SUFFIX = ".clip.${ReplayFile.EXTENSION}"

	fun replayFile(name: String): Path =
		if (name.endsWith(CLIP_SUFFIX)) clipsDirectory.resolve(name) else directory.resolve(name)

	private fun clipFile(path: Path): Path =
		clipsDirectory.resolve(path.fileName.toString().removeSuffix(".${ReplayFile.EXTENSION}") + CLIP_SUFFIX)

	private val saver = Executors.newSingleThreadExecutor { Thread(it, "Keyframe Clip Saver").apply { isDaemon = true } }

	@Volatile
	private var writer: ReplayWriter? = null

	@Volatile
	var currentTick = 0
		private set

	@Volatile
	private var pendingClips = emptyList<Clip>()

	private var connection: Connection? = null
	private var path: Path? = null
	private var protocol = 0
	private var hasRecording = false
	private var lastClipTick = -1
	private var windowSize: Pair<Int, Int>? = null
	private val screenStates = ChangedPayload()
	private var lastWorldTick = 0
	private var lastWorld: CapturedWorld? = null
	private var lastTransition: ByteArray? = null
	private val recordedLatest = LinkedHashMap<Int, ByteArray>()

	@Volatile
	private var worldDue = false

	@Volatile
	private var pendingWorld: CompletableFuture<ReplayRecord?>? = null

	//? if >=1.21.1 {
	@Volatile
	var playProtocol: ProtocolInfo<*>? = null
		private set
	//?}

	var recording = false
		private set

	var paused = false
		private set

	val writing: Boolean
		get() = writer != null

	internal val file: Path?
		get() = path.takeIf { writer != null }

	@Synchronized
	@JvmOverloads
	fun open(connection: Connection, profile: GameProfile, server: String? = null) {
		if (!KeyframeConfig.enabled) return
		this.connection?.let(::close)
		if (writer != null) {
			this.connection = connection
			return
		}
		val version = SharedConstants.getCurrentVersion()
		val header = ReplayHeader(
			//? if >=1.21.11 {
			version.protocolVersion(),
			version.name(),
			profile.id(),
			profile.name(),
			//?} else {
			/*version.protocolVersion,
			version.name,
			profile.id,
			profile.name,
			*///?}
			connection.isMemoryConnection,
			server ?: currentWorldName(),
		)
		try {
			Files.createDirectories(directory)
			val path = directory.resolve("${FILE_STAMP.format(LocalDateTime.now())}.${ReplayFile.EXTENSION}")
			val writer = ReplayWriter(path, header)
			this.path = path
			this.connection = connection
			protocol = header.protocol
			currentTick = 0
			ShadowReplay.resumedAt = 0
			hasRecording = false
			lastClipTick = -1
			windowSize = null
			lastWorldTick = 0
			lastWorld = null
			lastTransition = null
			worldDue = false
			synchronized(recordedLatest) { recordedLatest.clear() }
			Channels.resetWritten()
			OpusFrames.reset()
			this.writer = writer
			ExternalAudio.start()
			runCatching { Keyframe.sampleChatHistory() }.getOrNull()?.let { writer.write(ReplayFile.CHAT_HISTORY, currentTick, it) }
		} catch (e: IOException) {
			LOGGER.error("Could not open recording", e)
		}
	}

	//? if >=1.21.1 {
	fun tap(protocol: ProtocolInfo<*>, frame: ByteBuf) {
		val writer = writer ?: return
		if (protocol.flow() != PacketFlow.CLIENTBOUND) return
		when (protocol.id()) {
			ConnectionProtocol.CONFIGURATION -> writer.write(ReplayFile.CONFIG_FRAME, currentTick, ByteBufUtil.getBytes(frame))
			ConnectionProtocol.PLAY -> {
				playProtocol = protocol
				tapPlay(writer, ByteBufUtil.getBytes(frame))
			}
			else -> {}
		}
	}
	//?} else {
	/*fun tap(frame: ByteArray) {
		writer?.let { tapPlay(it, frame) }
	}
	*///?}

	private fun tapPlay(writer: ReplayWriter, frame: ByteArray) {
		if (worldDue) {
			worldDue = false
			reserveWorld(writer)
		}
		val id = packetId(frame)
		if (id >= 0) {
			if (Keyframe.latestPlay[id]) synchronized(recordedLatest) {
				recordedLatest.remove(id)
				recordedLatest[id] = frame
			}
			Keyframe.observeRecorded(frame, id)
		}
		writer.write(ReplayFile.PLAY_FRAME, currentTick, frame)
	}

	private fun reserveWorld(writer: ReplayWriter) {
		val latest = synchronized(recordedLatest) { LinkedHashMap(recordedLatest) }
		val slot = writer.reserve()
		pendingWorld = slot
		Minecraft.getInstance().execute {
			try {
				slot.complete(captureWorld(latest))
			} catch (e: Exception) {
				LOGGER.warn("Could not record a world snapshot", e)
				slot.complete(null)
			}
			pendingWorld = null
		}
	}

	private fun captureWorld(latest: Map<Int, ByteArray>): ReplayRecord? {
		if (writer == null || connection == null) return null
		val key = Keyframe.worldKey() ?: return null
		val world = Keyframe.captureLive(lastWorld) ?: return null
		val encoded = Keyframe.encodeWorld(world) ?: return null
		lastWorld = world
		val payload = WorldRecord(key, latest, lastTransition, runCatching { Keyframe.sampleChatHistory() }.getOrNull(), encoded).encode()
		Puppet.resetSampling()
		screenStates.reset()
		Channels.resetWritten()
		writeSnapshot()
		return ReplayRecord(ReplayFile.WORLD, currentTick, payload)
	}

	fun tick() {
		if (writer == null) return
		LocalEvents.pollLoops()
		currentTick++
		if (pendingClips.isNotEmpty()) writeDueClips()
		if (connection != null && pendingWorld == null && currentTick - lastWorldTick >= WORLD_TICKS) {
			lastWorldTick = currentTick
			worldDue = true
		}
		writer?.let(::writeWindowSize)
	}

	private fun writeWindowSize(writer: ReplayWriter) {
		val window = Minecraft.getInstance().window
		val size = window.width to window.height
		if (size == windowSize || Export.active || size.first <= 0 || size.second <= 0) return
		windowSize = size
		writer.write(ReplayFile.WINDOW_SIZE, currentTick, ByteBuffer.allocate(2 * Int.SIZE_BYTES).putInt(size.first).putInt(size.second).array())
	}

	fun writeSnapshot() {
		val writer = writer ?: return
		Puppet.sampleSnapshot(writer)?.let { writer.write(ReplayFile.SNAPSHOT, currentTick, it) }
		val state = ScreenReplay.sampleState()
		if (screenStates.changed(state)) writer.write(ReplayFile.SCREEN_STATE, currentTick, state)
		Channels.sample { writer.write(ReplayFile.CHANNEL, currentTick, it) }
	}

	fun writeEvent(payload: ByteArray) {
		writer?.write(ReplayFile.EVENT, currentTick, payload)
	}

	fun writeCamera(deltaTracker: DeltaTracker) {
		val writer = writer ?: return
		Puppet.sampleCamera(deltaTracker)?.let { writer.write(ReplayFile.CAMERA, currentTick, it) }
	}

	fun writeCursor(deltaTracker: DeltaTracker) {
		writer?.write(ReplayFile.INPUT, currentTick, ScreenReplay.sampleCursor(deltaTracker))
	}

	fun writeScreen() {
		val writer = writer ?: return
		val screen = Minecraft.getInstance().gui.screen()
		val transition = encodeTransition(screen?.javaClass?.name.orEmpty(), PolyPlusCompat.styleOf(screen))
		lastTransition = transition
		writer.write(ReplayFile.SCREEN_TRANSITION, currentTick, transition)
	}

	@JvmStatic
	@JvmOverloads
	fun writeVoice(stream: Int, pcm: ShortArray?, stereo: Boolean, position: VoicePosition? = null, track: String = VOICE_CHAT_TRACK) {
		val writer = writer ?: return
		if (pcm == null || pcm.all { it == 0.toShort() }) return
		if ((track == VOICE_CHAT_TRACK || track == OWN_VOICE_TRACK) && !KeyframeConfig.recordVoice) return
		val tick = currentTick
		val opus = OpusFrames.encode(stream, pcm, stereo) ?: return
		writer.write(ReplayFile.VOICE, tick, encodeVoice(VoiceFrame(stream, track, stereo, position, opus)))
	}

	fun writeChatLine(payload: ByteArray) {
		writer?.write(ReplayFile.CHAT_LINE, currentTick, payload)
	}

	fun writeResourcePacks(payload: ByteArray) {
		writer?.write(ReplayFile.RESOURCE_PACKS, currentTick, payload)
	}

	fun writeHighlight(colour: Int, description: String): Boolean {
		val writer = writer ?: return false
		writer.write(ReplayFile.HIGHLIGHT, currentTick, encodeHighlight(colour, description))
		return true
	}

	@Synchronized
	fun marker(kind: Byte) {
		val writer = writer ?: return
		writer.write(ReplayFile.MARKER, currentTick, byteArrayOf(kind))
	}

	@Synchronized
	fun toggle() {
		if (writer == null) return
		recording = !recording
		paused = false
		if (!recording) hasRecording = true
		marker(if (recording) ReplayFile.MARKER_START else ReplayFile.MARKER_STOP)
		if (!recording && connection == null) finish()
	}

	@Synchronized
	fun togglePause() {
		if (writer == null || !recording) return
		paused = !paused
		marker(if (paused) ReplayFile.MARKER_PAUSE else ReplayFile.MARKER_RESUME)
	}

	@Synchronized
	fun cancel() {
		if (writer == null || !recording) return
		recording = false
		paused = false
		marker(ReplayFile.MARKER_CANCEL)
		if (connection == null) finish()
	}

	@Synchronized
	fun requestClip(start: Int, end: Int): Boolean {
		if (writer == null || end <= start) return false
		pendingClips = mergeClip(pendingClips, Clip(start, end))
		writeDueClips()
		return true
	}

	@Synchronized
	private fun writeDueClips() {
		val (due, held) = pendingClips.partition { it.end <= currentTick }
		pendingClips = held
		due.forEach(::writeClip)
	}

	private fun writeClip(clip: Clip) {
		val writer = writer ?: return
		val path = path ?: return
		val tick = currentTick
		val protocol = protocol
		val target = clipFile(path)
		lastClipTick = tick
		writer.write(ReplayFile.CLIP, tick, encodeClip(clip))
		writer.afterFlush { saver.execute { saveClip(path, target, protocol, tick) } }
	}

	private fun saveClip(path: Path, target: Path, protocol: Int, tick: Int) {
		try {
			Files.createDirectories(target.parent)
			copyRecords(path, target, protocol) { it.type != ReplayFile.MARKER && it.tick <= tick }
			ShadowReplay.announceSaved()
		} catch (e: IOException) {
			LOGGER.warn("Could not save clip from {}", path, e)
		}
	}

	private fun writeHeldClips() {
		clipsAtClose(pendingClips, currentTick).forEach(::writeClip)
		pendingClips = emptyList()
	}

	@Synchronized
	fun close(connection: Connection) {
		if (connection !== this.connection) return
		if (recording && KeyframeConfig.recordMainMenu) detach() else finish(wait = false)
	}

	private fun detach() {
		writeHeldClips()
		connection = null
		worldDue = false
		lastWorldTick = currentTick
		Puppet.resetSampling()
		screenStates.reset()
		Channels.resetWritten()
		writer?.write(ReplayFile.SESSION_BREAK, currentTick, ByteArray(0))
	}

	@Synchronized
	@JvmOverloads
	fun finish(wait: Boolean = true) {
		val writer = writer ?: return
		if (recording) {
			marker(ReplayFile.MARKER_STOP)
			hasRecording = true
		}
		recording = false
		paused = false
		writeHeldClips()
		ExternalAudio.stop()
		this.writer = null
		this.connection = null
		screenStates.reset()
		Channels.resetWritten()
		LocalEvents.forgetLoops()
		worldDue = false
		pendingWorld?.complete(null)
		writer.close()
		writer.failure?.let { LOGGER.error("Recording stopped early", it) }
		val path = path!!
		val lastClipTick = lastClipTick
		val hasRecording = hasRecording
		val protocol = protocol
		val saving = saver.submit {
			try {
				split(path, lastClipTick, hasRecording, protocol)
			} catch (e: IOException) {
				LOGGER.warn("Could not sort {} into clips and recordings", path, e)
			}
		}
		if (wait) saving.get()
	}

	private fun split(path: Path, lastClipTick: Int, hasRecording: Boolean, protocol: Int) {
		val clips = clipFile(path)
		when {
			lastClipTick < 0 && !hasRecording -> {
				Files.deleteIfExists(path)
				Files.deleteIfExists(thumbnailFile(path))
			}
			lastClipTick < 0 -> {}
			!hasRecording -> {
				Files.createDirectories(clipsDirectory)
				Files.move(path, clips, StandardCopyOption.REPLACE_EXISTING)
				if (Files.exists(thumbnailFile(path))) Files.move(thumbnailFile(path), thumbnailFile(clips), StandardCopyOption.REPLACE_EXISTING)
			}
			else -> {
				Files.createDirectories(clipsDirectory)
				if (Files.exists(thumbnailFile(path))) Files.copy(thumbnailFile(path), thumbnailFile(clips), StandardCopyOption.REPLACE_EXISTING)
				copyRecords(path, clips, protocol) { it.type != ReplayFile.MARKER && it.tick <= lastClipTick }
				copyRecords(path, path, protocol) { it.type != ReplayFile.CLIP }
			}
		}
	}
}
