package org.polyfrost.keyframe.playback

import io.netty.channel.embedded.EmbeddedChannel
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
//? if >=1.21.1 {
import net.minecraft.network.chat.Component
import net.minecraft.client.gui.screens.LevelLoadingScreen
//?}
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.Connection
import org.polyfrost.compose.minecraft.screen.ComposeScreen
import org.polyfrost.keyframe.Channels
import org.polyfrost.keyframe.decodeChannel
import org.polyfrost.keyframe.KeyframeMod
//? if <1.21.1 {
/*import org.polyfrost.keyframe.compat.Component
import org.polyfrost.keyframe.compat.LevelLoadingScreen
import org.polyfrost.keyframe.compat.disconnect
import org.polyfrost.keyframe.compat.open
import org.polyfrost.keyframe.compat.tick
*///?}
//? if <26.2 {
/*import org.polyfrost.keyframe.compat.hud
import org.polyfrost.keyframe.compat.overlay
import org.polyfrost.keyframe.compat.screen
import org.polyfrost.keyframe.compat.setScreen
*///?}
import org.polyfrost.keyframe.editor.Editor
import org.polyfrost.keyframe.editor.EditorScreen
import org.polyfrost.keyframe.export.AudioCapture
import org.polyfrost.keyframe.export.Export
import org.polyfrost.keyframe.export.ExportSettings
import org.polyfrost.keyframe.export.MAX_PRE_ROLL_TICKS
import org.polyfrost.keyframe.export.exportFrames
import org.polyfrost.keyframe.recording.Clip
import org.polyfrost.keyframe.recording.EntryTracker
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.recording.ReplayFile
import org.polyfrost.keyframe.recording.ReplayHeader
import org.polyfrost.keyframe.recording.ReplayReader
import org.polyfrost.keyframe.recording.ReplayRecord
import org.polyfrost.keyframe.recording.ServerPacks
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.file.Path
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.BitSet
import java.util.UUID
import java.util.zip.Adler32
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.ceil

private const val ROLL_BUDGET_NANOS = 25_000_000L
private const val CATCH_UP_GAP_NANOS = 500_000L
private const val SETTLE_TICKS = 5
private val CARRIED_TYPES = setOf(ReplayFile.SNAPSHOT, ReplayFile.SCREEN_TRANSITION, ReplayFile.SCREEN_STATE, ReplayFile.CHANNEL, ReplayFile.CHAT_HISTORY)
private const val CHECKPOINT_TICKS = 200
private const val MAX_CHECKPOINTS = 256
private const val SKIP_AHEAD_TICKS = 600
const val DAY_TICKS = 24_000

internal fun entryBefore(entries: List<Int>, tick: Int): Int = entries.lastOrNull { it <= tick } ?: 0

internal fun packetId(payload: ByteArray): Int {
	var value = 0
	for (i in 0 until minOf(payload.size, 5)) {
		val byte = payload[i].toInt()
		value = value or ((byte and 0x7F) shl (7 * i))
		if (byte and 0x80 == 0) return value
	}
	return -1
}

internal interface CapturedWorld

internal class SavedChunk(val hash: Long, val size: Int, val deflated: ByteArray) {
	fun matches(bytes: ByteArray) = size == bytes.size && hash == hashOf(bytes)

	fun inflate(): ByteArray = Inflater().run {
		setInput(deflated)
		val out = ByteArray(size)
		var read = 0
		while (read < size) read += inflate(out, read, size - read)
		end()
		out
	}
}

internal class SavedWorld(val players: Set<UUID>, val chunks: Map<Long, SavedChunk>, val frames: List<ByteArray>, val titleTime: Int = 0) : CapturedWorld

internal fun hashOf(bytes: ByteArray): Long {
	val crc = CRC32().apply { update(bytes) }.value
	val adler = Adler32().apply { update(bytes) }.value
	return (crc shl 32) or adler
}

internal fun deflate(bytes: ByteArray): ByteArray {
	val deflater = Deflater(Deflater.BEST_SPEED)
	deflater.setInput(bytes)
	deflater.finish()
	val out = ByteArrayOutputStream(bytes.size / 4)
	val buffer = ByteArray(64 * 1024)
	while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
	deflater.end()
	return out.toByteArray()
}

private const val MAX_BLOB_LEN = 32 shl 20

internal fun DataOutputStream.writeBlob(bytes: ByteArray) {
	writeInt(bytes.size)
	write(bytes)
}

internal fun DataInputStream.readBlob(): ByteArray {
	val size = readInt()
	if (size !in 0..MAX_BLOB_LEN) throw IOException("Bad blob length $size")
	return readNBytes(size).also { if (it.size != size) throw IOException("Truncated blob") }
}

internal fun DataOutputStream.writeSavedWorld(world: SavedWorld) {
	writeInt(world.players.size)
	for (uuid in world.players) {
		writeLong(uuid.mostSignificantBits)
		writeLong(uuid.leastSignificantBits)
	}
	writeInt(world.chunks.size)
	for ((pos, chunk) in world.chunks) {
		writeLong(pos)
		writeLong(chunk.hash)
		writeInt(chunk.size)
		writeBlob(chunk.deflated)
	}
	writeInt(world.frames.size)
	world.frames.forEach { writeBlob(it) }
	writeInt(world.titleTime)
}

internal fun DataInputStream.readSavedWorld(): SavedWorld {
	val players = List(readInt()) { UUID(readLong(), readLong()) }.toSet()
	val chunks = HashMap<Long, SavedChunk>()
	repeat(readInt()) { chunks[readLong()] = SavedChunk(readLong(), readInt(), readBlob()) }
	return SavedWorld(players, chunks, List(readInt()) { readBlob() }, readInt())
}

internal class WorldRecord(val key: String, val latest: Map<Int, ByteArray>, val transition: ByteArray?, val chat: ByteArray?, val world: ByteArray) {
	fun encode(): ByteArray {
		val bytes = ByteArrayOutputStream()
		DataOutputStream(bytes).use { out ->
			out.writeUTF(key)
			out.writeInt(latest.size)
			for ((id, frame) in latest) {
				out.writeInt(id)
				out.writeBlob(frame)
			}
			for (optional in listOf(transition, chat)) {
				out.writeBoolean(optional != null)
				optional?.let { out.writeBlob(it) }
			}
			out.write(world)
		}
		return bytes.toByteArray()
	}

	companion object {
		fun decode(payload: ByteArray): WorldRecord = DataInputStream(ByteArrayInputStream(payload)).use { input ->
			val key = input.readUTF()
			val latest = LinkedHashMap<Int, ByteArray>()
			repeat(input.readInt()) { latest[input.readInt()] = input.readBlob() }
			val transition = if (input.readBoolean()) input.readBlob() else null
			val chat = if (input.readBoolean()) input.readBlob() else null
			WorldRecord(key, latest, transition, chat, input.readAllBytes())
		}
	}
}

internal class Checkpoint(
	val tick: Int,
	val world: CapturedWorld,
	val latest: Map<Int, ByteArray>,
	val carried: Map<String, ReplayRecord>,
	val slots: Map<Int, ByteArray>,
	val chat: ByteArray?,
)

private fun carryKey(record: ReplayRecord): String? = when (record.type) {
	ReplayFile.SNAPSHOT -> "snapshot"
	ReplayFile.SCREEN_TRANSITION -> "transition"
	ReplayFile.SCREEN_STATE -> "state"
	ReplayFile.CHANNEL -> decodeChannel(record.payload)?.let { "channel:${it.first}" }
	else -> null
}

abstract class KeyframeCore {
	private val logger = LoggerFactory.getLogger(KeyframeMod.MOD_ID)

	protected abstract val blockedConfig: BitSet?
	protected abstract val blockedPlay: BitSet
	protected abstract val loginPlay: BitSet
	protected abstract val worldChangePlay: BitSet
	protected abstract val noisyPlay: BitSet
	protected abstract val chatPlay: BitSet
	internal open val latestPlay = BitSet()

	protected open val hidesLoadingScreen = false

	protected open val levelReady: Boolean
		get() = true

	protected abstract fun openChannel(header: ReplayHeader): Pair<EmbeddedChannel, Connection>

	protected abstract fun frame(payload: ByteArray, skips: (Int) -> Boolean): Any?

	internal abstract fun clearWorld(level: ClientLevel, player: LocalPlayer)

	internal abstract fun scaleTicks(session: Session, rate: Float)

	protected open fun started() {}

	protected open fun stopped() {}

	protected open fun ticked(tick: Int) {}

	open fun sampleChatHistory(): ByteArray? = null

	protected open fun onChatHistory(payload: ByteArray) {}

	protected open fun onChatLine(payload: ByteArray) {}

	internal open fun captureWorld(channel: EmbeddedChannel, previous: CapturedWorld?): CapturedWorld? = null

	internal open fun restoreWorld(channel: EmbeddedChannel, world: CapturedWorld): List<ByteArray>? = null

	internal open fun restored(world: CapturedWorld) {}

	internal open fun captureLive(previous: CapturedWorld?): CapturedWorld? = null

	internal open fun worldKey(): String? = null

	internal open fun encodeWorld(world: CapturedWorld): ByteArray? = null

	internal open fun decodeWorld(bytes: ByteArray): CapturedWorld? = null

	internal open fun observeRecorded(payload: ByteArray, id: Int) {}

	private var session: Session? = null
	private var tickEnded = 0L
	private var burst = 0

	val active: Boolean
		get() = session != null

	private var optionsSaveDeferred = false

	fun deferOptionsSave(): Boolean {
		if (active) optionsSaveDeferred = true
		return active
	}

	val tick: Int
		get() = session?.tick ?: 0

	fun time(partialTick: Float): Double {
		val session = session ?: return 0.0
		if (session.preview && !session.playing) return session.tick.toDouble()
		return session.tick + partialTick.toDouble()
	}

	val previewing: Boolean
		get() = session?.preview == true

	val file: Path?
		get() = session?.file

	val silentExport: Boolean
		get() = session?.export?.audio == false

	val blocksInput: Boolean
		get() = active && !previewing

	private var replayingChat = false

	val blocksChat: Boolean
		get() = active && !replayingChat

	val mutesChatEvents: Boolean
		get() = session?.let { it.export == null } == true

	val loaded: Boolean
		get() = Minecraft.getInstance().let { it.level != null && it.gui.screen() !is LevelLoadingScreen } && levelReady

	val inMenu: Boolean
		get() = session?.worldChanged == true && Minecraft.getInstance().level == null

	val settled: Boolean
		get() = session?.let { (loaded || inMenu) && it.tick >= it.rollTo } == true

	val rolling: Boolean
		get() = session?.let { it.preview && it.tick < it.rollTo } == true

	val quietLeadIn: Boolean
		get() = session?.let { it.export?.quietLeadIn == true && it.tick < it.clip.start } == true

	val canRewind: Boolean
		get() = session?.let { !it.worldChanged || it.checkpoints.any { checkpoint -> checkpoint.tick < it.tick } || fileWorld(it, it.tick - 1) != null } == true

	val held: Boolean
		get() = session?.let { it.preview && !it.playing && it.settle == 0 && it.tick >= it.rollTo && loaded } == true

	var playing: Boolean
		get() = session?.playing == true
		set(value) {
			session?.playing = value
		}

	var speed: Int
		get() = session?.speed ?: 1
		set(value) {
			session?.speed = value
		}

	var clipSpeed: Float
		get() = session?.clipSpeed ?: 1f
		set(value) {
			session?.clipSpeed = value
		}

	var timeOfDay: Int?
		get() = session?.timeOfDay
		set(value) {
			session?.timeOfDay = value
		}

	fun dayTime(original: Long): Long = timeOfDay?.let { original - Math.floorMod(original, DAY_TICKS.toLong()) + it } ?: original

	@JvmOverloads
	fun start(
		file: Path,
		export: ExportSettings? = null,
		range: Clip? = null,
		preview: Boolean = false,
		entries: List<Int> = emptyList(),
		worlds: List<Int> = emptyList(),
	) {
		val mc = Minecraft.getInstance()
		check(session == null && mc.level == null) { "Keyframe starts only from outside a world" }
		Recorder.finish()
		val protocol = SharedConstants.getCurrentVersion().protocolVersion()
		val clip = range ?: ReplayReader(file, protocol).use { it.lastClip() } ?: error("$file has no recorded clip")
		if (export?.audio == true) AudioCapture.arm()
		val reader = ReplayReader(file, protocol)
		val (channel, connection) = openChannel(reader.header)
		val session = Session(file, reader, channel, connection, clip, export, preview, entries, worlds)
		session.origin = entryBefore(entries, session.rollTo)
		this.session = session
		FreeCamera.reset()
		export?.let { FreeCamera.load(it.camera, it.cameraEase) }
		Puppet.begin(sideReader(session))
		ScreenReplay.begin(sideReader(session))
		Voice.begin(sideReader(session), export != null)
		skipToOrigin(session)
		ServerPacks.replay(file, protocol, clip.start)
		started()
	}

	fun moveTo(tick: Int): Boolean {
		val session = session ?: return false
		val entry = entryBefore(session.entries, tick)
		val checkpoint = session.checkpoints.lastOrNull { it.tick <= tick }
		if (tick >= session.tick) {
			if (checkpoint != null && checkpoint.tick - session.tick > SKIP_AHEAD_TICKS && restore(session, checkpoint, tick)) return true
			if (entry > session.tick) return false
			seek(tick)
			return true
		}
		val world = fileWorld(session, tick)
		if (world != null && (checkpoint == null || world > checkpoint.tick) && restoreFile(session, world, tick)) return true
		if (checkpoint != null && restore(session, checkpoint, tick)) return true
		return entry == session.origin && rewind(tick)
	}

	private fun seek(tick: Int) {
		val session = session ?: return
		if (tick <= session.tick) return
		session.rollTo = tick
		session.settle = SETTLE_TICKS
	}

	private fun rewind(tick: Int): Boolean {
		val session = session ?: return false
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return false
		val player = mc.player ?: return false
		if (!session.preview || !loaded || session.worldChanged) return false
		val readers = openReaders(session, 0, session.origin) ?: return false
		swapReaders(session, readers)
		session.tick = 0
		session.pending = null
		session.rollTo = tick
		session.settle = SETTLE_TICKS
		session.rewound = true
		session.latest.clear()
		session.carried.clear()
		clearWorld(level, player)
		skipToOrigin(session)
		return true
	}

	private fun restore(session: Session, checkpoint: Checkpoint, tick: Int): Boolean {
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return false
		val player = mc.player ?: return false
		if (!session.preview || !loaded) return false
		val frames = try {
			restoreWorld(session.channel, checkpoint.world)
		} catch (e: Exception) {
			logger.warn("Could not restore checkpoint at tick {}", checkpoint.tick, e)
			null
		} ?: return false
		val readers = openReaders(session, checkpoint.tick + 1, checkpoint.tick) ?: return false
		swapReaders(session, readers)
		session.tick = checkpoint.tick
		session.rollTo = maxOf(tick, checkpoint.tick)
		session.settle = SETTLE_TICKS
		session.rewound = true
		session.latest = LinkedHashMap(checkpoint.latest)
		session.carried = LinkedHashMap(checkpoint.carried)
		clearWorld(level, player)
		session.latest.values.forEach(::feedFrame)
		frames.forEach(::feedFrame)
		restored(checkpoint.world)
		checkpoint.chat?.let(::onChatHistory)
		for (key in listOf("transition", "state")) checkpoint.carried[key]?.let { carry(session, it) }
		checkpoint.carried.filterKeys { it.startsWith("channel:") }.values.forEach { carry(session, it) }
		checkpoint.carried["snapshot"]?.let { carry(session, it) }
		Puppet.restoreSlots(checkpoint.slots)
		session.pending = generateSequence { session.reader.next { _, recordTick -> recordTick > checkpoint.tick } }.firstOrNull { it.tick > checkpoint.tick }
		return true
	}

	private fun fileWorld(session: Session, tick: Int): Int? {
		val segment = entryBefore(session.entries, tick)
		if (segment != entryBefore(session.entries, maxOf(session.tick, session.origin))) return null
		return session.worlds.lastOrNull { it <= tick && it !in session.badWorlds && entryBefore(session.entries, it) == segment }
	}

	private fun jumpAhead(session: Session): Boolean {
		val world = fileWorld(session, session.rollTo) ?: return false
		val checkpoint = session.checkpoints.lastOrNull { it.tick <= session.rollTo }?.tick ?: session.tick
		return world - maxOf(session.tick, checkpoint) > SKIP_AHEAD_TICKS && restoreFile(session, world, session.rollTo)
	}

	private fun restoreFile(session: Session, at: Int, tick: Int): Boolean {
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return false
		val player = mc.player ?: return false
		if (!session.preview || !loaded) return false
		val readers = openReaders(session, at, at) ?: return false
		val prepared = try {
			val payload = generateSequence { readers[0].next { type, recordTick -> type == ReplayFile.WORLD && recordTick == at } }
				.takeWhile { it.tick <= at }
				.firstOrNull { it.type == ReplayFile.WORLD && it.tick == at }
				?.payload ?: throw IOException("No world snapshot at tick $at")
			val record = WorldRecord.decode(payload)
			if (record.key != worldKey()) throw IOException("World snapshot at tick $at is in another dimension")
			val world = decodeWorld(record.world) ?: throw IOException("Unreadable world snapshot at tick $at")
			Triple(record, world, restoreWorld(session.channel, world) ?: throw IOException("Could not restore world snapshot at tick $at"))
		} catch (e: Exception) {
			logger.warn("Skipping recorded snapshot at tick {}", at, e)
			readers.forEach(ReplayReader::close)
			session.badWorlds += at
			return false
		}
		val (record, world, frames) = prepared
		swapReaders(session, readers)
		session.tick = at - 1
		session.rollTo = maxOf(tick, at)
		session.settle = SETTLE_TICKS
		session.rewound = true
		session.latest = LinkedHashMap(record.latest)
		session.carried.clear()
		clearWorld(level, player)
		session.latest.values.forEach(::feedFrame)
		frames.forEach(::feedFrame)
		restored(world)
		record.chat?.let(::onChatHistory)
		record.transition?.let { carry(session, ReplayRecord(ReplayFile.SCREEN_TRANSITION, at, it)) }
		return true
	}

	private fun openReaders(session: Session, mainFrom: Int, sideFrom: Int): List<ReplayReader>? {
		val protocol = session.reader.header.protocol
		return try {
			listOf(ReplayReader(session.file, protocol).apply { if (mainFrom > 0) skipBefore(mainFrom) }) +
				List(3) { ReplayReader(session.file, protocol).apply { skipBefore(sideFrom) } }
		} catch (e: IOException) {
			logger.warn("Could not reopen {}", session.file, e)
			null
		}
	}

	private fun swapReaders(session: Session, readers: List<ReplayReader>) {
		session.reader.close()
		Puppet.end()
		ScreenReplay.end()
		Channels.clearReplayed()
		session.reader = readers[0]
		Puppet.begin(readers[1])
		ScreenReplay.begin(readers[2])
		Voice.begin(readers[3], session.export != null)
		LocalEvents.clearLoops()
		session.pending = null
	}

	private fun checkpoint(session: Session) {
		if (session.captureFailed || !loaded) return
		val previous = session.checkpoints.lastOrNull { it.tick <= session.tick }
		if (previous != null && session.tick - previous.tick < CHECKPOINT_TICKS) return
		val world = try {
			captureWorld(session.channel, previous?.world)
		} catch (e: Exception) {
			logger.warn("Could not capture a checkpoint at tick {}, rewinds will replay from the session start", session.tick, e)
			session.captureFailed = true
			null
		} ?: return
		val checkpoint = Checkpoint(session.tick, world, LinkedHashMap(session.latest), HashMap(session.carried), HashMap(Puppet.knownSlots), sampleChatHistory())
		val index = session.checkpoints.indexOfFirst { it.tick > session.tick }
		if (index < 0) session.checkpoints += checkpoint else session.checkpoints.add(index, checkpoint)
		if (session.checkpoints.size > MAX_CHECKPOINTS) session.checkpoints.removeAll(session.checkpoints.filterIndexed { i, _ -> i % 2 == 1 }.toSet())
	}

	private fun carry(session: Session, record: ReplayRecord) {
		when (record.type) {
			ReplayFile.SNAPSHOT -> Puppet.onSnapshot(record)
			ReplayFile.SCREEN_TRANSITION -> ScreenReplay.onTransition(record)
			ReplayFile.SCREEN_STATE -> ScreenReplay.onState(record)
			ReplayFile.CHANNEL -> Channels.onRecord(record)
			ReplayFile.CHAT_HISTORY -> onChatHistory(record.payload)
		}
		carryKey(record)?.let { session.carried[it] = record }
	}

	private fun sideReader(session: Session) = ReplayReader(session.file, session.reader.header.protocol).apply { skipBefore(session.origin) }

	private fun skipToOrigin(session: Session) {
		if (session.origin <= 0) return
		val entries = EntryTracker()
		while (true) {
			val record = session.reader.next { type, tick -> tick >= session.origin || type in CARRIED_TYPES } ?: break
			if (entries.isEntry(record) && record.tick >= session.origin) {
				session.pending = record
				session.tick = record.tick - 1
				return
			}
			carry(session, record)
		}
	}

	fun allowsScreen(screen: Screen?): Boolean {
		if (screen is ComposeScreen && screen !is EditorScreen) Editor.stepAside()
		if (!previewing || Editor.away || screen is EditorScreen) return true
		if (screen is LevelLoadingScreen) return !hidesLoadingScreen
		ScreenReplay.adopt(screen)
		if (Minecraft.getInstance().gui.screen() !is EditorScreen) Minecraft.getInstance().gui.setScreen(EditorScreen())
		return false
	}

	@JvmOverloads
	fun stop(next: Screen = TitleScreen()) {
		val session = session ?: return
		this.session = null
		FreeCamera.reset()
		if (Export.active) Export.cancel()
		LocalEvents.clearLoops()
		session.reader.close()
		Puppet.end()
		ScreenReplay.end()
		Voice.end()
		Channels.clearReplayed()
		session.connection.disconnect(Component.literal("Keyframe ended"))
		Minecraft.getInstance().disconnect(next, false)
		stopped()
		AudioCapture.disarm()
		if (optionsSaveDeferred) {
			optionsSaveDeferred = false
			Minecraft.getInstance().options.save()
		}
	}

	fun endTick() {
		tickEnded = System.nanoTime()
	}

	fun pump() {
		burst = if (System.nanoTime() - tickEnded < CATCH_UP_GAP_NANOS) burst + 1 else 0
		val session = session ?: return
		if (!session.channel.isOpen) return stop(Minecraft.getInstance().gui.screen() ?: TitleScreen())
		LocalEvents.muted { pump(session) }
	}

	private fun pump(session: Session) {
		if (Minecraft.getInstance().gui.overlay() != null) return
		Voice.pump(session.preview && !session.playing)
		if (Minecraft.getInstance().level == null) session.connection.tick()
		ScreenReplay.flush()

		if (session.tick < session.rollTo) {
			if (session.preview && loaded && jumpAhead(session)) return
			val deadline = System.nanoTime() + ROLL_BUDGET_NANOS
			do advance(session) while (session.tick < session.rollTo && System.nanoTime() < deadline)
			return
		}

		if (settled && !quietLeadIn) LocalEvents.settleLoops()

		if (session.preview) {
			if (session.settle > 0) session.settle--
			val rate = session.clipSpeed * if (session.playing) session.speed else 1
			scaleTicks(session, rate)
			if (session.playing && burst < ceil(rate)) {
				if (session.tick < session.clip.end) advance(session)
				ScreenReplay.tickPreview()
			}
			return
		}

		if (session.export != null) {
			if (!loaded && !inMenu && !session.exporting) return advance(session)
			if (!holdForExport(session)) return stop()
			if (!session.exporting) return
		}
		if (session.tick >= session.clip.end) {
			if (session.export == null) stop()
			return
		}
		advance(session)
	}

	private fun holdForExport(session: Session): Boolean {
		if (!session.handedOff) {
			session.handedOff = true
			val ticks = session.clip.end - session.clip.start
			Export.start(session.export!!, exportFrames(ticks, session.export.fps, session.export.speed), session.clip.start)
		}
		if (Export.ticking) {
			session.exporting = true
			return true
		}
		return !session.exporting && Export.busy
	}

	private fun advance(session: Session) {
		advanceRecords(session)
		if (session.preview) checkpoint(session)
	}

	private fun advanceRecords(session: Session) {
		session.tick++
		ticked(session.tick)
		Voice.advance(session.tick, session.tick >= session.rollTo)
		if (session.tick < session.rollTo && loaded) {
			Minecraft.getInstance().gui.hud.tick(false)
			Puppet.ageWhileRolling()
		}
		while (true) {
			val record = session.pending ?: session.reader.next { type, _ -> type != ReplayFile.WORLD } ?: return
			if (record.tick > session.tick) {
				session.pending = record
				return
			}
			session.pending = null
			when (record.type) {
				ReplayFile.CONFIG_FRAME -> blockedConfig?.let { blocked -> if (!session.rewound) feed(record, null) { blocked[it] } }
				ReplayFile.PLAY_FRAME -> {
					val id = packetId(record.payload)
					if (id >= 0 && latestPlay[id]) {
						session.latest.remove(id)
						session.latest[id] = record.payload
					}
					feed(record, chatPlay) { skipsPlay(session, it) }
				}
				ReplayFile.SNAPSHOT, ReplayFile.SCREEN_TRANSITION, ReplayFile.SCREEN_STATE, ReplayFile.CHANNEL, ReplayFile.CHAT_HISTORY -> carry(session, record)
				ReplayFile.EVENT -> LocalEvents.replay(record, session.tick >= session.rollTo)
				ReplayFile.CHAT_LINE -> onChatLine(record.payload)
				ReplayFile.SESSION_BREAK -> crossBreak(session)
			}
		}
	}

	private fun crossBreak(session: Session) {
		LocalEvents.clearLoops()
		session.worldChanged = true
		session.checkpoints.clear()
		session.rewound = false
		Puppet.clearSnapshot()
		ScreenReplay.adopt(null)
		session.connection.disconnect(Component.literal("Keyframe session ended"))
		Minecraft.getInstance().disconnect(if (session.preview) EditorScreen() else TitleScreen(), false)
		val (channel, connection) = openChannel(session.reader.header)
		session.channel = channel
		session.connection = connection
		ServerPacks.push()
	}

	fun onChannelException(cause: Throwable) {
		logger.error("Replayed packet failed", cause)
	}

	private fun skipsPlay(session: Session, id: Int): Boolean {
		if (worldChangePlay[id]) {
			session.worldChanged = true
			session.checkpoints.clear()
			session.rewound = false
		}
		return blockedPlay[id] ||
			(session.rewound && loginPlay[id]) ||
			(session.preview && session.tick < session.rollTo && noisyPlay[id])
	}

	private fun feedFrame(payload: ByteArray) = feed(ReplayRecord(ReplayFile.PLAY_FRAME, session?.tick ?: 0, payload), null) { false }

	private fun feed(record: ReplayRecord, chat: BitSet?, skips: (Int) -> Boolean) {
		try {
			var isChat = false
			val packet = frame(record.payload) { id -> isChat = chat?.get(id) == true; skips(id) } ?: return
			replayingChat = isChat
			try {
				session?.channel?.writeInbound(packet)
			} finally {
				replayingChat = false
			}
		} catch (e: Exception) {
			logger.error("Could not replay frame at tick {}", record.tick, e)
		}
	}

	internal class Session(
		val file: Path,
		var reader: ReplayReader,
		var channel: EmbeddedChannel,
		var connection: Connection,
		val clip: Clip,
		val export: ExportSettings?,
		val preview: Boolean,
		val entries: List<Int>,
		val worlds: List<Int>,
	) {
		var origin = 0
		var rollTo = if (preview) clip.start else clip.start - minOf(clip.start, MAX_PRE_ROLL_TICKS)
		var playing = false
		var speed = 1
		var clipSpeed = 1f
		var timeOfDay = export?.timeOfDay
		var scaled = false
		var settle = SETTLE_TICKS
		var tick = 0
		var pending: ReplayRecord? = null
		var handedOff = false
		var exporting = false
		var rewound = false
		var worldChanged = false
		var captureFailed = false
		val checkpoints = ArrayList<Checkpoint>()
		val badWorlds = HashSet<Int>()
		var latest = LinkedHashMap<Int, ByteArray>()
		var carried = LinkedHashMap<String, ReplayRecord>()
	}
}
