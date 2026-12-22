package org.polyfrost.keyframe.playback

//? if 1.8.9 {
/*import androidx.compose.ui.geometry.Offset
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screen.game.inventory.CreativeInventoryScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screen.game.inventory.SurvivalInventoryScreen
import net.minecraft.client.gui.screen.game.inventory.VillagerScreen
import net.minecraft.inventory.menu.TraderMenu
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.widget.ListWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.render.Window
import com.mojang.renderpearl.api.pipeline.RenderTarget
import net.minecraft.client.render.platform.GLX
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.Lighting
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.item.CreativeModeTab
import io.netty.buffer.ByteBuf
import net.minecraft.client.gui.screen.game.CommandBlockScreen
import net.minecraft.client.gui.screen.menu.StatsListener
import net.minecraft.core.BlockPos
import net.minecraft.server.command.source.CommandExecutor
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import org.polyfrost.keyframe.compat.BetterScreensCompat
import org.polyfrost.keyframe.compat.mainRenderTarget
import org.lwjgl.BufferUtils
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.GL11
import org.polyfrost.compose.minecraft.platform.McWindow
import org.polyfrost.compose.minecraft.screen.ComposeScreen
*///?}

//? if >=1.21.1 {
import androidx.compose.ui.geometry.Offset
//? if >=1.21.11
import com.mojang.blaze3d.platform.cursor.CursorType
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if >=1.21.11 {
import net.minecraft.client.gui.components.AbstractScrollArea
//?} else
//import net.minecraft.client.gui.components.AbstractSelectionList
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.events.ContainerEventHandler
import net.minecraft.client.gui.components.events.GuiEventListener
//? if >=26.4
import net.minecraft.client.gui.components.inventory.SlotWidget
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.LevelLoadingScreen
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
//? if >=1.21.11
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.inventory.RecipeBookMenu
import net.minecraft.resources.Identifier
import net.minecraft.world.inventory.Slot
import net.minecraft.world.scores.DisplaySlot
import org.polyfrost.compose.minecraft.screen.ComposeScreen
//?}
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.keyframe.compat.ChattingCompat
import org.polyfrost.keyframe.KeyframeMod
import org.polyfrost.keyframe.compat.PolyPlusCompat
import org.polyfrost.keyframe.compat.profilerChart
//? if <1.21.1 {
/*import org.polyfrost.keyframe.compat.LevelLoadingScreen
import org.polyfrost.keyframe.compat.clientSideCloseContainer
import org.polyfrost.keyframe.compat.tick
*///?}
//? if <1.21.11 {
/*import org.polyfrost.keyframe.compat.debugEntries
*///?}
//? if <26.2 {
/*import org.polyfrost.keyframe.compat.hud
import org.polyfrost.keyframe.compat.isHidden
import org.polyfrost.keyframe.compat.screen
import org.polyfrost.keyframe.compat.setScreen
import org.polyfrost.keyframe.compat.toggle
*///?}
//? if >=1.21.1 {
import org.polyfrost.keyframe.compat.BetterScreensCompat
//?}
//? if >=1.21.1 <1.21.11 {
/*import org.polyfrost.keyframe.compat.init
import org.polyfrost.keyframe.compat.popMatrix
import org.polyfrost.keyframe.compat.pushMatrix
import org.polyfrost.keyframe.compat.scale
import org.polyfrost.keyframe.compat.translate
*///?}
//? if >=1.21.11 <26.2 {
/*import org.polyfrost.keyframe.compat.map
*///?}
import org.polyfrost.keyframe.editor.Editor
import org.polyfrost.keyframe.export.Export
import org.polyfrost.keyframe.export.PreviewFrame
import org.polyfrost.keyframe.recording.ReplayFile
import org.polyfrost.keyframe.recording.ReplayReader
import org.polyfrost.keyframe.recording.ReplayRecord
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeyPressMode
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import kotlin.math.floor

private const val CURSOR_PAYLOAD_LEN = 16
private const val DEBUG_OVERLAY = 1
private const val TAB_LIST = 2
private const val HIDE_GUI = 4
private const val PROFILER_CHART = 8
private const val CHAT_PEEK = 16
private const val HUDS_HIDDEN_BY_KEY = 32
private const val RECIPE_BOOK = 64
private const val UNRECORDED_SCREEN_GRACE_TICKS = 2
private const val STAGE_EXIT_TICKS = 20

class CursorSample(override val time: Double, val x: Float, val y: Float, val guiScale: Int) : Timed {
	val mouseX: Int get() = floor(x).toInt()
	//? if >=1.21.1 {
	val mouseY: Int get() = floor(y).toInt()
	//?} else
	//val mouseY: Int get() = kotlin.math.ceil(y).toInt()
}

internal fun encodeCursor(partial: Float, x: Float, y: Float, guiScale: Int): ByteArray =
	ByteBuffer.allocate(CURSOR_PAYLOAD_LEN).putFloat(partial).putFloat(x).putFloat(y).putInt(guiScale).array()

internal fun decodeCursor(record: ReplayRecord): CursorSample? {
	if (record.type != ReplayFile.INPUT || record.payload.size != CURSOR_PAYLOAD_LEN) return null
	val buffer = ByteBuffer.wrap(record.payload)
	return CursorSample(record.tick + buffer.getFloat().toDouble(), buffer.getFloat(), buffer.getFloat(), buffer.getInt())
}

internal fun interpolateCursor(before: CursorSample, after: CursorSample, time: Double): CursorSample {
	val progress = progress(before, after, time)
	return CursorSample(time, before.x + (after.x - before.x) * progress, before.y + (after.y - before.y) * progress, after.guiScale)
}

data class ScreenState(
	val debugOverlay: Boolean,
	val tabList: Boolean,
	val hideGui: Boolean,
	val screen: String,
	val creativeTab: String,
	val creativeScroll: Float,
	val editBoxes: List<String>,
	val scrollAreas: List<Double>,
	val profilerChart: Boolean = false,
	val chatPeek: Boolean = false,
	val chatScroll: Int = 0,
	val hudsHiddenByKey: Boolean = false,
	val hudKeys: List<String> = emptyList(),
	val page: String = "",
	val dragMode: Int = -1,
	val dragSlots: List<Int> = emptyList(),
	val tradePage: Int = 0,
	val recipeBook: Boolean = false,
)

internal fun encodeScreenState(state: ScreenState): ByteArray {
	val bytes = ByteArrayOutputStream()
	DataOutputStream(bytes).run {
		writeByte(
			(if (state.debugOverlay) DEBUG_OVERLAY else 0) or
				(if (state.tabList) TAB_LIST else 0) or
				(if (state.hideGui) HIDE_GUI else 0) or
				(if (state.profilerChart) PROFILER_CHART else 0) or
				(if (state.chatPeek) CHAT_PEEK else 0) or
				(if (state.hudsHiddenByKey) HUDS_HIDDEN_BY_KEY else 0) or
				(if (state.recipeBook) RECIPE_BOOK else 0),
		)
		writeText(state.screen)
		writeText(state.creativeTab)
		writeFloat(state.creativeScroll)
		writeInt(state.editBoxes.size)
		state.editBoxes.forEach { writeText(it) }
		writeInt(state.scrollAreas.size)
		state.scrollAreas.forEach { writeDouble(it) }
		writeInt(state.chatScroll)
		writeInt(state.hudKeys.size)
		state.hudKeys.forEach { writeText(it) }
		writeText(state.page)
		writeInt(state.dragMode)
		writeInt(state.dragSlots.size)
		state.dragSlots.forEach { writeInt(it) }
		writeInt(state.tradePage)
	}
	return bytes.toByteArray()
}

internal fun decodeScreenState(payload: ByteArray): ScreenState? = try {
	DataInputStream(ByteArrayInputStream(payload)).run {
		val flags = readUnsignedByte()
		ScreenState(
			flags and DEBUG_OVERLAY != 0,
			flags and TAB_LIST != 0,
			flags and HIDE_GUI != 0,
			readText(),
			readText(),
			readFloat(),
			readList { readText() },
			readList { readDouble() },
			flags and PROFILER_CHART != 0,
			flags and CHAT_PEEK != 0,
			if (available() == 0) 0 else readInt(),
			flags and HUDS_HIDDEN_BY_KEY != 0,
			if (available() == 0) emptyList() else readList { readText() },
			if (available() == 0) "" else readText(),
			if (available() == 0) -1 else readInt(),
			if (available() == 0) emptyList() else readList { readInt() },
			if (available() == 0) 0 else readInt(),
			flags and RECIPE_BOOK != 0,
		)
	}
} catch (_: IOException) {
	null
}

private fun DataOutputStream.writeText(text: String) {
	val bytes = text.toByteArray(Charsets.UTF_8)
	writeInt(bytes.size)
	write(bytes)
}

private fun DataInputStream.readText(): String {
	val length = readInt()
	if (length !in 0..available()) throw EOFException()
	return String(readNBytes(length), Charsets.UTF_8)
}

private fun <T> DataInputStream.readList(item: DataInputStream.() -> T): List<T> {
	val count = readInt()
	if (count !in 0..available()) throw EOFException()
	return List(count) { item() }
}

internal fun encodeTransition(screen: String, style: String?): ByteArray =
	(if (style == null) screen else "$screen\n$style").toByteArray(Charsets.UTF_8)

internal fun decodeTransition(payload: ByteArray): Pair<String, String?> {
	val parts = String(payload, Charsets.UTF_8).split('\n', limit = 2)
	return parts[0] to parts.getOrNull(1)
}

internal class ChangedPayload {
	private var last: ByteArray? = null

	fun changed(payload: ByteArray): Boolean {
		if (payload.contentEquals(last)) return false
		last = payload
		return true
	}

	fun reset() {
		last = null
	}
}

internal fun <N> flattened(nodes: List<N>, children: (N) -> List<N>): List<N> =
	nodes.flatMap { listOf(it) + flattened(children(it), children) }

private val AUTH_COMMANDS = setOf("login", "l", "log", "register", "reg", "changepassword", "changepw", "cp", "unregister", "unreg", "premium")

internal fun redactCommand(text: String): String {
	if (!text.startsWith("/")) return text
	val name = text.substring(1).substringBefore(' ')
	return if (name.lowercase().substringAfter(':') in AUTH_COMMANDS) text.substring(0, minOf(text.length, name.length + 2)) else text
}

internal fun construct(type: Class<*>, context: List<Any>): Any? {
	if (Modifier.isAbstract(type.modifiers)) return null
	for (constructor in type.constructors.sortedBy { it.parameterCount }) {
		val args = constructor.parameterTypes.map { param -> context.firstOrNull(param.kotlin.javaObjectType::isInstance) }
		if (null !in args) return constructor.newInstance(*args.toTypedArray())
	}
	return null
}

abstract class ScreenReplayCore {
	protected val logger = LoggerFactory.getLogger(KeyframeMod.MOD_ID)

	private var reader: ReplayReader? = null
	private var track: SampleTrack<CursorSample>? = null
	private var pending: String? = null
	private var recorded: String? = null
	private var recordedStyle: String? = null
	private var recordedAt = 0
	private var mismatchSince = -1
	var previewed: Screen? = null
		protected set
	private var state: ScreenState? = null
	private var tabList = false
	private var ownDebugOverlay = false
	private var ownHideGui = false
	private var ownProfilerChart = false
	private var ownChatPeek = false

	val screenAge: Int
		get() = Keyframe.tick - recordedAt

	protected abstract fun applyToScreen(screen: Screen, state: ScreenState)

	internal abstract fun create(name: String, player: LocalPlayer?, current: Screen?): Screen?

	protected abstract fun pauseScreen(): Screen

	protected abstract fun adopted(screen: Screen)

	protected abstract var chatScroll: Int

	fun begin(reader: ReplayReader) {
		val mc = Minecraft.getInstance()
		ownDebugOverlay = mc.debugEntries.isOverlayVisible
		ownHideGui = mc.gui.hud.isHidden
		ownProfilerChart = mc.profilerChart
		ownChatPeek = ChattingCompat.peeking()
		this.reader = reader
		track = SampleTrack({ _, before, after, _, time -> interpolateCursor(before, after, time) }) { generateSequence(reader::next).firstNotNullOfOrNull(::decodeCursor) }
	}

	fun end() {
		adopt(null)
		PolyPlusCompat.skip(STAGE_EXIT_TICKS)
		reader?.close()
		reader = null
		track = null
		pending = null
		recorded = null
		recordedStyle = null
		recordedAt = 0
		mismatchSince = -1
		state = null
		tabList = false
		showOverlays(ownDebugOverlay, ownHideGui, ownProfilerChart, ownChatPeek)
		chatScroll = 0
		HudManager.resetVisibilityKeys()
	}

	fun onTransition(record: ReplayRecord) {
		val (screen, style) = decodeTransition(record.payload)
		pending = screen
		recorded = screen
		recordedStyle = style
		recordedAt = record.tick
		mismatchSince = -1
		flush()
	}

	fun onState(record: ReplayRecord) {
		state = decodeScreenState(record.payload) ?: return
		applyState()
	}

	fun flush() {
		switchScreen()
		closeUnrecorded()
		applyState()
	}

	private fun closeUnrecorded() {
		val name = recorded ?: return
		if (pending != null || Keyframe.rolling) return
		val current = if (Keyframe.previewing) previewed else Minecraft.getInstance().gui.screen()
		if (current == null || current.javaClass.name == name) {
			mismatchSince = -1
			return
		}
		val tick = Keyframe.tick
		if (mismatchSince !in 0..tick) {
			mismatchSince = tick
		} else if (tick - mismatchSince >= UNRECORDED_SCREEN_GRACE_TICKS) {
			recorded = null
			pending = name
			switchScreen()
		}
	}

	private fun switchScreen() {
		val name = pending ?: return
		val mc = Minecraft.getInstance()
		val player = mc.player
		if ((player == null && !Keyframe.inMenu) || mc.gui.screen() is LevelLoadingScreen || Keyframe.rolling) return
		val current = if (Keyframe.previewing) previewed else mc.gui.screen()
		pending = null
		if (current?.javaClass?.name == name.ifEmpty { null }) return
		if (current != null) player?.clientSideCloseContainer()
		val screen = create(name, player, current)
		try {
			if (Keyframe.previewing) adopt(screen) else if (screen != null || (player == null && name.isEmpty())) mc.gui.setScreen(screen)
		} catch (e: RuntimeException) {
			drop(e)
		}
		if (screen == null) PolyPlusCompat.skip(screenAge)
	}

	private fun applyState() {
		val state = state ?: return
		if (Keyframe.rolling) return
		tabList = state.tabList
		showOverlays(state.debugOverlay, state.hideGui, state.profilerChart, state.chatPeek)
		chatScroll = state.chatScroll
		showHudKeys(state.hudsHiddenByKey, state.hudKeys)
		val screen = (if (Keyframe.previewing) previewed else Minecraft.getInstance().gui.screen()) ?: return
		if (screen.width == 0 || screen.javaClass.name != state.screen) return
		try {
			applyToScreen(screen, state)
			if (!Editor.away) OneConfigPages.show(screen, state.page)
		} catch (e: RuntimeException) {
			logger.warn("Could not apply replayed state to {}", state.screen, e)
			this.state = state.copy(screen = "")
		}
	}

	private fun showOverlays(debugOverlay: Boolean, hideGui: Boolean, profilerChart: Boolean, chatPeek: Boolean) {
		ChattingCompat.setPeeking(chatPeek)
		val mc = Minecraft.getInstance()
		mc.debugEntries.isOverlayVisible = debugOverlay
		mc.profilerChart = profilerChart
		if (mc.gui.hud.isHidden != hideGui) mc.gui.hud.toggle()
	}

	protected fun hudKeys(): List<String> = HudManager.activeInstances.filter { it.visibilityKeyActive }.mapNotNull { it.tree?.id }

	private fun showHudKeys(hiddenByKey: Boolean, ids: List<String>) {
		if (hiddenByKey != HudManager.allHudsHiddenByKey) {
			HudManager.resetAllHudsKey()
			if (hiddenByKey) HudManager.allHudsKeyInput(true, KeyPressMode.Held, 0)
		}
		for (hud in HudManager.activeInstances) {
			val active = hud.tree?.id in ids
			if (active == hud.visibilityKeyActive) continue
			hud.resetVisibilityKey()
			if (active) hud.visibilityKeyInput(true)
		}
	}

	fun tabListDown(down: Boolean): Boolean = if (Keyframe.active) tabList else down

	fun adopt(screen: Screen?) {
		if (screen === previewed) return
		previewed?.removed()
		previewed = screen
		PolyPlusCompat.onScreen(screen)
		if (screen != null) adopted(screen)
	}

	fun tickPreview() {
		try {
			previewed?.takeIf { it.width > 0 }?.tick()
		} catch (e: RuntimeException) {
			drop(e)
		}
	}

	fun drop(cause: RuntimeException) {
		logger.warn("Dropping a replayed screen that failed", cause)
		pending = ""
	}

	internal fun reflect(name: String, player: LocalPlayer?, current: Screen?): Screen? {
		val mc = Minecraft.getInstance()
		return try {
			val type = Class.forName(name, false, javaClass.classLoader)
			if (!Screen::class.java.isAssignableFrom(type)) return null
			construct(type, listOfNotNull(current, pauseScreen(), mc.options, player, player?.stats, mc.level, mc, false, PolyPlusCompat.style(name, recordedStyle))) as Screen?
		} catch (e: ReflectiveOperationException) {
			logger.warn("Could not rebuild screen {}", name, e)
			null
		} catch (e: LinkageError) {
			logger.warn("Could not rebuild screen {}", name, e)
			null
		}
	}

	protected fun sample(deltaTracker: DeltaTracker, width: Int, height: Int): CursorSample? {
		val sample = track?.at(Keyframe.tick + deltaTracker.getGameTimeDeltaPartialTick(true).toDouble()) ?: return null
		return CursorSample(sample.time, width / 2 + sample.x, height / 2 + sample.y, sample.guiScale)
	}
}

//? if >=1.21.1 {
object ScreenReplay : ScreenReplayCore() {
	var extractingPreview = false
		private set

	@JvmField
	var bookScale = 1f

	override fun applyToScreen(screen: Screen, state: ScreenState) {
		applyRecipeBook(screen, state.recipeBook)
		val creative = screen as? CreativeModeInventoryScreen
		if (creative != null) {
			Identifier.tryParse(state.creativeTab)?.let(BuiltInRegistries.CREATIVE_MODE_TAB::getValue)?.let(creative::setSelectedTab)
		}
		val widgets = widgets(screen)
		var edited = false
		widgets.filterIsInstance<EditBox>().zip(state.editBoxes).forEach { (box, text) ->
			if (box.value != text) {
				setText(box, text)
				edited = true
			}
		}
		//? if >=1.21.11 {
		widgets.filterIsInstance<AbstractScrollArea>().zip(state.scrollAreas).forEach { (area, amount) ->
			if (area.scrollAmount() != amount) area.setScrollAmount(amount)
		}
		//?} else {
		/*widgets.filterIsInstance<AbstractSelectionList<*>>().zip(state.scrollAreas).forEach { (area, amount) ->
			if (area.scrollAmount != amount) area.setScrollAmount(amount)
		}
		*///?}
		if (creative != null) {
			if (edited) creative.refreshSearchResults()
			if (creative.scrollOffs != state.creativeScroll) {
				creative.scrollOffs = state.creativeScroll
				creative.menu.scrollTo(state.creativeScroll)
			}
		}
		if (screen is AbstractContainerScreen<*>) applyDrag(screen, state)
	}

	//? if >=1.21.11 {
	private fun recipeBookMenu(screen: Screen?): RecipeBookMenu? = (screen as? AbstractContainerScreen<*>)?.menu as? RecipeBookMenu
	//?} else
	//private fun recipeBookMenu(screen: Screen?): RecipeBookMenu<*, *>? = (screen as? AbstractContainerScreen<*>)?.menu as? RecipeBookMenu<*, *>

	private fun recipeBookOpen(screen: Screen?): Boolean {
		val menu = recipeBookMenu(screen) ?: return false
		return Minecraft.getInstance().player?.recipeBook?.isOpen(menu.recipeBookType) == true
	}

	private fun applyRecipeBook(screen: Screen, open: Boolean) {
		val menu = recipeBookMenu(screen) ?: return
		val book = Minecraft.getInstance().player?.recipeBook ?: return
		if (book.isOpen(menu.recipeBookType) == open) return
		book.setOpen(menu.recipeBookType, open)
		screen.init(screen.width, screen.height)
	}

	private fun applyDrag(screen: AbstractContainerScreen<*>, state: ScreenState) {
		val slots = screen.quickCraftSlots
		slots.clear()
		val entries = slotEntries(screen).associateBy(::slotOf)
		state.dragSlots.mapNotNullTo(slots) { screen.menu.slots.getOrNull(it)?.let(entries::get) }
		screen.isQuickCrafting = state.dragMode >= 0
		if (state.dragMode < 0) return
		screen.quickCraftingType = state.dragMode
		screen.recalculateQuickCraftRemaining()
	}

	private fun dragMode(screen: Screen?): Int {
		val container = screen as? AbstractContainerScreen<*> ?: return -1
		return if (container.isQuickCrafting) container.quickCraftingType else -1
	}

	private fun dragSlots(screen: Screen?): List<Int> {
		if (dragMode(screen) < 0) return emptyList()
		val container = screen as AbstractContainerScreen<*>
		return container.quickCraftSlots.map { container.menu.slots.indexOf(slotOf(it)) }
	}

	//? if >=26.4 {
	private fun slotEntries(screen: AbstractContainerScreen<*>): List<SlotWidget> = widgets(screen).filterIsInstance<SlotWidget>()

	private fun slotOf(entry: SlotWidget): Slot = entry.slot()
	//?} else {
	/*private fun slotEntries(screen: AbstractContainerScreen<*>): List<Slot> = screen.menu.slots

	private fun slotOf(entry: Slot): Slot = entry
	*///?}

	private fun setText(box: EditBox, text: String) {
		val responder = box.responder
		box.setResponder {}
		box.setValue(text)
		responder?.let(box::setResponder)
	}

	private fun widgets(screen: Screen): List<GuiEventListener> =
		flattened(screen.children()) { (it as? ContainerEventHandler)?.children().orEmpty() }

	val typing: Boolean
		get() = Minecraft.getInstance().gui.screen()?.let(::widgets).orEmpty().any { it is EditBox && it.isFocused }

	fun sampleState(): ByteArray {
		val mc = Minecraft.getInstance()
		val screen = mc.gui.screen()
		val creative = screen as? CreativeModeInventoryScreen
		val widgets = screen?.let(::widgets).orEmpty()
		return encodeScreenState(
			ScreenState(
				mc.debugEntries.isOverlayVisible,
				tabListShown(mc),
				mc.gui.hud.isHidden,
				screen?.javaClass?.name.orEmpty(),
				creative?.let { BuiltInRegistries.CREATIVE_MODE_TAB.getKey(it.getSelectedTab())?.toString() }.orEmpty(),
				creative?.scrollOffs ?: 0f,
				widgets.filterIsInstance<EditBox>().map { redactCommand(it.value) },
				//? if >=1.21.11 {
				widgets.filterIsInstance<AbstractScrollArea>().map { it.scrollAmount() },
				//?} else
				//widgets.filterIsInstance<AbstractSelectionList<*>>().map { it.scrollAmount },
				mc.profilerChart,
				ChattingCompat.peeking(),
				chatScroll,
				HudManager.allHudsHiddenByKey,
				hudKeys(),
				OneConfigPages.sample(screen),
				dragMode(screen),
				dragSlots(screen),
				recipeBook = recipeBookOpen(screen),
			),
		)
	}

	private fun tabListShown(mc: Minecraft): Boolean {
		val level = mc.level ?: return false
		val player = mc.player ?: return false
		return mc.options.keyPlayerList.isDown &&
			(!mc.isLocalServer || player.connection.listedOnlinePlayers.size > 1 || level.scoreboard.getDisplayObjective(DisplaySlot.LIST) != null)
	}

	override fun adopted(screen: Screen) {
		screen.added()
	}

	override var chatScroll: Int
		get() = Minecraft.getInstance().gui.hud.chat.chatScrollbarPos
		set(value) {
			Minecraft.getInstance().gui.hud.chat.chatScrollbarPos = value
		}

	fun previewsChat(): Boolean = previewed is ChatScreen

	fun extractPreview(graphics: GuiGraphicsExtractor, deltaTracker: DeltaTracker) {
		if (FreeCamera.current != null) return
		val screen = previewed ?: return
		val containerScale = if (screen is AbstractContainerScreen<*>) BetterScreensCompat.containerScale() else null
		PreviewFrame.fitGui(graphics, containerScale) {
			val cursor = sample(deltaTracker, graphics)
			extractingPreview = true
			try {
				if (screen.width != graphics.guiWidth() || screen.height != graphics.guiHeight()) screen.init(graphics.guiWidth(), graphics.guiHeight())
				//? if >=26.4 {
				withMouse(graphics, cursor?.mouseX ?: -1, cursor?.mouseY ?: -1) { screen.extractRenderStateWithTooltipAndSubtitles(graphics) }
				//?} else
				//screen.extractRenderStateWithTooltipAndSubtitles(graphics, cursor?.mouseX ?: -1, cursor?.mouseY ?: -1, deltaTracker.getGameTimeDeltaTicks())
				if (cursor != null) drawCursor(graphics, cursor)
			} catch (e: RuntimeException) {
				drop(e)
			} finally {
				extractingPreview = false
			}
			//? if >=1.21.11
			graphics.requestCursor(CursorType.DEFAULT)
		}
	}

	//? if >=26.4 {
	fun withMouse(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, extract: Runnable) {
		val realX = graphics.mouseX
		val realY = graphics.mouseY
		graphics.mouseX = mouseX
		graphics.mouseY = mouseY
		try {
			extract.run()
		} finally {
			graphics.mouseX = realX
			graphics.mouseY = realY
		}
	}
	//?}

	fun extractPreviewDebugOverlay(graphics: GuiGraphicsExtractor) {
		//? if >=1.21.11 {
		if (!Keyframe.previewing || !Export.renderHud()) return
		PreviewFrame.fitGui(graphics) { Minecraft.getInstance().gui.hud.extractDebugOverlay(graphics) }
		//?}
	}

	var extractedPreviewToasts = false

	fun extractPreviewToasts(graphics: GuiGraphicsExtractor) {
		if (!Keyframe.previewing) return
		extractedPreviewToasts = true
		if (!Export.renderHud()) return
		val mc = Minecraft.getInstance()
		PreviewFrame.fitGui(graphics) {
			//? if >=26.2 {
			mc.gui.toastManager().extractRenderState(graphics)
			//?} elif >=26.1 {
			/*mc.toastManager.extractRenderState(graphics)
			*///?} elif >=1.21.11 {
			/*mc.toastManager.render(graphics)
			*///?} else
			//mc.toasts.render(graphics)
		}
		//? if >=1.21.11
		graphics.nextStratum()
	}

	override fun pauseScreen() = PauseScreen(true)

	override fun create(name: String, player: LocalPlayer?, current: Screen?): Screen? = when (name) {
		InventoryScreen::class.java.name -> player?.let { InventoryScreen(it) }
		CreativeModeInventoryScreen::class.java.name -> player?.let {
			CreativeModeInventoryScreen(
				it,
				it.connection.enabledFeatures(),
				Minecraft.getInstance().options.operatorItemsTab().get(),
			)
		}
		PauseScreen::class.java.name -> PauseScreen(true)
		//? if >=1.21.11 {
		ChatScreen::class.java.name -> ChatScreen("", false)
		//?} else
		//ChatScreen::class.java.name -> ChatScreen("")
		"" -> null
		else -> reflect(name, player, current)
	}

	fun sampleCursor(deltaTracker: DeltaTracker): ByteArray {
		val mc = Minecraft.getInstance()
		val window = mc.window
		val mouse = mc.mouseHandler
		return encodeCursor(
			deltaTracker.getGameTimeDeltaPartialTick(true),
			(mouse.xpos * window.guiScaledWidth / window.screenWidth - window.guiScaledWidth / 2).toFloat(),
			(mouse.ypos * window.guiScaledHeight / window.screenHeight - window.guiScaledHeight / 2).toFloat(),
			//? if >=1.21.11 {
			window.guiScale,
			//?} else
			//window.guiScale.toInt(),
		)
	}

	fun cursor(deltaTracker: DeltaTracker, graphics: GuiGraphicsExtractor): CursorSample? =
		if (Keyframe.previewing) null else sample(deltaTracker, graphics)

	fun aim(screen: Screen, graphics: GuiGraphicsExtractor, cursor: CursorSample) {
		if (screen !is ComposeScreen) return
		val window = Minecraft.getInstance().window
		screen.testPointer = Offset(cursor.x * window.screenWidth / graphics.guiWidth(), cursor.y * window.screenHeight / graphics.guiHeight())
	}

	fun showsReplayedScreen(): Boolean = Keyframe.previewing || FreeCamera.current == null

	private fun sample(deltaTracker: DeltaTracker, graphics: GuiGraphicsExtractor): CursorSample? =
		sample(deltaTracker, graphics.guiWidth(), graphics.guiHeight())

	fun drawCursor(graphics: GuiGraphicsExtractor, cursor: CursorSample) {
		if (!showsReplayedScreen()) return
		val image = SystemCursor.get() ?: return
		graphics.pose().pushMatrix().translate(cursor.x, cursor.y).scale(image.scale / cursor.guiScale)
		//? if >=1.21.11 {
		graphics.blit(GuiPipeline.TEXTURED, image.texture, -image.hotX, -image.hotY, 0f, 0f, image.width, image.height, image.width, image.height)
		//?} else
		//graphics.blit(image.texture, -image.hotX, -image.hotY, 0f, 0f, image.width, image.height, image.width, image.height)
		graphics.pose().popMatrix()
	}
}
//?}

//? if 1.8.9 {
/*object ScreenReplay : ScreenReplayCore() {
	@JvmStatic
	var drawingPreview: Screen? = null
		private set

	private var detachedTarget: RenderTarget? = null

	private var cursorOverCompose: CursorSample? = null

	private val viewport = BufferUtils.createIntBuffer(16)

	override fun applyToScreen(screen: Screen, state: ScreenState) {
		val creative = screen as? CreativeInventoryScreen
		state.creativeTab.toIntOrNull()?.let { CreativeModeTab.ALL.getOrNull(it) }?.let { creative?.setSelectedTab(it) }
		var edited = false
		widgets<EditBox>(screen).zip(state.editBoxes).forEach { (box, text) ->
			if (box.value != text) {
				box.value = text
				edited = true
			}
		}
		if (edited) creative?.search()
		widgets<ListWidget>(screen).zip(state.scrollAreas).forEach { (list, amount) ->
			list.scrollAmount = amount.toFloat()
		}
		if (creative != null && creative.scrollPosition != state.creativeScroll) {
			creative.scrollPosition = state.creativeScroll
			(creative.menu as CreativeInventoryScreen.CreativePlayerMenu).scrollItems(state.creativeScroll)
		}
		if (screen is VillagerScreen && screen.currentPage != state.tradePage) {
			screen.currentPage = state.tradePage
			(screen.menu as TraderMenu).setRecipeIndex(state.tradePage)
		}
		if (screen is AbstractContainerScreen) applyDrag(screen, state)
	}

	private fun applyDrag(screen: AbstractContainerScreen, state: ScreenState) {
		val slots = screen.draggedInvSlots
		slots.clear()
		state.dragSlots.mapNotNullTo(slots, screen.menu.slots::getOrNull)
		screen.isDraggingItem = state.dragMode >= 0
		if (state.dragMode < 0) return
		screen.clickDragMode = state.dragMode
		screen.updateDraggedStackRemainder()
	}

	private fun dragMode(screen: Screen?): Int {
		val container = screen as? AbstractContainerScreen ?: return -1
		return if (container.isDraggingItem) container.clickDragMode else -1
	}

	private fun dragSlots(screen: Screen?): List<Int> {
		if (dragMode(screen) < 0) return emptyList()
		val container = screen as AbstractContainerScreen
		return container.draggedInvSlots.map(container.menu.slots::indexOf)
	}

	private inline fun <reified T> widgets(screen: Screen): List<T> = screen.`keyframe$getWidgets`().filterIsInstance<T>()

	val typing: Boolean
		get() = Minecraft.getInstance().screen?.let { widgets<EditBox>(it) }.orEmpty().any { it.isFocused }

	fun sampleState(): ByteArray {
		val mc = Minecraft.getInstance()
		val screen = mc.screen
		val creative = screen as? CreativeInventoryScreen
		return encodeScreenState(
			ScreenState(
				mc.options.debugEnabled,
				tabListShown(mc),
				mc.options.hideGui,
				screen?.javaClass?.name.orEmpty(),
				if (creative != null) CreativeInventoryScreen.selectedTab.toString() else "",
				creative?.scrollPosition ?: 0f,
				screen?.let { widgets<EditBox>(it) }.orEmpty().map { redactCommand(it.value) },
				screen?.let { widgets<ListWidget>(it) }.orEmpty().map { it.scrollAmount.toDouble() },
				mc.profilerChart,
				ChattingCompat.peeking(),
				chatScroll,
				HudManager.allHudsHiddenByKey,
				hudKeys(),
				OneConfigPages.sample(screen),
				dragMode(screen),
				dragSlots(screen),
				(screen as? VillagerScreen)?.currentPage ?: 0,
			),
		)
	}

	private fun tabListShown(mc: Minecraft): Boolean {
		val world = mc.level ?: return false
		val player = mc.player ?: return false
		return mc.options.keyPlayerList.isDown &&
			(!mc.isIntegratedServerRunning || player.networkHandler.onlinePlayers.size > 1 || world.scoreboard.getDisplayObjective(0) != null)
	}

	override fun adopted(screen: Screen) {
		try {
			val mc = Minecraft.getInstance()
			val window = Window(mc)
			init(screen, mc, window.width, window.height)
		} catch (e: RuntimeException) {
			previewed = null
			drop(e)
		}
	}

	private fun init(screen: Screen, mc: Minecraft, width: Int, height: Int) {
		screen.init(mc, width, height)
		(screen as? StatsListener)?.onStatsReady()
	}

	override var chatScroll: Int
		get() = Minecraft.getInstance().gui.chat.chatScrollbarPos
		set(value) {
			Minecraft.getInstance().gui.chat.chatScrollbarPos = value
		}

	fun previewsChat(): Boolean = previewed is ChatScreen

	@JvmStatic
	fun drawPreview(deltaTracker: DeltaTracker) {
		if (FreeCamera.current != null) return
		val screen = previewed ?: return
		val containerScale = if (screen is AbstractContainerScreen) BetterScreensCompat.containerScale() else null
		val mc = Minecraft.getInstance()
		var cursor: CursorSample? = null
		var guiWidth = 0
		PreviewFrame.fitGui {
			val window = Window(mc)
			cursor = sample(deltaTracker, window)
			guiWidth = window.width
		}
		PreviewFrame.fitGui(containerScale) {
			val window = Window(mc)
			val scale = window.width.toFloat() / guiWidth
			val pointer = cursor?.let { CursorSample(it.time, it.x * scale, it.y * scale, it.guiScale) }
			try {
				if (screen.width != window.width || screen.height != window.height) init(screen, mc, window.width, window.height)
				drawingPreview = screen
				try {
					if (!drawDetached(screen, pointer)) screen.render(pointer?.mouseX ?: -1, pointer?.mouseY ?: -1, deltaTracker.getGameTimeDeltaTicks())
				} finally {
					drawingPreview = null
					Lighting.turnOff()
				}
			} catch (e: RuntimeException) {
				drop(e)
			}
		}
		cursor?.let { PreviewFrame.fitGui { drawCursor(it) } }
	}

	@JvmStatic
	var drewPreviewToasts = false

	@JvmStatic
	fun drawPreviewToasts() {
		if (!Keyframe.previewing) return
		drewPreviewToasts = true
		if (Export.renderHud()) PreviewFrame.fitGui { Minecraft.getInstance().toast.render() }
	}

	private fun drawDetached(screen: Screen, cursor: CursorSample?): Boolean {
		if (screen !is ComposeScreen || !GLX.useFbo()) return false
		val mc = Minecraft.getInstance()
		val window = Window(mc)
		GL11.glGetInteger(GL11.GL_VIEWPORT, viewport)
		val x = viewport.get(0)
		val y = viewport.get(1)
		val width = viewport.get(2)
		val height = viewport.get(3)
		if (width <= 0 || height <= 0) return false
		val target = detachedTarget ?: RenderTarget(width, height, false).also {
			it.setClearColor(0f, 0f, 0f, 0f)
			detachedTarget = it
		}
		if (target.viewWidth != width || target.viewHeight != height) target.resize(width, height)
		target.clear()
		val pointerX = cursor?.let { it.x * width / window.width } ?: Float.NaN
		val pointerY = cursor?.let { it.y * height / window.height } ?: Float.NaN
		screen.drawDetached(target.frameBufferId, width, height, width.toFloat() / mc.width, pointerX, pointerY)
		mc.mainRenderTarget.bindWrite(false)
		GlStateManager.viewport(x, y, width, height)
		blit(target.colorTextureId, window.width.toDouble(), window.height.toDouble())
		return true
	}

	private fun blit(texture: Int, width: Double, height: Double) {
		GlStateManager.enableTexture()
		GlStateManager.enableBlend()
		GlStateManager.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GlStateManager.disableAlphaTest()
		GlStateManager.color4f(1f, 1f, 1f, 1f)
		GlStateManager.bindTexture(texture)
		val tesselator = Tesselator.getInstance()
		val buffer = tesselator.buffer
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX)
		buffer.vertex(0.0, 0.0, 0.0).texture(0.0, 1.0).nextVertex()
		buffer.vertex(0.0, height, 0.0).texture(0.0, 0.0).nextVertex()
		buffer.vertex(width, height, 0.0).texture(1.0, 0.0).nextVertex()
		buffer.vertex(width, 0.0, 0.0).texture(1.0, 1.0).nextVertex()
		tesselator.end()
		GlStateManager.enableAlphaTest()
		GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
		GlStateManager.disableBlend()
	}

	override fun pauseScreen() = PauseScreen()

	override fun create(name: String, player: LocalPlayer?, current: Screen?): Screen? = when (name) {
		SurvivalInventoryScreen::class.java.name -> player?.let { SurvivalInventoryScreen(it) }
		CreativeInventoryScreen::class.java.name -> player?.let { CreativeInventoryScreen(it) }
		PauseScreen::class.java.name -> PauseScreen()
		ChatScreen::class.java.name -> ChatScreen()
		CommandBlockScreen::class.java.name -> CommandBlockScreen(ReplayedCommandBlock())
		"" -> null
		else -> reflect(name, player, current)
	}

	private class ReplayedCommandBlock : CommandExecutor() {
		override fun markDirty() {}
		override fun getType() = 0
		override fun writeInfo(buf: ByteBuf) {}
		override fun getCommandSourceBlockPos(): BlockPos? = null
		override fun getCommandSourcePos(): Vec3? = null
		override fun getCommandSourceWorld(): Level? = Minecraft.getInstance().level
		override fun asEntity(): Entity? = null
	}

	fun sampleCursor(deltaTracker: DeltaTracker): ByteArray {
		val mc = Minecraft.getInstance()
		val window = Window(mc)
		val x = Mouse.getX().toDouble() * window.scaledWidth / mc.width
		val y = window.scaledHeight - Mouse.getY().toDouble() * window.scaledHeight / mc.height - 1
		return encodeCursor(
			deltaTracker.getGameTimeDeltaPartialTick(true),
			(x - window.width / 2).toFloat(),
			(y - window.height / 2).toFloat(),
			window.scale,
		)
	}

	@JvmStatic
	fun cursor(deltaTracker: DeltaTracker): CursorSample? =
		if (Keyframe.previewing) null else sample(deltaTracker, Window(Minecraft.getInstance()))

	@JvmStatic
	fun showsReplayedScreen(): Boolean = Keyframe.previewing || FreeCamera.current == null

	private fun sample(deltaTracker: DeltaTracker, window: Window): CursorSample? = sample(deltaTracker, window.width, window.height)

	@JvmStatic
	fun aim(screen: Screen, cursor: CursorSample) {
		if (screen !is ComposeScreen) return
		val mc = Minecraft.getInstance()
		val window = Window(mc)
		val ratio = McWindow.pixelRatio()
		screen.testPointer = Offset(cursor.x * mc.width / window.width / ratio, cursor.y * mc.height / window.height / ratio)
	}

	@JvmStatic
	fun drawCursorOver(screen: Screen, cursor: CursorSample) {
		if (screen is ComposeScreen) cursorOverCompose = cursor else drawCursor(cursor)
	}

	@JvmStatic
	fun drawCursorOverCompose() {
		val cursor = cursorOverCompose ?: return
		cursorOverCompose = null
		val mc = Minecraft.getInstance()
		mc.mainRenderTarget.bindWrite(true)
		mc.gameRenderer.setupGuiState()
		GlStateManager.enableTexture()
		GlStateManager.disableDepthTest()
		drawCursor(cursor)
		GlStateManager.enableDepthTest()
		mc.mainRenderTarget.unbindWrite()
	}

	@JvmStatic
	fun drawCursor(cursor: CursorSample) {
		if (!showsReplayedScreen()) return
		val image = SystemCursor.get() ?: return
		val scale = image.scale / cursor.guiScale
		GlStateManager.pushMatrix()
		GlStateManager.translatef(cursor.x, cursor.y, 0f)
		GlStateManager.scalef(scale, scale, 1f)
		GlStateManager.enableBlend()
		GlStateManager.color4f(1f, 1f, 1f, 1f)
		Minecraft.getInstance().textureManager.bind(image.texture)
		GuiElement.drawTexture(-image.hotX, -image.hotY, 0f, 0f, image.width, image.height, image.width.toFloat(), image.height.toFloat())
		GlStateManager.popMatrix()
	}
}
*///?}
