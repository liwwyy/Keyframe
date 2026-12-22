package org.polyfrost.keyframe.playback

import com.mojang.authlib.GameProfile
import io.netty.buffer.Unpooled
//? if 1.8.9 {
/*import io.netty.channel.Channel
*///?}
import io.netty.channel.ChannelHandlerContext
//? if 1.8.9 {
/*import io.netty.channel.ChannelInitializer
*///?}
import io.netty.channel.ChannelOutboundHandlerAdapter
import io.netty.channel.ChannelPromise
import io.netty.channel.embedded.EmbeddedChannel
//? if >1.8.9 {
import io.netty.handler.flow.FlowControlHandler
//?}
import io.netty.util.ReferenceCountUtil
import net.minecraft.client.Minecraft
//? if 1.8.9 {
/*import net.minecraft.client.world.chunk.ClientChunkCache
import net.minecraft.client.player.LocalPlayer
*///?}
import net.minecraft.client.multiplayer.ClientLevel
//? if >1.8.9 {
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl
import net.minecraft.client.multiplayer.ClientRegistryLayer
import net.minecraft.client.multiplayer.CommonListenerCookie
//? if >=26.4
import net.minecraft.commands.SuggestionBox
//? if >=1.21.11
import net.minecraft.client.multiplayer.LevelLoadTracker
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.telemetry.TelemetryEventSender
import net.minecraft.client.telemetry.WorldSessionTelemetryManager
//?} else {
/*import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.client.multiplayer.ServerData
*///?}
import net.minecraft.network.Connection
//? if >1.8.9 {
import net.minecraft.network.ProtocolInfo
import net.minecraft.network.UnconfiguredPipelineHandler
import net.minecraft.network.VarInt
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.network.protocol.PacketType
import net.minecraft.network.protocol.common.CommonPacketTypes
import net.minecraft.network.protocol.configuration.ConfigurationPacketTypes
import net.minecraft.network.protocol.configuration.ConfigurationProtocols
import net.minecraft.network.protocol.cookie.CookiePacketTypes
import net.minecraft.network.protocol.game.GamePacketTypes
import net.minecraft.network.protocol.game.GameProtocols
import net.minecraft.server.ServerLinks
import net.minecraft.world.entity.Entity
import net.minecraft.world.flag.FeatureFlags
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.mojang.serialization.DynamicOps
import com.mojang.serialization.JsonOps
//? if >=26.1 {
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.client.multiplayer.chat.GuiMessageSource
import net.minecraft.client.multiplayer.chat.GuiMessageTag
//?} else {
/*import net.minecraft.client.GuiMessage
*///?}
import net.minecraft.client.multiplayer.chat.ChatListener
import net.minecraft.network.chat.ChatType
import net.minecraft.network.chat.PlayerChatMessage
import java.time.Instant
import net.minecraft.core.RegistryAccess
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
//? if >=1.21.1 <26.2 {
/*import org.polyfrost.keyframe.compat.hud
import org.polyfrost.keyframe.compat.overlay
*///?}
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.polyfrost.keyframe.editor.TICKS_PER_SECOND
import org.polyfrost.keyframe.recording.ReplayHeader
import java.util.BitSet
import java.util.UUID

object Keyframe : KeyframeCore() {
	private val BLOCKED_TYPES by lazy {
		setOf(
			CommonPacketTypes.CLIENTBOUND_RESOURCE_PACK_PUSH,
			CommonPacketTypes.CLIENTBOUND_DISCONNECT,
			CommonPacketTypes.CLIENTBOUND_TRANSFER,
			CookiePacketTypes.CLIENTBOUND_COOKIE_REQUEST,
			CommonPacketTypes.CLIENTBOUND_STORE_COOKIE,
			//? if >=1.21.11 {
			CommonPacketTypes.CLIENTBOUND_SHOW_DIALOG,
			ConfigurationPacketTypes.CLIENTBOUND_CODE_OF_CONDUCT,
			//?}
			//? if >=26.4 {
			CommonPacketTypes.CLIENTBOUND_COMMANDS,
			//?} else
			//GamePacketTypes.CLIENTBOUND_COMMANDS,
		)
	}
	override val blockedConfig by lazy { packetIds(ConfigurationProtocols.CLIENTBOUND_TEMPLATE.details(), BLOCKED_TYPES) }
	override val blockedPlay by lazy { playIds(BLOCKED_TYPES) }
	override val loginPlay by lazy { playIds(setOf(GamePacketTypes.CLIENTBOUND_LOGIN)) }
	override val worldChangePlay by lazy { playIds(setOf(GamePacketTypes.CLIENTBOUND_RESPAWN, GamePacketTypes.CLIENTBOUND_START_CONFIGURATION)) }
	override val noisyPlay by lazy {
		playIds(
			setOf(
				GamePacketTypes.CLIENTBOUND_SOUND,
				GamePacketTypes.CLIENTBOUND_SOUND_ENTITY,
				GamePacketTypes.CLIENTBOUND_LEVEL_PARTICLES,
				GamePacketTypes.CLIENTBOUND_LEVEL_EVENT,
			),
		)
	}
	override val chatPlay by lazy {
		playIds(setOf(GamePacketTypes.CLIENTBOUND_SYSTEM_CHAT, GamePacketTypes.CLIENTBOUND_PLAYER_CHAT, GamePacketTypes.CLIENTBOUND_DISGUISED_CHAT))
	}

	override val latestPlay by lazy {
		playIds(
			setOf(
				GamePacketTypes.CLIENTBOUND_SET_TIME,
				GamePacketTypes.CLIENTBOUND_SET_HEALTH,
				GamePacketTypes.CLIENTBOUND_SET_EXPERIENCE,
				GamePacketTypes.CLIENTBOUND_PLAYER_ABILITIES,
				GamePacketTypes.CLIENTBOUND_TAB_LIST,
				GamePacketTypes.CLIENTBOUND_INITIALIZE_BORDER,
				GamePacketTypes.CLIENTBOUND_SET_BORDER_CENTER,
				GamePacketTypes.CLIENTBOUND_SET_BORDER_LERP_SIZE,
				GamePacketTypes.CLIENTBOUND_SET_BORDER_SIZE,
				GamePacketTypes.CLIENTBOUND_SET_BORDER_WARNING_DELAY,
				GamePacketTypes.CLIENTBOUND_SET_BORDER_WARNING_DISTANCE,
				GamePacketTypes.CLIENTBOUND_SET_DEFAULT_SPAWN_POSITION,
				GamePacketTypes.CLIENTBOUND_SET_CHUNK_CACHE_RADIUS,
				GamePacketTypes.CLIENTBOUND_SET_CHUNK_CACHE_CENTER,
				GamePacketTypes.CLIENTBOUND_SET_SIMULATION_DISTANCE,
				GamePacketTypes.CLIENTBOUND_TICKING_STATE,
				GamePacketTypes.CLIENTBOUND_CHANGE_DIFFICULTY,
			),
		)
	}

	override fun captureWorld(channel: EmbeddedChannel, previous: CapturedWorld?): CapturedWorld? = WorldCapture.capture(channel, previous as SavedWorld?)

	override fun restoreWorld(channel: EmbeddedChannel, world: CapturedWorld): List<ByteArray>? = WorldCapture.restore(channel, world as SavedWorld)

	override fun restored(world: CapturedWorld) = WorldCapture.restored(world as SavedWorld)

	override fun captureLive(previous: CapturedWorld?): CapturedWorld? = WorldCapture.captureLive(previous as SavedWorld?)

	override fun worldKey(): String? = Minecraft.getInstance().level?.dimension()?.toString()

	override fun encodeWorld(world: CapturedWorld): ByteArray =
		ByteArrayOutputStream().also { bytes -> DataOutputStream(bytes).use { it.writeSavedWorld(world as SavedWorld) } }.toByteArray()

	override fun decodeWorld(bytes: ByteArray): CapturedWorld = DataInputStream(bytes.inputStream()).use { it.readSavedWorld() }

	override fun started() = WorldCapture.reset()

	//? if >=1.21.11 {
	override val hidesLoadingScreen = true

	override val levelReady: Boolean
		get() = Minecraft.getInstance().connection?.hasClientLoaded() == true
	//?}

	override fun openChannel(header: ReplayHeader): Pair<EmbeddedChannel, Connection> {
		val channel = EmbeddedChannel(false, false)
		val connection = Connection(PacketFlow.CLIENTBOUND)
		val pipeline = channel.pipeline()
		Connection.configureInMemoryPipeline(pipeline, PacketFlow.CLIENTBOUND)
		connection.configurePacketHandler(pipeline)
		pipeline.remove(FlowControlHandler::class.java)
		pipeline.addAfter("hackfix", "keyframe:outbound_dropper", OutboundDropper())
		channel.register()
		connection.setupInboundProtocol(
			ConfigurationProtocols.CLIENTBOUND,
			ClientConfigurationPacketListenerImpl(Minecraft.getInstance(), connection, cookie(header)),
		)
		return channel to connection
	}

	override fun frame(payload: ByteArray, skips: (Int) -> Boolean): Any? {
		val frame = Unpooled.wrappedBuffer(payload)
		val id = VarInt.read(frame)
		frame.readerIndex(0)
		return if (skips(id)) null else frame
	}

	override fun clearWorld(level: ClientLevel, player: LocalPlayer) {
		level.entitiesForRendering().filter { it !== player }.forEach { level.removeEntity(it.id, Entity.RemovalReason.DISCARDED) }
		player.inventory.clearContent()
		val scoreboard = level.scoreboard
		scoreboard.objectives.toList().forEach(scoreboard::removeObjective)
		scoreboard.playerTeams.toList().forEach(scoreboard::removePlayerTeam)
		player.activeEffectsMap.clear()
		level.getBlockStatePredictionHandler().serverVerifiedStates.clear()
		Minecraft.getInstance().gui.hud.onDisconnected()
	}

	override fun scaleTicks(session: KeyframeCore.Session, rate: Float) {
		if (!session.scaled && rate == 1f) return
		Minecraft.getInstance().level?.tickRateManager()?.setTickRate(TICKS_PER_SECOND * rate)
		session.scaled = rate != 1f
	}

	override fun stopped() {
		Minecraft.getInstance().gui.hud.chat.clearMessages(true)
		//? if >=1.21.11
		Minecraft.getInstance().gui.hud.chat.discardDraft()
	}

	override fun sampleChatHistory(): ByteArray? {
		val hud = Minecraft.getInstance().gui.hud
		val messages = (hud.chat).allMessages.toList()
		if (messages.isEmpty()) return null
		val ops = chatOps()
		val bytes = ByteArrayOutputStream()
		DataOutputStream(bytes).use { out ->
			out.writeInt(messages.size)
			for (message in messages) {
				val json = encodeChat(ops, message.content()).toByteArray(Charsets.UTF_8)
				out.writeInt(hud.guiTicks - message.addedTime())
				out.writeInt(json.size)
				out.write(json)
			}
		}
		return bytes.toByteArray()
	}

	override fun onChatHistory(payload: ByteArray) {
		val hud = Minecraft.getInstance().gui.hud
		val messages = (hud.chat).allMessages
		val ops = chatOps()
		DataInputStream(ByteArrayInputStream(payload)).use { input ->
			repeat(input.readInt()) {
				val age = input.readInt()
				val json = String(input.readNBytes(input.readInt()), Charsets.UTF_8)
				val content = runCatching { ComponentSerialization.CODEC.parse(ops, JsonParser.parseString(json)).getOrThrow() }.getOrNull() ?: return@repeat
				//? if >=26.1 {
				messages.add(GuiMessage(hud.guiTicks - age, content, null, GuiMessageSource.SYSTEM_SERVER, null))
				//?} else
				//messages.add(GuiMessage(hud.guiTicks - age, content, null, null))
			}
		}
		hud.chat.rescaleChat()
	}

	fun showSystemChat(message: Component, overlay: Boolean) {
		val hud = Minecraft.getInstance().gui.hud
		//? if >=26.1 {
		hud.chat.addServerSystemMessage(message)
		//?} else
		//if (overlay) hud.setOverlayMessage(message, false) else hud.chat.addMessage(message)
	}

	fun showOverlay(message: Component) = Minecraft.getInstance().gui.hud.setOverlayMessage(message, false)

	fun showPlayerChat(listener: ChatListener, message: PlayerChatMessage, bound: ChatType.Bound) {
		if (message.isFullyFiltered) return
		val decorated = bound.decorate(message.decoratedContent())
		val tag = listener.evaluateTrustLevel(message, decorated, Instant.now()).createTag(message)
		//? if >=26.1 {
		Minecraft.getInstance().gui.hud.chat.addPlayerMessage(decorated, message.signature(), tag)
		//?} else
		//Minecraft.getInstance().gui.hud.chat.addMessage(decorated, message.signature(), tag)
	}

	fun showDisguisedChat(message: Component, bound: ChatType.Bound) {
		val decorated = bound.decorate(message)
		//? if >=26.1 {
		Minecraft.getInstance().gui.hud.chat.addPlayerMessage(decorated, null, GuiMessageTag.system())
		//?} else
		//Minecraft.getInstance().gui.hud.chat.addMessage(decorated)
	}

	private fun chatOps(): DynamicOps<JsonElement> =
		(Minecraft.getInstance().level?.registryAccess() ?: RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
			.createSerializationContext(JsonOps.INSTANCE)

	private fun encodeChat(ops: DynamicOps<JsonElement>, content: Component): String =
		ComponentSerialization.CODEC.encodeStart(ops, content).result()
			.orElseGet { ComponentSerialization.CODEC.encodeStart(ops, Component.literal(content.string)).getOrThrow() }
			.toString()

	private fun playIds(types: Set<PacketType<*>>): BitSet = packetIds(GameProtocols.CLIENTBOUND_TEMPLATE.details(), types)

	private fun packetIds(details: ProtocolInfo.Details, types: Set<PacketType<*>>): BitSet {
		val ids = BitSet()
		details.listPackets { type, id -> if (type in types) ids.set(id) }
		return ids
	}

	private fun cookie(header: ReplayHeader) = CommonListenerCookie(
		//? if >=1.21.11
		LevelLoadTracker(),
		GameProfile(header.uuid, header.name),
		//? if >=26.2 {
		WorldSessionTelemetryManager(TelemetryEventSender.DISABLED, false, null, null, UUID.randomUUID()),
		//?} else
		//WorldSessionTelemetryManager(TelemetryEventSender.DISABLED, false, null, null),
		ClientRegistryLayer.createRegistryAccess().compositeAccess(),
		FeatureFlags.DEFAULT_FLAGS,
		null,
		null,
		null,
		mapOf(),
		null,
		//? if >=1.21.11 {
		mapOf(),
		ServerLinks.EMPTY,
		hashMapOf(),
		false,
		//? if >=26.4
		SuggestionBox.EMPTY,
		//?} else {
		/*false,
		mapOf(),
		ServerLinks.EMPTY,
		*///?}
	)

	private class OutboundDropper : ChannelOutboundHandlerAdapter() {
		override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
			if (msg is UnconfiguredPipelineHandler.InboundConfigurationTask) {
				ctx.write(msg, promise)
			} else {
				ReferenceCountUtil.release(msg)
				promise.setSuccess()
			}
		}
	}
}
//?} else {
/*import net.minecraft.network.NetworkProtocol
import net.minecraft.network.PacketByteBuf
import net.minecraft.network.PacketFlow
import net.minecraft.network.protocol.Packet
import net.minecraft.network.packet.s2c.play.AddEntityS2CPacket
import net.minecraft.network.packet.s2c.play.AddExperienceOrbS2CPacket
import net.minecraft.network.packet.s2c.play.AddGlobalEntityS2CPacket
import net.minecraft.network.packet.s2c.play.MapDataS2CPacket
import net.minecraft.network.packet.s2c.play.AddMobS2CPacket
import net.minecraft.network.packet.s2c.play.AddPaintingS2CPacket
import net.minecraft.network.packet.s2c.play.AddPlayerS2CPacket
import net.minecraft.network.packet.s2c.play.DifficultyS2CPacket
import net.minecraft.network.packet.s2c.play.PlayerAbilitiesS2CPacket
import net.minecraft.network.packet.s2c.play.PlayerHealthS2CPacket
import net.minecraft.network.packet.s2c.play.PlayerXpS2CPacket
import net.minecraft.network.packet.s2c.play.SpawnPointS2CPacket
import net.minecraft.network.packet.s2c.play.TabListS2CPacket
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import net.minecraft.network.packet.s2c.play.DisconnectS2CPacket
import net.minecraft.network.packet.s2c.play.LoginS2CPacket
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket
import net.minecraft.network.packet.s2c.play.ResourcePackS2CPacket
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket
import net.minecraft.network.packet.s2c.play.CompressionThresholdS2CPacket
import net.minecraft.network.packet.s2c.play.SoundEventS2CPacket
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket
import net.minecraft.client.GuiMessage
import net.minecraft.network.chat.Component
import org.polyfrost.keyframe.compat.ArgentumCompat
import org.polyfrost.keyframe.compat.tick
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.polyfrost.keyframe.recording.Recorder
import org.polyfrost.keyframe.recording.ReplayHeader
import java.nio.ByteBuffer
import java.util.BitSet

private const val MAX_PACKET_ID = 256

object Keyframe : KeyframeCore() {
	override val blockedConfig: BitSet? = null
	override val blockedPlay by lazy {
		playIds { it is ResourcePackS2CPacket || it is DisconnectS2CPacket || it is CompressionThresholdS2CPacket }
	}
	override val loginPlay by lazy { playIds { it is LoginS2CPacket } }
	override val worldChangePlay by lazy { playIds { it is PlayerRespawnS2CPacket } }
	override val noisyPlay by lazy { playIds { it is SoundEventS2CPacket || it is ParticleS2CPacket || it is WorldEventS2CPacket } }
	override val chatPlay by lazy { playIds { it is ChatMessageS2CPacket } }
	override val latestPlay by lazy {
		playIds {
			it is ClientboundSetTimePacket || it is PlayerHealthS2CPacket || it is PlayerXpS2CPacket || it is PlayerAbilitiesS2CPacket ||
				it is TabListS2CPacket || it is SpawnPointS2CPacket || it is DifficultyS2CPacket
		}
	}
	private val spawnPlay by lazy {
		playIds {
			it is AddEntityS2CPacket || it is AddMobS2CPacket || it is AddPlayerS2CPacket ||
			it is AddPaintingS2CPacket || it is AddExperienceOrbS2CPacket || it is AddGlobalEntityS2CPacket
		}
	}
	private val mapPlay by lazy { playIds { it is MapDataS2CPacket } }
	private var keepChunks = false

	override fun captureWorld(channel: EmbeddedChannel, previous: CapturedWorld?): CapturedWorld? = WorldCapture.capture(previous as LegacyWorld?)

	override fun restoreWorld(channel: EmbeddedChannel, world: CapturedWorld): List<ByteArray>? =
		WorldCapture.restore(world as LegacyWorld)?.also { keepChunks = true }

	override fun restored(world: CapturedWorld) = WorldCapture.restored(world as LegacyWorld)

	override fun captureLive(previous: CapturedWorld?): CapturedWorld? = WorldCapture.capture(previous as LegacyWorld?)

	override fun worldKey(): String? = Minecraft.getInstance().level?.dimension?.id?.toString()

	override fun encodeWorld(world: CapturedWorld): ByteArray = WorldCapture.encode(world as LegacyWorld)

	override fun decodeWorld(bytes: ByteArray): CapturedWorld = WorldCapture.decode(bytes)

	override fun observeRecorded(payload: ByteArray, id: Int) {
		if (spawnPlay[id]) WorldCapture.onSpawn(payload)
		if (mapPlay[id]) WorldCapture.onMap(payload)
	}

	override fun openChannel(header: ReplayHeader): Pair<EmbeddedChannel, Connection> {
		val connection = Connection(PacketFlow.CLIENTBOUND)
		val channel = EmbeddedChannel(object : ChannelInitializer<Channel>() {
			override fun initChannel(channel: Channel) {
				channel.pipeline().addLast("packet_handler", connection).addLast(OutboundDropper())
			}
		})
		Minecraft.getInstance().setCurrentServerEntry(ServerData("Keyframe", "", false))
		connection.setProtocol(NetworkProtocol.PLAY)
		connection.setListener(ClientPacketListener(Minecraft.getInstance(), null, connection, GameProfile(header.uuid, header.name)))
		return channel to connection
	}

	override fun frame(payload: ByteArray, skips: (Int) -> Boolean): Any? {
		val frame = PacketByteBuf(Unpooled.wrappedBuffer(payload))
		val id = frame.readVarInt()
		if (skips(id)) return null
		if (spawnPlay[id]) WorldCapture.onSpawn(payload)
		if (mapPlay[id]) WorldCapture.onMap(payload)
		val packet = NetworkProtocol.PLAY.createPacket(PacketFlow.CLIENTBOUND, id) ?: error("Unknown packet $id")
		packet.read(frame)
		return packet
	}

	override fun clearWorld(level: ClientLevel, player: LocalPlayer) {
		level.entities.toList().filter { it !== player }.forEach { level.removeEntity(it.id) }
		level.globalEntities.clear()
		if (player.inChunk) level.getChunkAt(player.chunkX, player.chunkZ).removeEntity(player)
		player.inChunk = false
		if (!keepChunks) (level.chunkSource as ClientChunkCache).chunks.toList().forEach { level.updateChunk(it.chunkX, it.chunkZ, false) }
		keepChunks = false
		player.inventory.clear()
		val scoreboard = level.scoreboard
		scoreboard.objectives.toList().forEach(scoreboard::removeObjective)
		scoreboard.teams.toList().forEach(scoreboard::removePlayerTeam)
		player.clearStatusEffects()
		LocalEvents.clearPredictions()
		val gui = Minecraft.getInstance().gui
		gui.resetPlayerTabOverlay()
		gui.chat.clearMessages()
	}

	var tickScale = 1f
		private set

	override fun scaleTicks(session: KeyframeCore.Session, rate: Float) {
		tickScale = rate
	}

	override fun started() {
		WorldCapture.reset()
		ArgentumCompat.forceUnbatchedFont(true)
		Minecraft.getInstance().gui.chat.clearMessages()
	}

	override fun stopped() {
		tickScale = 1f
		ArgentumCompat.forceUnbatchedFont(false)
		Minecraft.getInstance().resourcePacks.removeServerPack()
		Minecraft.getInstance().gui.chat.clearMessages()
		Minecraft.getInstance().setCurrentServerEntry(null)
	}

	override fun ticked(tick: Int) = LocalEvents.releaseHeldBlocks()

	override fun sampleChatHistory(): ByteArray? {
		val gui = Minecraft.getInstance().gui
		val messages = (gui.chat).allMessages.toList()
		if (messages.isEmpty()) return null
		val bytes = ByteArrayOutputStream()
		DataOutputStream(bytes).use { out ->
			out.writeInt(messages.size)
			for (message in messages) {
				val json = Component.Serializer.toJson(message.content()).toByteArray(Charsets.UTF_8)
				out.writeInt(gui.guiTicks - message.timeOfCreation)
				out.writeInt(message.id)
				out.writeInt(json.size)
				out.write(json)
			}
		}
		return bytes.toByteArray()
	}

	private var serverChat = false

	fun addServerChat(add: Runnable) {
		serverChat = true
		try {
			add.run()
		} finally {
			serverChat = false
		}
	}

	fun acceptsChat(text: Component, id: Int): Boolean {
		if (serverChat) return true
		if (active) return false
		if (Recorder.writing) {
			Recorder.writeChatLine(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(id).array() + Component.Serializer.toJson(text).toByteArray(Charsets.UTF_8))
		}
		return true
	}

	override fun onChatLine(payload: ByteArray) {
		val json = String(payload, Int.SIZE_BYTES, payload.size - Int.SIZE_BYTES, Charsets.UTF_8)
		val text = runCatching { Component.Serializer.fromJson(json) }.getOrNull() ?: return
		addServerChat { Minecraft.getInstance().gui.chat.addMessage(text, ByteBuffer.wrap(payload).int) }
	}

	override fun onChatHistory(payload: ByteArray) {
		val gui = Minecraft.getInstance().gui
		val messages = (gui.chat).allMessages
		DataInputStream(ByteArrayInputStream(payload)).use { input ->
			repeat(input.readInt()) {
				val age = input.readInt()
				val id = input.readInt()
				val json = String(input.readNBytes(input.readInt()), Charsets.UTF_8)
				runCatching { Component.Serializer.fromJson(json) }.getOrNull()?.let { messages.add(GuiMessage(gui.guiTicks - age, it, id)) }
			}
		}
		gui.chat.rescaleChat()
	}

	private fun playIds(match: (Packet<*>) -> Boolean): BitSet {
		val ids = BitSet()
		for (id in 0 until MAX_PACKET_ID) {
			val packet = NetworkProtocol.PLAY.createPacket(PacketFlow.CLIENTBOUND, id) ?: continue
			if (match(packet)) ids.set(id)
		}
		return ids
	}

	private class OutboundDropper : ChannelOutboundHandlerAdapter() {
		override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
			ReferenceCountUtil.release(msg)
			promise.setSuccess()
		}
	}
}
*///?}
