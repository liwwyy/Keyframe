package org.polyfrost.keyframe.playback

//? if >1.8.9 {
import com.mojang.datafixers.util.Pair
import io.netty.buffer.ByteBuf
import io.netty.buffer.ByteBufUtil
//?} else {
/*import com.mojang.authlib.GameProfile
*///?}
import io.netty.buffer.Unpooled
//? if >1.8.9 {
import io.netty.channel.embedded.EmbeddedChannel
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap
//?} else {
/*import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
*///?}
import net.minecraft.client.Minecraft
//? if >1.8.9 {
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.PacketDecoder
import net.minecraft.network.ProtocolInfo
import net.minecraft.network.codec.StreamCodec
//?} else {
/*import net.minecraft.client.world.chunk.ClientChunkCache
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.gui.BossBar
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.player.Player
import net.minecraft.item.FilledMapItem
import net.minecraft.network.NetworkProtocol
import net.minecraft.network.PacketByteBuf
import net.minecraft.network.PacketFlow
*///?}
import net.minecraft.network.protocol.Packet
//? if >1.8.9 {
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.network.protocol.game.ClientboundBossEventPacket
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket
import net.minecraft.network.protocol.game.ClientboundGameEventPacket
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.network.protocol.game.ClientboundSetScorePacket
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.Leashable
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.GameType
//? if <1.21.11
//import net.minecraft.world.entity.ExperienceOrb
//?} else {
/*import net.minecraft.network.packet.s2c.play.AttachEntityS2CPacket
import net.minecraft.network.packet.s2c.play.EntityAttributesS2CPacket
import net.minecraft.network.packet.s2c.play.EntityDataS2CPacket
import net.minecraft.network.packet.s2c.play.EntityEquipmentS2CPacket
import net.minecraft.network.packet.s2c.play.EntityHeadAnglesS2CPacket
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket
import net.minecraft.network.packet.s2c.play.EntityTeleportS2CPacket
import net.minecraft.network.packet.s2c.play.EntityVelocityS2CPacket
import net.minecraft.network.packet.s2c.play.GameEventS2CPacket
import net.minecraft.network.packet.s2c.play.MapDataS2CPacket
import net.minecraft.network.packet.s2c.play.PlayerInfoS2CPacket
import net.minecraft.network.packet.s2c.play.ScoreboardDisplayS2CPacket
import net.minecraft.network.packet.s2c.play.ScoreboardObjectiveS2CPacket
import net.minecraft.network.packet.s2c.play.ScoreboardScoreS2CPacket
import net.minecraft.network.packet.s2c.play.TeamS2CPacket
import net.minecraft.network.packet.s2c.play.WorldBorderS2CPacket
import net.minecraft.network.packet.s2c.play.WorldChunkS2CPacket
import net.minecraft.network.packet.s2c.play.WorldChunksS2CPacket
import net.minecraft.network.chat.Component
*///?}
import net.minecraft.world.level.chunk.LevelChunk
//? if >1.8.9 {
import net.minecraft.world.scores.DisplaySlot
//? if >=1.21.1 <26.2 {
/*import org.polyfrost.keyframe.compat.hud
*///?}
//? if >=1.21.11 <26.2 {
/*import org.polyfrost.keyframe.compat.map
*///?}
import org.polyfrost.keyframe.recording.Recorder
import java.util.EnumSet
import java.util.Optional
import java.util.concurrent.atomic.AtomicReferenceArray

object WorldCapture {
	private val spawnData = Int2IntOpenHashMap()

	private var chunks: AtomicReferenceArray<LevelChunk?>? = null

	fun setChunks(chunks: AtomicReferenceArray<LevelChunk?>) {
		this.chunks = chunks
	}

	fun onAddEntity(id: Int, data: Int) {
		if ((Keyframe.previewing || Recorder.writing) && Minecraft.getInstance().isSameThread) spawnData.put(id, data)
	}

	fun reset() = spawnData.clear()

	internal fun capture(channel: EmbeddedChannel, previous: SavedWorld?): SavedWorld? = encoder(channel)?.let { capture(it, previous) }

	internal fun captureLive(previous: SavedWorld?): SavedWorld? = Recorder.playProtocol?.let { capture(encoder(it), previous) }

	private fun capture(encode: (Packet<*>) -> ByteArray, previous: SavedWorld?): SavedWorld? {
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return null
		val player = mc.player ?: return null
		val connection = mc.connection ?: return null
		settleLight(level)

		val chunks = HashMap<Long, SavedChunk>()
		for (chunk in loadedChunks()) {
			val bytes = encode(chunkPacket(chunk, level))
			val pos = key(chunk)
			val old = previous?.chunks?.get(pos)
			chunks[pos] = if (old != null && old.matches(bytes)) old else SavedChunk(hashOf(bytes), bytes.size, deflate(bytes))
		}

		val frames = ArrayList<ByteArray>()
		fun add(packet: Packet<*>) {
			frames += encode(packet)
		}

		mc.gameMode?.let { add(ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, it.playerMode.id.toFloat())) }
		val rain = level.getRainLevel(1f)
		add(ClientboundGameEventPacket(if (rain > 0f) ClientboundGameEventPacket.START_RAINING else ClientboundGameEventPacket.STOP_RAINING, 0f))
		add(ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rain))
		add(ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1f)))

		val entities = level.entitiesForRendering().filter { it !== player && !it.isRemoved }
		val players = connection.onlinePlayerIds.toSet()
		val listed = connection.listedOnlinePlayers.toSet()
		val entries = players.mapNotNull { uuid ->
			val info = connection.getPlayerInfo(uuid) ?: return@mapNotNull null
			//? if >=1.21.11 {
			ClientboundPlayerInfoUpdatePacket.Entry(uuid, info.profile, info in listed, info.latency, info.gameMode, info.tabListDisplayName, info.showHat(), info.tabListOrder, null)
			//?} else
			//ClientboundPlayerInfoUpdatePacket.Entry(uuid, info.profile, info in listed, info.latency, info.gameMode, info.tabListDisplayName, null)
		}
		val npcs = entities.filterIsInstance<Player>().filter { it.uuid !in players }.map {
			//? if >=1.21.11 {
			ClientboundPlayerInfoUpdatePacket.Entry(it.uuid, it.gameProfile, false, 0, GameType.DEFAULT_MODE, null, true, 0, null)
			//?} else
			//ClientboundPlayerInfoUpdatePacket.Entry(it.uuid, it.gameProfile, false, 0, GameType.DEFAULT_MODE, null, null)
		}
		val actions = EnumSet.allOf(ClientboundPlayerInfoUpdatePacket.Action::class.java).apply { remove(ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT) }
		add(ClientboundPlayerInfoUpdatePacket(actions, emptyList()).also { it.entries = entries + npcs })
//?} else {
/*import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

private const val PLAYER_INFO_ADD = 0
private const val PLAYER_INFO_REMOVE = 4
private const val ALL_SECTIONS = 0xFFFF
private const val DISPLAY_SLOTS = 19
private const val MAP_SIZE = 128

internal class Titles(val title: String, val subtitle: String, val time: Int, val fadeIn: Int, val duration: Int, val fadeOut: Int)

internal class LegacyWorld(
	val world: SavedWorld,
	val bossHealth: Float,
	val bossTimer: Int,
	val bossName: String?,
	val bossSky: Boolean,
	val titles: Titles,
) : CapturedWorld

object WorldCapture {
	private val spawns = Int2ObjectOpenHashMap<ByteArray>()
	private val playerInfoId by lazy { NetworkProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, PlayerInfoS2CPacket()) }
	private val chunkId by lazy { NetworkProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, WorldChunkS2CPacket()) }
	private val chunksId by lazy { NetworkProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, WorldChunksS2CPacket()) }

	fun onSpawn(payload: ByteArray) {
		val buffer = PacketByteBuf(Unpooled.wrappedBuffer(payload))
		buffer.readVarInt()
		val id = buffer.readVarInt()
		synchronized(this) { spawns.put(id, payload) }
	}

	private val maps = IntOpenHashSet()

	fun onMap(payload: ByteArray) {
		val buffer = PacketByteBuf(Unpooled.wrappedBuffer(payload))
		buffer.readVarInt()
		val id = buffer.readVarInt()
		synchronized(this) { maps.add(id) }
	}

	@Synchronized
	fun reset() {
		spawns.clear()
		maps.clear()
	}

	internal fun encode(legacy: LegacyWorld): ByteArray {
		val bytes = ByteArrayOutputStream()
		DataOutputStream(bytes).use { out ->
			out.writeSavedWorld(legacy.world)
			out.writeFloat(legacy.bossHealth)
			out.writeInt(legacy.bossTimer)
			out.writeBoolean(legacy.bossName != null)
			legacy.bossName?.let(out::writeUTF)
			out.writeBoolean(legacy.bossSky)
			with(legacy.titles) {
				out.writeUTF(title)
				out.writeUTF(subtitle)
				for (value in intArrayOf(time, fadeIn, duration, fadeOut)) out.writeInt(value)
			}
		}
		return bytes.toByteArray()
	}

	internal fun decode(bytes: ByteArray): LegacyWorld = DataInputStream(bytes.inputStream()).use { input ->
		LegacyWorld(
			input.readSavedWorld(),
			input.readFloat(),
			input.readInt(),
			if (input.readBoolean()) input.readUTF() else null,
			input.readBoolean(),
			Titles(input.readUTF(), input.readUTF(), input.readInt(), input.readInt(), input.readInt(), input.readInt()),
		)
	}

	@Synchronized
	internal fun capture(previousWorld: LegacyWorld?): LegacyWorld? {
		val previous = previousWorld?.world
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return null
		val player = mc.player ?: return null
		val handler = mc.connection ?: return null

		val chunks = HashMap<Long, SavedChunk>()
		for (chunk in loadedChunks()) {
			val bytes = encode(WorldChunkS2CPacket(chunk, true, ALL_SECTIONS))
			val pos = key(chunk)
			val old = previous?.chunks?.get(pos)
			chunks[pos] = if (old != null && old.matches(bytes)) old else SavedChunk(hashOf(bytes), bytes.size, deflate(bytes))
		}

		val frames = ArrayList<ByteArray>()
		fun add(packet: Packet<*>) {
			frames += encode(packet)
		}

		val entities = level.entities.filter { it !== player && !it.removed && spawns.containsKey(it.id) }
		val infos = handler.onlinePlayers.toList()
		val ids = infos.map { it.profile.id }.toSet()
		val npcs = entities.filterIsInstance<Player>().map { it.gameProfile }.filter { it.id !in ids }
		if (infos.isNotEmpty() || npcs.isNotEmpty()) frames += playerInfo(PLAYER_INFO_ADD) { buffer ->
			buffer.writeVarInt(infos.size + npcs.size)
			fun write(profile: GameProfile, gameMode: Int, ping: Int, name: Component?) {
				buffer.writeUuid(profile.id)
				buffer.writeString(profile.name)
				buffer.writeVarInt(profile.properties.size())
				for (property in profile.properties.values()) {
					buffer.writeString(property.name)
					buffer.writeString(property.value)
					buffer.writeBoolean(property.hasSignature())
					if (property.hasSignature()) buffer.writeString(property.signature)
				}
				buffer.writeVarInt(gameMode)
				buffer.writeVarInt(ping)
				buffer.writeBoolean(name != null)
				if (name != null) buffer.writeText(name)
			}
			for (info in infos) write(info.profile, info.gameMode.id, info.ping, info.tabListDisplayName)
			for (profile in npcs) write(profile, 0, 0, null)
		}
*///?}

		for (entity in entities) {
			//? if >1.8.9 {
			val base = entity.positionCodec.base
			//? if <1.21.11 {
			/*if (entity is ExperienceOrb) {
				add(experienceOrb(entity, base))
				continue
			}
			*///?}
			add(ClientboundAddEntityPacket(entity.id, entity.uuid, base.x, base.y, base.z, entity.xRot, entity.yRot, entity.type, spawnData.get(entity.id), entity.deltaMovement, entity.yHeadRot.toDouble()))
		}
		for (entity in entities + player) {
			entity.entityData.nonDefaultValues?.let { add(ClientboundSetEntityDataPacket(entity.id, it)) }
			if (entity is LivingEntity) {
				val equipment = EquipmentSlot.entries.map { Pair(it, entity.getItemBySlot(it).copy()) }.filterNot { it.second.isEmpty }
				if (equipment.isNotEmpty() && entity !== player) add(ClientboundSetEquipmentPacket(entity.id, equipment))
				val attributes = entity.attributes.syncableAttributes
				if (attributes.isNotEmpty()) add(ClientboundUpdateAttributesPacket(entity.id, attributes))
			}
			if (entity.passengers.isNotEmpty()) add(ClientboundSetPassengersPacket(entity))
			if (entity is Leashable) entity.leashHolder?.let { add(ClientboundSetEntityLinkPacket(entity, it)) }
		}
		for (effect in player.activeEffects) add(ClientboundUpdateMobEffectPacket(player.id, effect, false))

		val scoreboard = level.scoreboard
		for (objective in scoreboard.objectives) {
			add(ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD))
			for (score in scoreboard.listPlayerScores(objective)) {
				add(ClientboundSetScorePacket(score.owner(), objective.name, score.value(), Optional.ofNullable(score.display()), Optional.ofNullable(score.numberFormatOverride())))
			}
		}
		for (slot in DisplaySlot.entries) scoreboard.getDisplayObjective(slot)?.let { add(ClientboundSetDisplayObjectivePacket(slot, it)) }
		for (team in scoreboard.playerTeams) add(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true))

		for (event in (mc.gui.hud.bossOverlay).events.values) {
			add(ClientboundBossEventPacket.createAddPacket(event))
		}
		val hud = mc.gui.hud
		val titleTime = hud.titleTime
		if (titleTime > 0) {
			add(ClientboundSetTitlesAnimationPacket(hud.titleFadeInTime, hud.titleStayTime, hud.titleFadeOutTime))
			hud.subtitle?.let { add(ClientboundSetSubtitleTextPacket(it)) }
			hud.title?.let { add(ClientboundSetTitleTextPacket(it)) }
		}
		return SavedWorld(players, chunks, frames, titleTime)
	}

	internal fun restore(channel: EmbeddedChannel, world: SavedWorld): List<ByteArray>? {
		val mc = Minecraft.getInstance()
		val level = mc.level ?: return null
		val connection = mc.connection ?: return null
		val encode = encoder(channel) ?: return null
		settleLight(level)

		val frames = ArrayList<ByteArray>()
		val gone = connection.onlinePlayerIds.filter { it !in world.players }
		if (gone.isNotEmpty()) frames += encode(ClientboundPlayerInfoRemovePacket(gone))
		val loaded = HashSet<Long>()
		for (chunk in loadedChunks()) {
			val pos = key(chunk)
			loaded += pos
			val saved = world.chunks[pos]
			when {
				saved == null -> frames += encode(ClientboundForgetLevelChunkPacket(chunk.pos))
				!saved.matches(encode(chunkPacket(chunk, level))) -> frames += saved.inflate()
			}
		}
		for ((pos, saved) in world.chunks) if (pos !in loaded) frames += saved.inflate()
		frames += world.frames
		return frames
	}

	internal fun restored(world: SavedWorld) {
		val mc = Minecraft.getInstance()
		if (world.titleTime > 0) (mc.gui.hud).titleTime = world.titleTime
		val connection = mc.connection ?: return
		val npcs = mc.level?.players()?.filter { it.uuid !in world.players }.orEmpty()
		if (npcs.isEmpty()) return
		npcs.forEach { it.skin }
		connection.handlePlayerInfoRemove(ClientboundPlayerInfoRemovePacket(npcs.map { it.uuid }))
	}

	//? if <1.21.11 {
	/*private fun experienceOrb(orb: ExperienceOrb, base: net.minecraft.world.phys.Vec3): Packet<*> {
		val buffer = net.minecraft.network.FriendlyByteBuf(Unpooled.buffer())
		buffer.writeVarInt(orb.id)
		buffer.writeDouble(base.x)
		buffer.writeDouble(base.y)
		buffer.writeDouble(base.z)
		buffer.writeShort(orb.value)
		return try {
			net.minecraft.network.protocol.game.ClientboundAddExperienceOrbPacket.STREAM_CODEC.decode(buffer)
		} finally {
			buffer.release()
		}
	}
	*///?}

	//? if >=26.1 {
	private fun key(chunk: LevelChunk) = chunk.pos.pack()
	//?} else
	//private fun key(chunk: LevelChunk) = chunk.pos.toLong()

	private fun settleLight(level: ClientLevel) {
		while (true) (level.lightUpdateQueue.poll() ?: break).run()
		level.lightEngine.runLightUpdates()
	}

	private fun chunkPacket(chunk: LevelChunk, level: ClientLevel) = ClientboundLevelChunkWithLightPacket(chunk, level.lightEngine, null, null)
			//?} else {
			/*frames += spawns.get(entity.id)
			add(EntityTeleportS2CPacket(entity.id, entity.lastKnownX, entity.lastKnownY, entity.lastKnownZ, angle(entity.yRot), angle(entity.xRot), entity.onGround))
			add(EntityVelocityS2CPacket(entity))
			if (entity is LivingEntity) add(EntityHeadAnglesS2CPacket(entity, angle(entity.headYaw)))
		}
		for (entity in level.globalEntities) spawns.get(entity.id)?.let { frames += it }
		for (entity in entities + player) {
			add(EntityDataS2CPacket(entity.id, entity.syncedData, true))
			if (entity is LivingEntity) {
				if (entity !== player) for (slot in 0..4) entity.getEquipment(slot)?.let { add(EntityEquipmentS2CPacket(entity.id, slot, it.copy())) }
				val attributes = entity.attributes.all
				if (attributes.isNotEmpty()) add(EntityAttributesS2CPacket(entity.id, attributes))
			}
		}
		for (entity in entities + player) {
			entity.vehicle?.let { add(AttachEntityS2CPacket(0, entity, it)) }
			if (entity is Mob) entity.leashHolder?.let { add(AttachEntityS2CPacket(1, entity, it)) }
		}
		for (effect in player.activeEffects) add(EntityStatusEffectS2CPacket(player.id, effect))

		val scoreboard = level.scoreboard
		for (objective in scoreboard.objectives) {
			add(ScoreboardObjectiveS2CPacket(objective, 0))
			for (score in scoreboard.getScores(objective)) add(ScoreboardScoreS2CPacket(score))
		}
		for (slot in 0 until DISPLAY_SLOTS) scoreboard.getDisplayObjective(slot)?.let { add(ScoreboardDisplayS2CPacket(slot, it)) }
		for (team in scoreboard.teams) {
			if (team.color == null) team.color = net.minecraft.ChatFormatting.RESET
			add(TeamS2CPacket(team, 0))
		}

		add(WorldBorderS2CPacket(level.worldBorder, WorldBorderS2CPacket.Type.INITIALIZE))
		mc.gameMode?.let { add(GameEventS2CPacket(3, it.gameMode.id.toFloat())) }
		val rain = level.getRainLevel(1f)
		add(GameEventS2CPacket(if (rain > 0f) 1 else 2, 0f))
		add(GameEventS2CPacket(7, rain))
		add(GameEventS2CPacket(8, level.getThunderLevel(1f)))
		for (chunk in loadedChunks()) for (blockEntity in chunk.blockEntities.values) blockEntity.createUpdatePacket()?.let(::add)
		for (id in maps) FilledMapItem.getMapData(id, level)?.let { add(MapDataS2CPacket(id, it.scale, it.decorations.values, it.colors, 0, 0, MAP_SIZE, MAP_SIZE)) }

		val gui = mc.gui
		val titles = Titles(
			gui.title.orEmpty(), gui.subtitle.orEmpty(), gui.titleTime,
			gui.titleFadeInTime, gui.titleDuration, gui.titleFadeOutTime,
		)
		val world = SavedWorld(ids, chunks, frames)
		return LegacyWorld(world, BossBar.health, BossBar.timer, BossBar.name, BossBar.modifiesSkyColor, titles)
	}

	internal fun restore(legacy: LegacyWorld): List<ByteArray>? {
		val world = legacy.world
		val mc = Minecraft.getInstance()
		val handler = mc.connection ?: return null
		val frames = ArrayList<ByteArray>()
		val gone = handler.onlinePlayers.map { it.profile.id }.filter { it !in world.players }
		if (gone.isNotEmpty()) frames += playerInfo(PLAYER_INFO_REMOVE) { buffer ->
			buffer.writeVarInt(gone.size)
			gone.forEach { uuid: UUID -> buffer.writeUuid(uuid) }
		}
		val loaded = HashSet<Long>()
		for (chunk in loadedChunks()) {
			val pos = key(chunk)
			loaded += pos
			val saved = world.chunks[pos]
			when {
				saved == null -> frames += encode(WorldChunkS2CPacket(chunk, true, 0))
				!saved.matches(encode(WorldChunkS2CPacket(chunk, true, ALL_SECTIONS))) -> {
					frames += encode(WorldChunkS2CPacket(chunk, true, 0))
					frames += loadable(saved.inflate())
				}
			}
		}
		for ((pos, saved) in world.chunks) if (pos !in loaded) frames += loadable(saved.inflate())
		frames += world.frames
		BossBar.health = legacy.bossHealth
		BossBar.timer = legacy.bossTimer
		BossBar.name = legacy.bossName
		BossBar.modifiesSkyColor = legacy.bossSky
		val gui = mc.gui
		with(legacy.titles) {
			gui.title = title
			gui.subtitle = subtitle
			gui.titleTime = time
			gui.titleFadeInTime = fadeIn
			gui.titleDuration = duration
			gui.titleFadeOutTime = fadeOut
		}
		return frames
	}

	internal fun restored(legacy: LegacyWorld) {
		val mc = Minecraft.getInstance()
		val handler = mc.connection ?: return
		val npcs = mc.level?.players?.filterIsInstance<AbstractClientPlayer>()?.filter { it.gameProfile.id !in legacy.world.players }.orEmpty()
		if (npcs.isEmpty()) return
		npcs.forEach { it.hasInfo() }
		val ids = npcs.map { it.gameProfile.id }.toSet()
		handler.onlinePlayers.removeIf { it.profile.id in ids }
	}

	private fun loadable(bytes: ByteArray): ByteArray {
		val input = PacketByteBuf(Unpooled.wrappedBuffer(bytes))
		if (input.readVarInt() != chunkId) return bytes
		val packet = WorldChunkS2CPacket().apply { read(input) }
		if (!packet.isFull || packet.sections != 0) return bytes
		val buffer = PacketByteBuf(Unpooled.buffer())
		buffer.writeVarInt(chunksId)
		buffer.writeBoolean(true)
		buffer.writeVarInt(1)
		buffer.writeInt(packet.chunkX)
		buffer.writeInt(packet.chunkZ)
		buffer.writeShort(0)
		buffer.writeBytes(packet.chunkData)
		return bytes(buffer)
	}

	private fun angle(degrees: Float) = (degrees * 256f / 360f).toInt().toByte()

	private fun key(chunk: LevelChunk) = (chunk.chunkX.toLong() shl 32) or (chunk.chunkZ.toLong() and 0xFFFFFFFFL)
			*///?}

	private fun loadedChunks(): List<LevelChunk> {
		//? if >1.8.9 {
		val chunks = chunks ?: return emptyList()
		return (0 until chunks.length()).mapNotNull(chunks::get)
	}

	private fun encoder(channel: EmbeddedChannel): ((Packet<*>) -> ByteArray)? {
		val decoder = channel.pipeline().get(PacketDecoder::class.java) ?: return null
		return encoder(decoder.protocolInfo)
	}

	private fun encoder(protocol: ProtocolInfo<*>): (Packet<*>) -> ByteArray {
		// The codec checks each packet against the chosen protocol at encode time.
		@Suppress("UNCHECKED_CAST")
		val codec = protocol.codec() as StreamCodec<ByteBuf, Packet<*>>
		return { packet ->
			val buffer = Unpooled.buffer()
			try {
				codec.encode(buffer, packet)
				ByteBufUtil.getBytes(buffer)
			} finally {
				buffer.release()
			}
		}
		//?} else {
		/*val level = Minecraft.getInstance().level ?: return emptyList()
		return (level.chunkSource as ClientChunkCache).chunks.toList()
	}

	private fun playerInfo(action: Int, body: (PacketByteBuf) -> Unit): ByteArray {
		val buffer = PacketByteBuf(Unpooled.buffer())
		buffer.writeVarInt(playerInfoId)
		buffer.writeVarInt(action)
		body(buffer)
		return bytes(buffer)
	}

	private fun encode(packet: Packet<*>): ByteArray {
		val buffer = PacketByteBuf(Unpooled.buffer())
		buffer.writeVarInt(NetworkProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, packet))
		packet.write(buffer)
		return bytes(buffer)
	}

	private fun bytes(buffer: PacketByteBuf): ByteArray {
		val out = ByteArray(buffer.readableBytes())
		buffer.readBytes(out)
		buffer.release()
		return out
		*///?}
	}
}
