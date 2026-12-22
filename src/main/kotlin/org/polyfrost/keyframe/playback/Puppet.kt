package org.polyfrost.keyframe.playback

//? if 1.8.9 {
/*import io.netty.buffer.Unpooled
import net.minecraft.client.entity.living.player.Input
import net.minecraft.client.sound.instance.SimpleSoundInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.network.PacketByteBuf
import net.minecraft.resources.Identifier
import org.polyfrost.keyframe.compat.PolyPlusCompat
import net.minecraft.client.gui.screen.game.inventory.CreativeInventoryScreen
import org.polyfrost.keyframe.editor.CameraPose
import net.minecraft.world.entity.projectile.Snowball
*///?}

//? if >=1.21.1 {
import io.netty.buffer.ByteBufUtil
import io.netty.buffer.Unpooled
import net.minecraft.client.CameraType
import net.minecraft.client.KeyMapping
//? if >=1.21.11 {
import net.minecraft.client.player.ClientInput
//?} else
//import net.minecraft.client.player.Input
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Pose
//? if >=1.21.11
import net.minecraft.world.entity.player.Input
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
//? if >=26.3 {
import net.minecraft.world.item.SwingAnimationType
import net.minecraft.world.item.component.SwingAnimation
//?}
import org.polyfrost.keyframe.camera.ViewCapture
import org.polyfrost.keyframe.editor.CameraPose
//?}
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import org.polyfrost.keyframe.KeyframeMod
//? if <1.21.1 {
/*import org.polyfrost.keyframe.compat.open
import org.polyfrost.keyframe.compat.tick
*///?}
//? if >=1.21.1 {
import org.polyfrost.keyframe.compat.PolyPlusCompat
//?}
//? if >=1.21.1 <1.21.11 {
/*import org.polyfrost.keyframe.compat.hasClientLoaded
import org.polyfrost.keyframe.compat.oPortalEffectIntensity
import org.polyfrost.keyframe.compat.portalEffectIntensity
import org.polyfrost.keyframe.compat.selectedSlot
import org.polyfrost.keyframe.compat.tickClient
*///?}
//? if >=1.21.1 <26.2 {
/*import org.polyfrost.keyframe.compat.hud
*///?}
import org.polyfrost.keyframe.recording.ReplayFile
import org.polyfrost.keyframe.recording.ReplayReader
import org.polyfrost.keyframe.recording.ReplayRecord
import org.polyfrost.keyframe.recording.ReplayWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import org.slf4j.LoggerFactory
import java.nio.ByteBuffer

internal const val ON_GROUND = 1
internal const val SHIFT = 1 shl 1
internal const val SPRINTING = 1 shl 2
internal const val SWIMMING = 1 shl 3
internal const val FALL_FLYING = 1 shl 4
internal const val FLYING = 1 shl 5
internal const val USING_ITEM = 1 shl 6
internal const val USING_OFF_HAND = 1 shl 7
internal const val LEFT_HANDED = 1 shl 8
internal const val PAUSED = 1 shl 9
internal const val SWINGING = 1 shl 10
internal const val SWINGING_OFF_HAND = 1 shl 11
internal const val SHOWS_MAIN_HAND_ITEM = 1 shl 12
internal const val SHOWS_OFF_HAND_ITEM = 1 shl 13

private const val LEGACY_CAMERA_PAYLOAD_LEN = 12
private const val FOV_CAMERA_PAYLOAD_LEN = 16
private const val PERSPECTIVE_CAMERA_PAYLOAD_LEN = 20
private const val CAMERA_PAYLOAD_LEN = 28
internal const val CARRIED_SLOT = -1
private const val MENU_SLOT = 1 shl 24
private const val SNAP_DISTANCE_SQR = 5.0 * 5.0

internal fun menuSlot(containerId: Int, index: Int): Int = MENU_SLOT or ((containerId and 0xFFF) shl 12) or (index and 0xFFF)

internal fun menuSlotIndex(slot: Int, containerId: Int): Int =
	if ((slot and 0xFFF.inv()) == menuSlot(containerId, 0)) slot and 0xFFF else -1

internal class SlotChange(val slot: Int, val stack: ByteArray)

internal data class ScreenEffects(
	val guiTicks: Int,
	val portalIntensity: Float,
	val oPortalIntensity: Float,
	val spinningTime: Float,
	val spinningSpeed: Float,
) {
	val entersPortal: Boolean
		get() = oPortalIntensity == 0f && portalIntensity > 0f
}

internal data class Snapshot(
	val x: Double,
	val y: Double,
	val z: Double,
	val yRot: Float,
	val xRot: Float,
	val deltaX: Double,
	val deltaY: Double,
	val deltaZ: Double,
	val pose: Int,
	val flags: Int,
	val selectedSlot: Int,
	val useItemRemaining: Int,
	val attackStrengthTicker: Int,
	val itemSwapTicker: Int,
	val xBob: Float,
	val yBob: Float,
	val xBobO: Float,
	val yBobO: Float,
	val bob: Float,
	val walkDist: Float,
	val swingType: Int,
	val swingDuration: Int,
	val swingTicks: Int,
	val oldSwingAnimation: Float,
	val swingAnimation: Float,
	val mainHandHeight: Float,
	val oMainHandHeight: Float,
	val offHandHeight: Float,
	val oOffHandHeight: Float,
	val slots: List<SlotChange>,
	val effects: ScreenEffects? = null,
) {
	fun has(flag: Int) = flags and flag != 0
}

interface Timed {
	val time: Double
}

internal class CameraSample(
	override val time: Double,
	val yaw: Float,
	val pitch: Float,
	val fov: Float = Float.NaN,
	val perspective: Int = -1,
	val yawOffset: Float = 0f,
	val pitchOffset: Float = 0f,
) : Timed

internal fun encodeSnapshot(snapshot: Snapshot): ByteArray {
	val bytes = ByteArrayOutputStream()
	DataOutputStream(bytes).run {
		writeDouble(snapshot.x)
		writeDouble(snapshot.y)
		writeDouble(snapshot.z)
		writeFloat(snapshot.yRot)
		writeFloat(snapshot.xRot)
		writeDouble(snapshot.deltaX)
		writeDouble(snapshot.deltaY)
		writeDouble(snapshot.deltaZ)
		writeInt(snapshot.pose)
		writeInt(snapshot.flags)
		writeInt(snapshot.selectedSlot)
		writeInt(snapshot.useItemRemaining)
		writeInt(snapshot.attackStrengthTicker)
		writeInt(snapshot.itemSwapTicker)
		writeFloat(snapshot.xBob)
		writeFloat(snapshot.yBob)
		writeFloat(snapshot.xBobO)
		writeFloat(snapshot.yBobO)
		writeFloat(snapshot.bob)
		writeFloat(snapshot.walkDist)
		writeInt(snapshot.swingType)
		writeInt(snapshot.swingDuration)
		writeInt(snapshot.swingTicks)
		writeFloat(snapshot.oldSwingAnimation)
		writeFloat(snapshot.swingAnimation)
		writeFloat(snapshot.mainHandHeight)
		writeFloat(snapshot.oMainHandHeight)
		writeFloat(snapshot.offHandHeight)
		writeFloat(snapshot.oOffHandHeight)
		writeInt(snapshot.slots.size)
		for (change in snapshot.slots) {
			writeInt(change.slot)
			writeInt(change.stack.size)
			write(change.stack)
		}
		snapshot.effects?.let {
			writeInt(it.guiTicks)
			writeFloat(it.portalIntensity)
			writeFloat(it.oPortalIntensity)
			writeFloat(it.spinningTime)
			writeFloat(it.spinningSpeed)
		}
	}
	return bytes.toByteArray()
}

internal fun decodeSnapshot(payload: ByteArray): Snapshot = DataInputStream(ByteArrayInputStream(payload)).run {
	Snapshot(
		readDouble(),
		readDouble(),
		readDouble(),
		readFloat(),
		readFloat(),
		readDouble(),
		readDouble(),
		readDouble(),
		readInt(),
		readInt(),
		readInt(),
		readInt(),
		readInt(),
		readInt(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		readInt(),
		readInt(),
		readInt(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		readFloat(),
		List(readBounded()) { SlotChange(readInt(), readNBytes(readBounded())) },
		if (available() > 0) ScreenEffects(readInt(), readFloat(), readFloat(), readFloat(), readFloat()) else null,
	)
}

private fun DataInputStream.readBounded(): Int =
	readInt().also { if (it !in 0..available()) throw IOException("Malformed snapshot") }

internal fun encodeCamera(
	partial: Float,
	yaw: Float,
	pitch: Float,
	fov: Float = Float.NaN,
	perspective: Int = -1,
	yawOffset: Float = 0f,
	pitchOffset: Float = 0f,
): ByteArray =
	ByteBuffer.allocate(CAMERA_PAYLOAD_LEN).putFloat(partial).putFloat(yaw).putFloat(pitch).putFloat(fov).putInt(perspective)
		.putFloat(yawOffset).putFloat(pitchOffset).array()

internal fun decodeCamera(record: ReplayRecord): CameraSample? {
	if (record.type != ReplayFile.CAMERA || record.payload.size !in setOf(LEGACY_CAMERA_PAYLOAD_LEN, FOV_CAMERA_PAYLOAD_LEN, PERSPECTIVE_CAMERA_PAYLOAD_LEN, CAMERA_PAYLOAD_LEN)) return null
	val buffer = ByteBuffer.wrap(record.payload)
	return CameraSample(
		record.tick + buffer.getFloat().toDouble(),
		buffer.getFloat(),
		buffer.getFloat(),
		if (buffer.hasRemaining()) buffer.getFloat() else Float.NaN,
		if (buffer.hasRemaining()) buffer.getInt() else -1,
		if (buffer.hasRemaining()) buffer.getFloat() else 0f,
		if (buffer.hasRemaining()) buffer.getFloat() else 0f,
	)
}

internal fun progress(before: Timed, after: Timed, time: Double): Float {
	val span = after.time - before.time
	return if (span <= 0.0) 1f else Math.clamp((time - before.time) / span, 0.0, 1.0).toFloat()
}

internal fun interpolateCamera(previous: CameraSample?, before: CameraSample, after: CameraSample, ahead: CameraSample?, time: Double): CameraSample {
	val progress = progress(before, after, time)
	return CameraSample(
		time,
		cubic(previous, before, after, ahead, progress) { it.yaw },
		cubic(previous, before, after, ahead, progress) { it.pitch },
		before.fov + (after.fov - before.fov) * progress,
		if (progress < 1f) before.perspective else after.perspective,
		before.yawOffset + wrapDegrees(after.yawOffset - before.yawOffset) * progress,
		before.pitchOffset + (after.pitchOffset - before.pitchOffset) * progress,
	)
}

private fun <T : Timed> cubic(previous: T?, before: T, after: T, ahead: T?, progress: Float, value: (T) -> Float): Float {
	val span = after.time - before.time
	if (span <= 0.0) return value(after)
	val start = value(before).toDouble()
	val end = value(after).toDouble()
	val slope = (end - start) / span
	fun tangent(from: T?, to: T?): Double {
		if (from == null || to == null || to.time <= from.time) return slope
		val tangent = (value(to) - value(from)) / (to.time - from.time)
		return if (tangent * slope <= 0.0) 0.0 else slope * minOf(tangent / slope, 3.0)
	}
	val t = progress.toDouble()
	val t2 = t * t
	val t3 = t2 * t
	return ((2 * t3 - 3 * t2 + 1) * start +
		(t3 - 2 * t2 + t) * span * tangent(previous ?: before, after) +
		(-2 * t3 + 3 * t2) * end +
		(t3 - t2) * span * tangent(before, ahead ?: after)).toFloat()
}

internal fun wrapDegrees(degrees: Float): Float = ((degrees % 360f + 540f) % 360f) - 180f

internal class SampleTrack<T : Timed>(private val interpolate: (T?, T, T, T?, Double) -> T, private val next: () -> T?) {
	private var previous: T? = null
	private var before: T? = null
	private var after: T? = null
	private var ahead: T? = null

	fun at(time: Double): T? {
		while (after.let { it == null || it.time <= time }) {
			val sample = ahead ?: next() ?: break
			ahead = null
			previous = before
			before = after
			after = sample
		}
		if (ahead == null) ahead = next()
		val after = after ?: return null
		val before = before ?: return after
		return interpolate(previous, before, after, ahead, time)
	}
}

abstract class PuppetCore {
	protected val logger = LoggerFactory.getLogger(KeyframeMod.MOD_ID)

	internal var snapshot: Snapshot? = null
		private set
	private var previous: Snapshot? = null
	internal val pendingSlots = HashMap<Int, ByteArray>()
	internal val knownSlots = HashMap<Int, ByteArray>()
	private var cameraReader: ReplayReader? = null
	private var camera: SampleTrack<CameraSample>? = null

	internal var sampledWriter: ReplayWriter? = null

	protected abstract fun playPortalTrigger()

	internal abstract fun applySample(player: LocalPlayer, sample: CameraSample)

	protected open fun ended() {}

	fun begin(reader: ReplayReader) {
		cameraReader = reader
		camera = SampleTrack(::interpolateCamera) { generateSequence(reader::next).firstNotNullOfOrNull(::decodeCamera) }
	}

	fun end() {
		cameraReader?.close()
		cameraReader = null
		camera = null
		ended()
		clearSnapshot()
	}

	fun clearSnapshot() {
		snapshot = null
		previous = null
		pendingSlots.clear()
		knownSlots.clear()
	}

	fun restoreSlots(slots: Map<Int, ByteArray>) {
		pendingSlots.putAll(slots)
		knownSlots.putAll(slots)
	}

	internal fun oldPosition(snapshot: Snapshot): Snapshot {
		val previous = previous ?: return snapshot
		val dx = snapshot.x - previous.x
		val dy = snapshot.y - previous.y
		val dz = snapshot.z - previous.z
		return if (dx * dx + dy * dy + dz * dz > SNAP_DISTANCE_SQR) snapshot else previous
	}

	fun onSnapshot(record: ReplayRecord) {
		try {
			val snapshot = decodeSnapshot(record.payload)
			previous = this.snapshot
			this.snapshot = snapshot
			for (change in snapshot.slots) {
				pendingSlots[change.slot] = change.stack
				knownSlots[change.slot] = change.stack
			}
			if (snapshot.effects?.entersPortal == true && !Keyframe.rolling) playPortalTrigger()
		} catch (e: IOException) {
			logger.error("Could not read snapshot at tick {}", record.tick, e)
		}
	}

	fun guiTicks(live: Int): Int = snapshot?.effects?.guiTicks ?: live

	fun applyCamera(deltaTracker: DeltaTracker) {
		if (Keyframe.rolling) return
		val camera = camera ?: return
		val player = Minecraft.getInstance().player ?: return
		val sample = camera.at(Keyframe.tick + deltaTracker.getGameTimeDeltaPartialTick(true).toDouble()) ?: return
		applySample(player, sample)
	}

	fun resetSampling() {
		sampledWriter = null
	}
}

//? if >=1.21.1 {
object Puppet : PuppetCore() {
	private val sampledSlots = HashMap<Int, ItemStack>()

	val paused: Boolean
		get() = Keyframe.held || snapshot?.has(PAUSED) == true && Minecraft.getInstance().connection?.hasClientLoaded() == true

	private var livePerspective: CameraType? = null
	private var beforeFree: CameraType? = null

	override fun ended() {
		ViewCapture.playFov(Float.NaN)
		ViewCapture.playOffset(0f, 0f)
		(beforeFree ?: livePerspective)?.let { Minecraft.getInstance().options.cameraType = it }
		livePerspective = null
		beforeFree = null
	}

	fun freePose(partialTick: Float): CameraPose? {
		val pose = if (Keyframe.active) FreeCamera.frame(Keyframe.time(partialTick), playerView(partialTick)) else null
		val options = Minecraft.getInstance().options
		if (pose != null) {
			if (beforeFree == null) beforeFree = options.cameraType
			options.cameraType = CameraType.THIRD_PERSON_BACK
		} else {
			beforeFree?.let { options.cameraType = it }
			beforeFree = null
		}
		return pose
	}

	private fun playerView(partialTick: Float): CameraPose? {
		val player = Minecraft.getInstance().player ?: return null
		val eye = player.getEyePosition(partialTick)
		return CameraPose(
			eye.x, eye.y, eye.z,
			ViewCapture.playYaw(player.getViewYRot(partialTick)),
			ViewCapture.playPitch(player.getViewXRot(partialTick)),
			0f,
			ViewCapture.playerFov(),
		)
	}

	override fun playPortalTrigger() {
		val mc = Minecraft.getInstance()
		val player = mc.player ?: return
		mc.soundManager.play(
			SimpleSoundInstance.forLocalAmbience(SoundEvents.PORTAL_TRIGGER, player.getRandom().nextFloat() * 0.4f + 0.8f, 0.25f),
		)
	}

	fun isDown(key: KeyMapping, down: Boolean): Boolean {
		val mc = Minecraft.getInstance()
		if (!Keyframe.active || key !== mc.options.keyUse) return down
		return snapshot?.has(USING_ITEM) == true && mc.player?.isUsingItem == true
	}

	fun ageWhileRolling() {
		Minecraft.getInstance().level?.entitiesForRendering()?.forEach {
			if (it is LivingEntity && it.hurtTime > 0) it.hurtTime--
		}
		val player = Minecraft.getInstance().player ?: return
		player.activeEffectsMap.values.forEach { it.tickClient() }
		//? if >=26.3
		player.itemActivation().tick()
	}

	fun beforeTick(player: LocalPlayer) {
		if (!Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		//? if >=1.21.11 {
		player.input = ClientInput().apply {
			keyPresses = Input(false, false, false, false, false, snapshot.has(SHIFT), false)
		}
		//?} else {
		/*player.input = Input().apply {
			shiftKeyDown = snapshot.has(SHIFT)
		}
		*///?}
		applySlots(player)
		player.inventory.selectedSlot = Math.clamp(snapshot.selectedSlot.toLong(), 0, Inventory.getSelectionSize() - 1)
		applyBody(player, snapshot)
		val old = oldPosition(snapshot)
		player.xo = old.x
		player.yo = old.y
		player.zo = old.z
		player.xOld = old.x
		player.yOld = old.y
		player.zOld = old.z
	}

	fun afterRide(player: LocalPlayer) {
		if (!Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		player.setPos(snapshot.x, snapshot.y, snapshot.z)
	}

	fun afterTick(player: LocalPlayer) {
		if (!Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		applyBody(player, snapshot)
		player.run {
			useItemRemaining = snapshot.useItemRemaining
			attackStrengthTicker = snapshot.attackStrengthTicker
			//? if >=1.21.11
			itemSwapTicker = snapshot.itemSwapTicker
			applySwing(player, snapshot)
		}
		applyHands(player, snapshot)
		snapshot.effects?.let { applyEffects(player, it) }
		player.xBob = snapshot.xBob
		player.yBob = snapshot.yBob
		player.xBobO = snapshot.xBobO
		player.yBobO = snapshot.yBobO
		//? if >=1.21.11 {
		(player.avatarState()).run {
			bob = snapshot.bob
			walkDist = snapshot.walkDist
		}
		//?} else {
		/*player.bob = snapshot.bob
		player.walkDist = snapshot.walkDist
		*///?}
	}

	override fun applySample(player: LocalPlayer, sample: CameraSample) {
		val yaw = sample.yaw - sample.yawOffset
		val pitch = sample.pitch - sample.pitchOffset
		player.yRot = yaw
		player.yRotO = yaw
		player.xRot = pitch
		player.xRotO = pitch
		ViewCapture.playFov(sample.fov)
		ViewCapture.playOffset(sample.yawOffset, sample.pitchOffset)
		val options = Minecraft.getInstance().options
		CameraType.entries.getOrNull(sample.perspective)?.let {
			if (beforeFree != null) {
				beforeFree = it
				return
			}
			if (livePerspective == null) livePerspective = options.cameraType
			if (!PolyPlusCompat.staging) options.cameraType = it
		}
	}

	fun sampleCamera(deltaTracker: DeltaTracker): ByteArray? {
		val player = Minecraft.getInstance().player ?: return null
		val partial = deltaTracker.getGameTimeDeltaPartialTick(true)
		return encodeCamera(partial, ViewCapture.yaw(player, partial), ViewCapture.pitch(player, partial), ViewCapture.fovScale(),
			Minecraft.getInstance().options.cameraType.ordinal,
			ViewCapture.yawOffset(),
			ViewCapture.pitchOffset(),
		)
	}

	fun sampleSnapshot(writer: ReplayWriter): ByteArray? {
		val mc = Minecraft.getInstance()
		val player = mc.player ?: return null
		if (writer !== sampledWriter) {
			sampledWriter = writer
			sampledSlots.clear()
		}
		val delta = player.deltaMovement
		//? if >=1.21.11
		val avatar = player.avatarState()
		val living = player
		val swing = sampleSwing(player)
		val hands = hands(player)
		//? if >=1.21.11
		val spinning = spinning(player)
		val flags = flag(player.onGround(), ON_GROUND) or
			flag(player.isShiftKeyDown, SHIFT) or
			flag(player.isSprinting, SPRINTING) or
			flag(player.isSwimming, SWIMMING) or
			flag(player.isFallFlying, FALL_FLYING) or
			flag(player.abilities.flying, FLYING) or
			flag(player.isUsingItem, USING_ITEM) or
			flag(player.usedItemHand == InteractionHand.OFF_HAND, USING_OFF_HAND) or
			flag(player.mainArm == HumanoidArm.LEFT, LEFT_HANDED) or
			flag(mc.isPaused, PAUSED) or
			flag(swing.active, SWINGING) or
			flag(swing.offHand, SWINGING_OFF_HAND) or
			flag(hands.mainHandItem === player.mainHandItem, SHOWS_MAIN_HAND_ITEM) or
			flag(hands.offHandItem === player.offhandItem, SHOWS_OFF_HAND_ITEM)
		return encodeSnapshot(
			Snapshot(
				player.x,
				player.y,
				player.z,
				player.yRot,
				player.xRot,
				delta.x,
				delta.y,
				delta.z,
				player.pose.id(),
				flags,
				player.inventory.selectedSlot,
				player.useItemRemainingTicks,
				living.attackStrengthTicker,
				//? if >=1.21.11 {
				living.itemSwapTicker,
				//?} else
				//0,
				player.xBob,
				player.yBob,
				player.xBobO,
				player.yBobO,
				//? if >=1.21.11 {
				avatar.getInterpolatedBob(1f),
				avatar.getInterpolatedWalkDistance(1f),
				//?} else {
				/*player.bob,
				player.walkDist,
				*///?}
				swing.type,
				swing.duration,
				swing.ticks,
				swing.oldAnimation,
				swing.animation,
				hands.mainHandHeight,
				hands.oMainHandHeight,
				hands.offHandHeight,
				hands.oOffHandHeight,
				sampleSlots(player),
				ScreenEffects(
					mc.gui.hud.guiTicks,
					player.portalEffectIntensity,
					player.oPortalEffectIntensity,
					//? if >=1.21.11 {
					spinning.spinningEffectTime,
					spinning.spinningEffectSpeed,
					//?} else {
					/*0f,
					0f,
					*///?}
				),
			),
		)
	}

	private fun flag(set: Boolean, flag: Int) = if (set) flag else 0

	private fun sampleSlots(player: LocalPlayer): List<SlotChange> {
		val inventory = player.inventory
		val changes = ArrayList<SlotChange>()
		for (slot in 0 until inventory.containerSize) sampleSlot(slot, inventory.getItem(slot), player.registryAccess(), changes)
		val menu = player.containerMenu
		sampleSlot(CARRIED_SLOT, menu.carried, player.registryAccess(), changes)
		if (menu is CreativeModeInventoryScreen.ItemPickerMenu) return changes
		menu.slots.forEachIndexed { index, slot ->
			if (slot.container !== inventory) sampleSlot(menuSlot(menu.containerId, index), slot.item, player.registryAccess(), changes)
		}
		return changes
	}

	private fun sampleSlot(slot: Int, stack: ItemStack, registries: RegistryAccess, changes: MutableList<SlotChange>) {
		if (ItemStack.matches(stack, sampledSlots.getOrDefault(slot, ItemStack.EMPTY))) return
		sampledSlots[slot] = stack.copy()
		try {
			changes += SlotChange(slot, encodeStack(stack, registries))
		} catch (e: RuntimeException) {
			logger.warn("Could not record inventory slot {}", slot, e)
		}
	}

	private fun applySlots(player: LocalPlayer) {
		val inventory = player.inventory
		val registries = player.registryAccess()
		for ((slot, stack) in pendingSlots) {
			try {
				when (slot) {
					CARRIED_SLOT -> player.containerMenu.carried = decodeStack(stack, registries)
					in 0 until inventory.containerSize -> inventory.setItem(slot, decodeStack(stack, registries))
					else -> player.containerMenu.slots.getOrNull(menuSlotIndex(slot, player.containerMenu.containerId))
						?.takeIf { it.container !== inventory }
						?.set(decodeStack(stack, registries))
				}
			} catch (e: RuntimeException) {
				logger.warn("Could not restore inventory slot {}", slot, e)
			}
		}
		pendingSlots.clear()
	}

	private fun applyBody(player: LocalPlayer, snapshot: Snapshot) {
		player.pose = Pose.entries.firstOrNull { it.id() == snapshot.pose } ?: Pose.STANDING
		player.setPos(snapshot.x, snapshot.y, snapshot.z)
		player.yRot = snapshot.yRot
		player.xRot = snapshot.xRot
		player.setDeltaMovement(snapshot.deltaX, snapshot.deltaY, snapshot.deltaZ)
		player.setOnGround(snapshot.has(ON_GROUND))
		player.isSwimming = snapshot.has(SWIMMING)
		player.abilities.flying = snapshot.has(FLYING)
		player.mainArm = if (snapshot.has(LEFT_HANDED)) HumanoidArm.LEFT else HumanoidArm.RIGHT
		if (player.isSprinting != snapshot.has(SPRINTING)) player.isSprinting = snapshot.has(SPRINTING)
		if (player.isFallFlying != snapshot.has(FALL_FLYING)) {
			if (snapshot.has(FALL_FLYING)) player.startFallFlying() else player.stopFallFlying()
		}
		if (snapshot.has(USING_ITEM)) {
			player.startUsingItem(if (snapshot.has(USING_OFF_HAND)) InteractionHand.OFF_HAND else InteractionHand.MAIN_HAND)
		} else if (player.isUsingItem) {
			player.stopUsingItem()
		}
	}

	private class SwingSample(
		val active: Boolean,
		val offHand: Boolean,
		val type: Int,
		val duration: Int,
		val ticks: Int,
		val oldAnimation: Float,
		val animation: Float,
	)

	//? if >=26.3 {
	private fun swingState(player: LocalPlayer) =
		player.swingState

	private fun sampleSwing(player: LocalPlayer): SwingSample {
		val swing = swingState(player)
		val current = player.currentSwing
		return SwingSample(
			current != null,
			current?.hand() == InteractionHand.OFF_HAND,
			current?.animation()?.type()?.ordinal ?: 0,
			current?.durationTicks() ?: 0,
			swing.ticks,
			swing.oldAnimation,
			swing.animation,
		)
	}

	private fun applySwing(player: LocalPlayer, snapshot: Snapshot) {
		val swing = swingState(player)
		val type = SwingAnimationType.entries.getOrElse(snapshot.swingType) { SwingAnimation.DEFAULT.type() }
		val hand = if (snapshot.has(SWINGING_OFF_HAND)) InteractionHand.OFF_HAND else InteractionHand.MAIN_HAND
		val duration = snapshot.swingDuration
		swing.currentSwing = if (snapshot.has(SWINGING)) LivingEntity.SwingDescription(hand, SwingAnimation(type, duration), duration) else null
		swing.ticks = snapshot.swingTicks
		swing.oldAnimation = snapshot.oldSwingAnimation
		swing.animation = snapshot.swingAnimation
	}

	private fun hands(player: LocalPlayer) = player.firstPersonHandsAndItems()

	private fun spinning(player: LocalPlayer) = player
	//?} else {
	/*private fun sampleSwing(player: LocalPlayer) = SwingSample(
		player.swinging,
		player.swingingArm == InteractionHand.OFF_HAND,
		0,
		0,
		player.swingTime,
		player.oAttackAnim,
		player.attackAnim,
	)

	private fun applySwing(player: LocalPlayer, snapshot: Snapshot) {
		player.swinging = snapshot.has(SWINGING)
		player.swingingArm = if (snapshot.has(SWINGING_OFF_HAND)) InteractionHand.OFF_HAND else InteractionHand.MAIN_HAND
		player.swingTime = snapshot.swingTicks
		player.oAttackAnim = snapshot.oldSwingAnimation
		player.attackAnim = snapshot.swingAnimation
	}

	private fun hands(player: LocalPlayer) =
		Minecraft.getInstance().gameRenderer.itemInHandRenderer

	//? if >=1.21.11
	private fun spinning(player: LocalPlayer) = Minecraft.getInstance().gameRenderer
	*///?}

	private fun applyHands(player: LocalPlayer, snapshot: Snapshot) {
		hands(player).run {
			mainHandHeight = snapshot.mainHandHeight
			oMainHandHeight = snapshot.oMainHandHeight
			offHandHeight = snapshot.offHandHeight
			oOffHandHeight = snapshot.oOffHandHeight
			if (snapshot.has(SHOWS_MAIN_HAND_ITEM)) mainHandItem = player.mainHandItem
			if (snapshot.has(SHOWS_OFF_HAND_ITEM)) offHandItem = player.offhandItem
		}
	}

	private fun applyEffects(player: LocalPlayer, effects: ScreenEffects) {
		val free = FreeCamera.engaged
		player.portalEffectIntensity = if (free) 0f else effects.portalIntensity
		player.oPortalEffectIntensity = if (free) 0f else effects.oPortalIntensity
		//? if >=1.21.11 {
		spinning(player).run {
			spinningEffectTime = effects.spinningTime
			spinningEffectSpeed = effects.spinningSpeed
		}
		//?}
	}

	private fun encodeStack(stack: ItemStack, registries: RegistryAccess): ByteArray {
		val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), registries)
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack)
		return ByteBufUtil.getBytes(buffer)
	}

	private fun decodeStack(stack: ByteArray, registries: RegistryAccess): ItemStack =
		ItemStack.OPTIONAL_STREAM_CODEC.decode(RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(stack), registries))
}
//?}

//? if 1.8.9 {
/*object Puppet : PuppetCore() {
	private var cameraEntity: Snowball? = null
	private var freeRoll = 0f
	private var freeFov = Float.NaN
	private var beforeFree: Int? = null
	private val sampledSlots = HashMap<Int, ItemStack?>()
	private var livePerspective: Int? = null
	private var liveYaw = 0f
	private var livePitch = 0f
	private var yawOffset = 0f
	private var pitchOffset = 0f
	private var playYawOffset = 0f
	private var playPitchOffset = 0f

	override fun ended() {
		cameraEntity = null
		(beforeFree ?: livePerspective)?.let { Minecraft.getInstance().options.perspective = it }
		beforeFree = null
		livePerspective = null
		playYawOffset = 0f
		playPitchOffset = 0f
	}

	fun markView() {
		val player = Minecraft.getInstance().player ?: return
		liveYaw = player.yRot
		livePitch = player.xRot
	}

	@JvmStatic
	fun cameraYaw(entity: Entity, yaw: Float): Float {
		if (entity !== Minecraft.getInstance().player) return yaw
		yawOffset = wrapDegrees(yaw - liveYaw)
		return yaw + playYawOffset
	}

	@JvmStatic
	fun cameraPitch(entity: Entity, pitch: Float): Float {
		if (entity !== Minecraft.getInstance().player) return pitch
		pitchOffset = pitch - livePitch
		return pitch + playPitchOffset
	}

	@JvmStatic
	fun cameraLastYaw(entity: Entity, yaw: Float): Float = if (entity === Minecraft.getInstance().player) yaw + playYawOffset else yaw

	@JvmStatic
	fun cameraLastPitch(entity: Entity, pitch: Float): Float = if (entity === Minecraft.getInstance().player) pitch + playPitchOffset else pitch

	@JvmStatic
	fun beginFreeCamera(tickDelta: Float) {
		val mc = Minecraft.getInstance()
		val player = mc.player ?: return
		val world = mc.level ?: return
		val view = CameraPose(
			player.lastX + (player.x - player.lastX) * tickDelta,
			player.lastY + (player.y - player.lastY) * tickDelta + player.eyeHeight,
			player.lastZ + (player.z - player.lastZ) * tickDelta,
			player.yRotO + (player.yRot - player.yRotO) * tickDelta + playYawOffset,
			player.xRotO + (player.xRot - player.xRotO) * tickDelta + playPitchOffset,
			0f,
			mc.options.fov,
		)
		val pose = if (Keyframe.active) FreeCamera.frame(Keyframe.time(tickDelta), view) else null
		if (pose == null) {
			beforeFree?.let { mc.options.perspective = it }
			beforeFree = null
			freeRoll = 0f
			freeFov = Float.NaN
			FreeCamera.saw(view)
			return
		}
		FreeCamera.saw(pose)
		if (beforeFree == null) beforeFree = mc.options.perspective
		mc.options.perspective = 0
		val camera = cameraEntity?.takeIf { it.world === world } ?: Snowball(world).also { cameraEntity = it }
		val feet = pose.y - camera.eyeHeight
		camera.x = pose.x
		camera.y = feet
		camera.z = pose.z
		camera.lastX = pose.x
		camera.lastY = feet
		camera.lastZ = pose.z
		camera.xo = pose.x
		camera.yo = feet
		camera.zo = pose.z
		camera.yRot = pose.yaw
		camera.yRotO = pose.yaw
		camera.xRot = pose.pitch
		camera.xRotO = pose.pitch
		freeRoll = pose.roll
		freeFov = pose.fov
		mc.cameraEntity = camera
	}

	@JvmStatic
	fun endFreeCamera() {
		val mc = Minecraft.getInstance()
		if (mc.cameraEntity === cameraEntity && cameraEntity != null) mc.cameraEntity = mc.player
	}

	@JvmStatic
	val freeCameraActive: Boolean
		get() = cameraEntity.let { it != null && Minecraft.getInstance().cameraEntity === it }

	@JvmStatic
	fun viewedEntity(camera: Entity?): Entity? = if (freeCameraActive) Minecraft.getInstance().player else camera

	@JvmStatic
	fun billboardYaw(yaw: Float): Float = cameraEntity?.takeIf { freeCameraActive }?.yRot ?: (yaw + playYawOffset)

	@JvmStatic
	fun billboardPitch(pitch: Float): Float = cameraEntity?.takeIf { freeCameraActive }?.xRot ?: (pitch + playPitchOffset)

	@JvmStatic
	fun freeCameraEyeHeight(eyeHeight: Float): Float = cameraEntity?.takeIf { freeCameraActive }?.eyeHeight ?: eyeHeight

	@JvmStatic
	fun freeCameraRoll(): Float = if (freeCameraActive) freeRoll else 0f

	@JvmStatic
	fun freeCameraFov(fov: Float): Float = if (freeCameraActive && !freeFov.isNaN()) freeFov else fov

	@JvmStatic
	val paused: Boolean
		get() = Keyframe.held || snapshot?.has(PAUSED) == true && Keyframe.loaded

	override fun playPortalTrigger() {
		val mc = Minecraft.getInstance()
		val player = mc.player ?: return
		mc.soundManager.play(SimpleSoundInstance.of(Identifier("portal.trigger"), player.random.nextFloat() * 0.4f + 0.8f))
	}

	fun ageWhileRolling() {
		val mc = Minecraft.getInstance()
		mc.level?.entities?.forEach {
			if (it !is LivingEntity) return@forEach
			if (it.hurtTime > 0) it.hurtTime--
			if (it !== mc.player && !it.removed && it.health <= 0f && ++it.deathTime >= 20) it.remove()
		}
		mc.level?.unloadEntities()
		val player = mc.player?.takeIf { it.health > 0f } ?: return
		for (effect in player.activeEffects) {
			if (effect.duration > 0) effect.duration = effect.duration - 1
		}
	}

	@JvmStatic
	fun beforeTick(player: LocalPlayer) {
		if (!Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		player.input = Input().apply { sneaking = snapshot.has(SHIFT) }
		applySlots(player)
		player.inventory.selectedSlot = Math.clamp(snapshot.selectedSlot.toLong(), 0, 8)
	}

	@JvmStatic
	fun afterBaseTick(entity: LivingEntity) {
		if (entity !is LocalPlayer || !Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		applyBody(entity, snapshot)
		val old = oldPosition(snapshot)
		entity.lastX = old.x
		entity.lastY = old.y
		entity.lastZ = old.z
		entity.xo = old.x
		entity.yo = old.y
		entity.zo = old.z
	}

	@JvmStatic
	fun afterTick(player: LocalPlayer) {
		if (!Keyframe.active || Keyframe.rolling) return
		val snapshot = snapshot ?: return
		applyBody(player, snapshot)
		player.itemUseTimer = snapshot.useItemRemaining
		player.armSwinging = snapshot.has(SWINGING)
		player.armSwingingTicks = snapshot.swingTicks
		player.lastAttackAnimationProgress = snapshot.oldSwingAnimation
		player.attackAnimationProgress = snapshot.swingAnimation
		applyHands(player, snapshot)
		snapshot.effects?.let {
			val free = FreeCamera.engaged
			player.portalTime = if (free) 0f else it.portalIntensity
			player.lastPortalTime = if (free) 0f else it.oPortalIntensity
		}
		player.easedPitch = snapshot.xBob
		player.easedYaw = snapshot.yBob
		player.lastEasedPitch = snapshot.xBobO
		player.lastEasedYaw = snapshot.yBobO
		player.bob = snapshot.bob
		player.walkDistance = snapshot.walkDist
		player.tilt = snapshot.offHandHeight
	}

	override fun applySample(player: LocalPlayer, sample: CameraSample) {
		val yaw = sample.yaw - sample.yawOffset
		val pitch = sample.pitch - sample.pitchOffset
		player.yRot = yaw
		player.yRotO = yaw
		player.xRot = pitch
		player.xRotO = pitch
		playYawOffset = sample.yawOffset
		playPitchOffset = sample.pitchOffset
		if (sample.perspective !in 0..2) return
		if (beforeFree != null) {
			beforeFree = sample.perspective
			return
		}
		val options = Minecraft.getInstance().options
		if (livePerspective == null) livePerspective = options.perspective
		if (!PolyPlusCompat.staging) options.perspective = sample.perspective
	}

	fun sampleCamera(deltaTracker: DeltaTracker): ByteArray? {
		val player = Minecraft.getInstance().player ?: return null
		val partial = deltaTracker.getGameTimeDeltaPartialTick(true)
		return encodeCamera(
			partial,
			player.yRotO + (player.yRot - player.yRotO) * partial + yawOffset,
			player.xRotO + (player.xRot - player.xRotO) * partial + pitchOffset,
			perspective = Minecraft.getInstance().options.perspective,
			yawOffset = yawOffset,
			pitchOffset = pitchOffset,
		)
	}

	fun sampleSnapshot(writer: ReplayWriter): ByteArray? {
		val mc = Minecraft.getInstance()
		val player = mc.player ?: return null
		if (writer !== sampledWriter) {
			sampledWriter = writer
			sampledSlots.clear()
		}
		val hands = hands()
		val flags = flag(player.onGround, ON_GROUND) or
			flag(player.isSneaking, SHIFT) or
			flag(player.isSprinting, SPRINTING) or
			flag(player.abilities.flying, FLYING) or
			flag(player.hasItemInUse(), USING_ITEM) or
			flag(mc.isPaused, PAUSED) or
			flag(player.armSwinging, SWINGING) or
			flag(ItemStack.matches(hands.itemInHand, player.inventory.selectedItem), SHOWS_MAIN_HAND_ITEM)
		return encodeSnapshot(
			Snapshot(
				player.x,
				player.y,
				player.z,
				player.yRot,
				player.xRot,
				player.velocityX,
				player.velocityY,
				player.velocityZ,
				0,
				flags,
				player.inventory.selectedSlot,
				player.itemUseTimer,
				0,
				0,
				player.easedPitch,
				player.easedYaw,
				player.lastEasedPitch,
				player.lastEasedYaw,
				player.bob,
				player.walkDistance,
				0,
				0,
				player.armSwingingTicks,
				player.lastAttackAnimationProgress,
				player.attackAnimationProgress,
				hands.handHeight,
				hands.lastHandHeight,
				player.tilt,
				player.lastTilt,
				sampleSlots(player),
				ScreenEffects(mc.gui.guiTicks, player.portalTime, player.lastPortalTime, 0f, 0f),
			),
		)
	}

	private fun flag(set: Boolean, flag: Int) = if (set) flag else 0

	private fun sampleSlots(player: LocalPlayer): List<SlotChange> {
		val inventory = player.inventory
		val changes = ArrayList<SlotChange>()
		for (slot in 0 until inventory.containerSize) sampleSlot(slot, inventory.getItem(slot), changes)
		sampleSlot(CARRIED_SLOT, inventory.cursorItem, changes)
		val menu = player.containerMenu
		if (menu is CreativeInventoryScreen.CreativePlayerMenu) return changes
		menu.slots.forEachIndexed { index, slot ->
			if (slot.inventory !== inventory) sampleSlot(menuSlot(menu.networkId, index), slot.item, changes)
		}
		return changes
	}

	private fun sampleSlot(slot: Int, stack: ItemStack?, changes: MutableList<SlotChange>) {
		if (ItemStack.matches(stack, sampledSlots[slot])) return
		sampledSlots[slot] = stack?.copy()
		try {
			changes += SlotChange(slot, encodeStack(stack))
		} catch (e: RuntimeException) {
			logger.warn("Could not record inventory slot {}", slot, e)
		}
	}

	private fun applySlots(player: LocalPlayer) {
		val inventory = player.inventory
		for ((slot, stack) in pendingSlots) {
			try {
				when (slot) {
					CARRIED_SLOT -> inventory.cursorItem = decodeStack(stack)
					in 0 until inventory.containerSize -> inventory.setItem(slot, decodeStack(stack))
					else -> player.containerMenu.slots.getOrNull(menuSlotIndex(slot, player.containerMenu.networkId))
						?.takeIf { it.inventory !== inventory }
						?.item = decodeStack(stack)
				}
			} catch (e: IOException) {
				logger.warn("Could not restore inventory slot {}", slot, e)
			}
		}
		pendingSlots.clear()
	}

	private fun applyBody(player: LocalPlayer, snapshot: Snapshot) {
		player.setPos(snapshot.x, snapshot.y, snapshot.z)
		player.yRot = snapshot.yRot
		player.xRot = snapshot.xRot
		player.velocityX = snapshot.deltaX
		player.velocityY = snapshot.deltaY
		player.velocityZ = snapshot.deltaZ
		player.onGround = snapshot.has(ON_GROUND)
		player.abilities.flying = snapshot.has(FLYING)
		if (player.isSprinting != snapshot.has(SPRINTING)) player.isSprinting = snapshot.has(SPRINTING)
		player.itemInUse = if (snapshot.has(USING_ITEM)) player.inventory.selectedItem else null
	}

	private fun hands() = Minecraft.getInstance().itemInHandRenderer

	private fun applyHands(player: LocalPlayer, snapshot: Snapshot) {
		hands().run {
			handHeight = snapshot.mainHandHeight
			lastHandHeight = snapshot.oMainHandHeight
			if (snapshot.has(SHOWS_MAIN_HAND_ITEM)) itemInHand = player.inventory.selectedItem
		}
	}

	private fun encodeStack(stack: ItemStack?): ByteArray {
		val buffer = PacketByteBuf(Unpooled.buffer())
		buffer.writeItem(stack)
		return ByteArray(buffer.readableBytes()).also(buffer::readBytes)
	}

	private fun decodeStack(stack: ByteArray): ItemStack? = PacketByteBuf(Unpooled.wrappedBuffer(stack)).readItem()
}
*///?}
