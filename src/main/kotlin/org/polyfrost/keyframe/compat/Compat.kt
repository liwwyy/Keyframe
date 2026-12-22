package org.polyfrost.keyframe.compat

//? if >1.8.9 {
import com.mojang.blaze3d.systems.RenderSystem
//?} else {
/*import dev.rdh.argentum.impl.Argentum
import dev.rdh.argentum.impl.ext.MinecraftExtension
import dev.rdh.argentum.impl.ext.WorldRendererExtension
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.ReceivingLevelScreen
import net.minecraft.client.gui.screen.menu.options.VideoOptionsScreen
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.render.Window
import com.mojang.renderpearl.api.pipeline.RenderTarget
import net.minecraft.client.render.platform.GLX
import com.mojang.blaze3d.platform.GlStateManager
import net.minecraft.client.render.texture.TextureUtil
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.resource.manager.ResourceManager
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.Connection
*///?}
import net.minecraft.resources.Identifier
//? if >1.8.9 {
//? if >=1.21.11 {
import com.mojang.renderpearl.api.textures.FilterMode
import com.mojang.renderpearl.api.textures.GpuTexture
import com.mojang.renderpearl.api.textures.GpuTextureView
//?}
//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.backend.opengl.GlBuffer
import com.mojang.renderpearl.backend.opengl.GlTexture
//?} elif >=26.2 {
/*import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.blaze3d.opengl.GlBuffer
import com.mojang.blaze3d.opengl.GlTexture
*///?} elif >=1.21.11 {
/*import com.mojang.blaze3d.opengl.GlBuffer
import com.mojang.blaze3d.opengl.GlTexture
*///?}
import net.minecraft.client.Minecraft
import java.nio.file.Path
import java.util.UUID
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.VideoSettingsScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.chat.Component
import net.minecraft.util.TimeSource
import net.minecraft.util.Util
//? if >=26.3 {
import com.mojang.renderpearl.api.commands.GpuFence
import org.lwjgl.sdl.SDLMouse
import org.lwjgl.sdl.SDLTimer
import org.lwjgl.sdl.SDLVideo
import org.lwjgl.system.MemoryStack
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import com.mojang.blaze3d.platform.Window
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import org.lwjgl.glfw.GLFW
import org.lwjgl.system.MemoryStack
*///?}
//? if <26.2 {
/*import com.mojang.renderpearl.api.pipeline.RenderTarget
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GameRenderer
*///?}
//? if >=1.21.11 <26.2 {
/*import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.commands.CommandEncoder
*///?}
//? if >=1.21.11 {
import net.minecraft.client.gui.GuiPipeline
//?}
//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.pipeline.variant.GuiRenderPipelineVariant
//?}
//? if <1.21.11 {
/*import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.client.resources.sounds.SoundInstance
*///?}
//? if <1.21.11 {
/*import com.mojang.renderpearl.api.pipeline.TextureTarget
import com.mojang.blaze3d.platform.GlConst
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.player.Inventory
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL21
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GL32
import java.nio.ByteBuffer
*///?}
//? if >=26.3 {
internal const val FENCE_NO_TIMEOUT = GpuFence.NO_TIMEOUT

internal fun realNanos(): Long = SDLTimer.SDL_GetTicksNS()

internal object CursorLock {
	private var x = 0f
	private var y = 0f

	fun lock(u: Float, v: Float) = MemoryStack.stackPush().use { stack ->
		val width = stack.mallocInt(1)
		val height = stack.mallocInt(1)
		SDLVideo.SDL_GetWindowSize(handle(), width, height)
		x = u * width[0]
		y = v * height[0]
		SDLMouse.SDL_SetWindowRelativeMouseMode(handle(), true)
		motion { _, _ -> }
	}

	fun unlock() {
		SDLMouse.SDL_SetWindowRelativeMouseMode(handle(), false)
		SDLMouse.SDL_WarpMouseInWindow(handle(), x, y)
	}

	fun motion(look: (Float, Float) -> Unit) = MemoryStack.stackPush().use { stack ->
		val dx = stack.mallocFloat(1)
		val dy = stack.mallocFloat(1)
		SDLMouse.SDL_GetRelativeMouseState(dx, dy)
		SDLMouse.SDL_WarpMouseInWindow(handle(), x, y)
		look(dx[0], dy[0])
	}

	private fun handle() = Minecraft.getInstance().window.handle()
}
//?} else {
/*internal const val FENCE_NO_TIMEOUT = Long.MAX_VALUE

internal fun realNanos(): Long = (GLFW.glfwGetTime() * 1.0E9).toLong()

internal class FramebufferSize(private val width: Int, private val height: Int) {
	fun width() = width
	fun height() = height
}

internal object CursorLock {
	private var x = 0.0
	private var y = 0.0
	private var lastX = Double.NaN
	private var lastY = Double.NaN
	private var dx = 0.0
	private var dy = 0.0

	fun lock(u: Float, v: Float) = MemoryStack.stackPush().use { stack ->
		val width = stack.mallocInt(1)
		val height = stack.mallocInt(1)
		GLFW.glfwGetWindowSize(handle(), width, height)
		x = u.toDouble() * width[0]
		y = v.toDouble() * height[0]
		lastX = Double.NaN
		dx = 0.0
		dy = 0.0
		val cursorX = stack.mallocDouble(1)
		val cursorY = stack.mallocDouble(1)
		GLFW.glfwGetCursorPos(handle(), cursorX, cursorY)
		GLFW.glfwSetInputMode(handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED)
		GLFW.glfwSetCursorPos(handle(), cursorX[0], cursorY[0])
	}

	fun unlock() {
		GLFW.glfwSetInputMode(handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL)
		GLFW.glfwSetCursorPos(handle(), x, y)
	}

	fun moved(window: Long, cursorX: Double, cursorY: Double, original: Operation<Void>) {
		val stepX = if (lastX.isNaN()) 0.0 else cursorX - lastX
		val stepY = if (lastX.isNaN()) 0.0 else cursorY - lastY
		lastX = cursorX
		lastY = cursorY
		dx += stepX
		dy += stepY
		original.call(window, x + stepX, y + stepY)
	}

	fun motion(look: (Float, Float) -> Unit) {
		look(dx.toFloat(), dy.toFloat())
		dx = 0.0
		dy = 0.0
	}

	private fun handle() = Minecraft.getInstance().window.handle()
}

internal fun Window.queryFramebufferSize(): FramebufferSize = MemoryStack.stackPush().use { stack ->
	val width = stack.mallocInt(1)
	val height = stack.mallocInt(1)
	GLFW.glfwGetFramebufferSize(handle(), width, height)
	FramebufferSize(width[0], height[0])
}

internal fun ClientLevel.addBreakingBlockEffects(pos: BlockPos, direction: Direction, playSound: Boolean) =
	//? if >=1.21.11 {
	addBreakingBlockEffect(pos, direction)
	//?} else
	//Minecraft.getInstance().particleEngine.crack(pos, direction)
*///?}

internal fun mouseSensitivity(): Float = Minecraft.getInstance().options.sensitivity().get().toFloat()

internal fun currentWorldName(): String = Minecraft.getInstance().run { singleplayerServer?.worldData?.levelName ?: currentServer?.name }.orEmpty()

//? if >=26.2 {
internal fun maxTextureSize(): Int = RenderSystem.getDevice().deviceInfo.limits().maxTextureSize()

internal fun setTimeSource(source: TimeSource.NanoTimeSource) = Util.setTimeSource(source)
//?} else {
/*internal fun maxTextureSize(): Int = RenderSystem.getDevice().maxTextureSize

internal fun setTimeSource(source: TimeSource.NanoTimeSource) {
	Util.timeSource = source
}

internal val Gui.hud: Gui get() = this

internal fun Gui.screen(): Screen? = Minecraft.getInstance().screen

internal fun Gui.overlay() = Minecraft.getInstance().overlay

internal fun Gui.setScreen(screen: Screen?) = Minecraft.getInstance().setScreen(screen)

internal val Gui.isHidden: Boolean get() = Minecraft.getInstance().options.hideGui

internal fun Gui.toggle() {
	val options = Minecraft.getInstance().options
	options.hideGui = !options.hideGui
}

internal fun GameRenderer.mainRenderTarget(): RenderTarget = Minecraft.getInstance().mainRenderTarget

*///?}

//? if >=1.21.11 <26.2 {
/*internal fun GpuBuffer.map(read: Boolean, write: Boolean): GpuBuffer.MappedView =
	RenderSystem.getDevice().createCommandEncoder().mapBuffer(this, read, write)

internal fun CommandEncoder.submit() {}
*///?}

//? if >=26.1 {
internal fun resizeRenderTargets(width: Int, height: Int) = Minecraft.getInstance().gameRenderer.resize(width, height)

//? if >=26.4 {
private val PREVIEW_PIPELINE = GuiPipeline.of {
	RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
		.withBindGroupLayout(BindGroupLayouts.PROJECTION)
		.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
		.withColorTargetState(GuiRenderPipelineVariant.OPAQUE_TEXTURED_BACKGROUND.colorTargetState())
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.withVertexShader("core/position_tex_color")
		.withFragmentShader(identifier("keyframe", "core/preview"))
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
		.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
		.withLocation(identifier("keyframe", "pipeline/preview"))
		.build()
}

internal fun GuiGraphicsExtractor.blitPreview(view: GpuTextureView, x0: Int, y0: Int, x1: Int, y1: Int, u0: Float, u1: Float, v0: Float, v1: Float) =
	innerBlit(PREVIEW_PIPELINE, view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x0, y0, x1, y1, u0, u1, v0, v1, -1)
//?} else {
/*internal fun GuiGraphicsExtractor.blitPreview(view: GpuTextureView, x0: Int, y0: Int, x1: Int, y1: Int, u0: Float, u1: Float, v0: Float, v1: Float) =
	innerBlit(GuiPipeline.OPAQUE_TEXTURED_BACKGROUND, view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x0, y0, x1, y1, u0, u1, v0, v1, -1)
*///?}
//?} else {
/*internal fun resizeRenderTargets(width: Int, height: Int) {
	val mc = Minecraft.getInstance()
	mc.mainRenderTarget.resize(width, height)
	mc.gameRenderer.resize(width, height)
}

internal fun Minecraft.resizeGui() {
	//? if >=1.21.11 {
	window.guiScale = window.calculateScale(options.guiScale().get(), isEnforceUnicode)
	//?} else
	//window.guiScale = window.calculateScale(options.guiScale().get(), isEnforceUnicode).toDouble()
	screen?.resize(window.guiScaledWidth, window.guiScaledHeight)
	mouseHandler.setIgnoreFirstMove()
}

internal fun LocalPlayer.sendOverlayMessage(message: Component) = displayClientMessage(message, true)
*///?}

internal fun LocalPlayer.sendOverlayMessage(message: String) = sendOverlayMessage(Component.literal(message))

//? if >=1.21.11 <26.1 {
/*internal fun GuiGraphicsExtractor.blitPreview(view: GpuTextureView, x0: Int, y0: Int, x1: Int, y1: Int, u0: Float, u1: Float, v0: Float, v1: Float) =
	innerBlit(GuiPipeline.OPAQUE_TEXTURED_BACKGROUND, view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x0, y0, x1, y1, u0, u1, v0, v1, -1)
*///?}

//? if <1.21.11 {
/*internal fun Screen.init(width: Int, height: Int) = init(Minecraft.getInstance(), width, height)

internal fun Screen.resize(width: Int, height: Int) = resize(Minecraft.getInstance(), width, height)

internal val SoundInstance.identifier get() = location
*///?}

internal fun videoOptionsScreen(parent: Screen): Screen = Minecraft.getInstance().let { VideoSettingsScreen(parent, it, it.options) }

internal var Minecraft.profilerChart: Boolean
	get() = debugOverlay.showProfilerChart()
	set(value) {
		if (value != profilerChart) debugOverlay.toggleProfilerChart()
	}

//? if <1.21.11 {
/*internal fun ClientPacketListener.hasClientLoaded(): Boolean = true

internal fun Window.handle(): Long = window

internal fun Minecraft.hasControlDown() = Screen.hasControlDown()

internal fun Minecraft.hasAltDown() = Screen.hasAltDown()

internal fun Minecraft.hasShiftDown() = Screen.hasShiftDown()

internal val Minecraft.debugEntries get() = DebugEntries

internal object DebugEntries {
	var isOverlayVisible: Boolean
		get() = Minecraft.getInstance().gui.debugOverlay.showDebugScreen()
		set(value) {
			if (value != isOverlayVisible) Minecraft.getInstance().gui.debugOverlay.toggleOverlay()
		}
}
*///?}

//? if <1.21.11 {
/*//? if <1.21.11
//internal fun RenderTarget.resize(width: Int, height: Int) = resize(width, height, Minecraft.ON_OSX)

internal var LocalPlayer.portalEffectIntensity: Float
	get() = spinningEffectIntensity
	set(value) {
		spinningEffectIntensity = value
	}

internal var LocalPlayer.oPortalEffectIntensity: Float
	get() = oSpinningEffectIntensity
	set(value) {
		oSpinningEffectIntensity = value
	}

internal var Inventory.selectedSlot: Int
	get() = selected
	set(value) {
		selected = value
	}

internal fun MobEffectInstance.tickClient() {
	this.tickDownDuration()
}

internal fun PoseStack.pushMatrix(): PoseStack = apply { pushPose() }

internal fun PoseStack.popMatrix() = popPose()

internal fun PoseStack.translate(x: Float, y: Float): PoseStack = apply { translate(x, y, 0f) }

internal fun PoseStack.scale(factor: Number): PoseStack = apply { scale(factor.toFloat(), factor.toFloat(), 1f) }

internal fun swapRedBlue(color: Int): Int =
	(color and 0xFF00FF00.toInt()) or ((color and 0xFF) shl 16) or ((color ushr 16) and 0xFF)

//? if >=1.21.11 {
internal fun NativeImage.setPixelABGR(x: Int, y: Int, abgr: Int) = setPixel(x, y, swapRedBlue(abgr))
//?} else {
/*internal fun NativeImage.getPixel(x: Int, y: Int): Int = getPixelRGBA(x, y)

internal fun NativeImage.setPixelABGR(x: Int, y: Int, abgr: Int) = setPixelRGBA(x, y, abgr)

internal fun NativeImage.setPixel(x: Int, y: Int, argb: Int) = setPixelRGBA(x, y, swapRedBlue(argb))
*///?}

internal fun GuiGraphicsExtractor.blitPreview(view: GpuTextureView, x0: Int, y0: Int, x1: Int, y1: Int, u0: Float, u1: Float, v0: Float, v1: Float) {
	flush()
	RenderSystem.setShaderTexture(0, view.texture.target.colorTextureId)
	//? if >=1.21.11 {
	RenderSystem.setShader(net.minecraft.client.renderer.CoreShaders.POSITION_TEX)
	//?} else
	//RenderSystem.setShader(GameRenderer::getPositionTexShader)
	val matrix = pose().last().pose()
	val vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX)
	vertices.addVertex(matrix, x0.toFloat(), y0.toFloat(), 0f).setUv(u0, v0)
	vertices.addVertex(matrix, x0.toFloat(), y1.toFloat(), 0f).setUv(u0, v1)
	vertices.addVertex(matrix, x1.toFloat(), y1.toFloat(), 0f).setUv(u1, v1)
	vertices.addVertex(matrix, x1.toFloat(), y0.toFloat(), 0f).setUv(u1, v0)
	BufferUploader.drawWithShader(vertices.buildOrThrow())
}

internal enum class TextureFormat { RGBA8 }

internal class GpuTexture(val target: RenderTarget) {
	val format get() = TextureFormat.RGBA8

	fun getWidth(mip: Int) = target.width

	fun getHeight(mip: Int) = target.height

	fun close() = target.destroyBuffers()

	companion object {
		const val USAGE_COPY_DST = 0
		const val USAGE_COPY_SRC = 0
		const val USAGE_TEXTURE_BINDING = 0
		const val USAGE_RENDER_ATTACHMENT = 0
	}
}

internal class GpuTextureView(val texture: GpuTexture) {
	fun close() {}
}

internal val RenderTarget.colorTexture get() = GpuTexture(this)

internal class GpuFence(private val sync: Long) {
	fun awaitCompletion(timeout: Long): Boolean =
		GL32.glClientWaitSync(sync, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, timeout).let { it == GL32.GL_ALREADY_SIGNALED || it == GL32.GL_CONDITION_SATISFIED }

	fun close() = GL32.glDeleteSync(sync)
}

internal class GpuBuffer(private val size: Int) {
	val id = GlStateManager._glGenBuffers()

	init {
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
		GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, size.toLong(), GL15.GL_STREAM_READ)
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
	}

	fun map(read: Boolean, write: Boolean): MappedView {
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
		val data = GL30.glMapBufferRange(GL21.GL_PIXEL_PACK_BUFFER, 0, size.toLong(), GL30.GL_MAP_READ_BIT)!!
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		return MappedView(id, data)
	}

	fun close() = GlStateManager._glDeleteBuffers(id)

	class MappedView(private val id: Int, private val data: ByteBuffer) : AutoCloseable {
		fun data() = data

		override fun close() {
			GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
			GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER)
			GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		}
	}

	companion object {
		const val USAGE_MAP_READ = 0
		const val USAGE_COPY_DST = 0
	}
}

internal object CommandEncoder {
	fun copyTextureToBuffer(texture: GpuTexture, buffer: GpuBuffer, offset: Int, callback: Runnable, mip: Int) {
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer.id)
		GlStateManager._bindTexture(texture.target.colorTextureId)
		GlStateManager._getTexImage(GL11.GL_TEXTURE_2D, mip, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, offset.toLong())
		GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		callback.run()
	}

	fun copyTextureToTexture(source: GpuTexture, destination: GpuTexture, mip: Int, x: Int, y: Int, sourceX: Int, sourceY: Int, width: Int, height: Int) {
		GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.target.frameBufferId)
		GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, destination.target.frameBufferId)
		GlStateManager._glBlitFrameBuffer(sourceX, sourceY, width, height, x, y, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST)
		GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, 0)
		Minecraft.getInstance().mainRenderTarget.bindWrite(false)
	}

	fun writeToTexture(texture: GpuTexture, image: NativeImage) {
		GlStateManager._bindTexture(texture.target.colorTextureId)
		image.upload(0, 0, 0, false)
	}

	fun presentTexture(view: GpuTextureView) = view.texture.target.blitToScreen(view.texture.target.width, view.texture.target.height)

	fun createFence() = GpuFence(GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0))

	fun submit() {}
}

internal object RenderSystem.getDevice() {
	val maxTextureSize: Int get() = RenderSystem.maxSupportedTextureSize()

	fun createCommandEncoder() = CommandEncoder

	fun createBuffer(label: () -> String, usage: Int, size: Int) = GpuBuffer(size)

	fun createTexture(label: () -> String, usage: Int, format: TextureFormat, width: Int, height: Int, depth: Int, mips: Int): GpuTexture =
		//? if >=1.21.11 {
		GpuTexture(TextureTarget(width, height, false).apply { setFilterMode(GL11.GL_LINEAR) }).also {
		//?} else
		//GpuTexture(TextureTarget(width, height, false, Minecraft.ON_OSX).apply { setFilterMode(GL11.GL_LINEAR) }).also {
			Minecraft.getInstance().mainRenderTarget.bindWrite(true)
		}

	fun createTextureView(texture: GpuTexture) = GpuTextureView(texture)
}
*///?}

//? if >=1.21.11 {
internal fun glTextureId(texture: GpuTexture): Int? = (texture as? GlTexture)?.glId()
//?} else
//internal fun glTextureId(texture: GpuTexture): Int? = texture.target.colorTextureId

//? if >=26.2 {
internal fun glBufferId(buffer: GpuBuffer): Int? = (buffer as? GlBuffer)?.handle()
//?} elif >=1.21.11 {
/*internal fun glBufferId(buffer: GpuBuffer): Int? = (buffer as? GlBuffer)?.handle
*///?} else
//internal fun glBufferId(buffer: GpuBuffer): Int? = buffer.id

internal fun supportsGl32() = true

internal fun backBufferProblem(width: Int, height: Int): String? = null

internal fun identifier(namespace: String, path: String): Identifier = Identifier.fromNamespaceAndPath(namespace, path)

internal fun pushServerPack(id: UUID, path: Path) = Minecraft.getInstance().downloadedPackSource.run {
	configureForLocalWorld()
	pushLocalPack(id, path)
}
//?} else {
/*import net.minecraft.text.LiteralText
import net.minecraft.network.chat.Component
import org.lwjgl.BufferUtils
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL21
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GL32
import org.lwjgl.opengl.GLContext
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.imageio.ImageIO

internal const val FENCE_NO_TIMEOUT = Long.MAX_VALUE

internal fun realNanos(): Long = System.nanoTime()

class DeltaTracker(private val partial: Float) {
	fun getGameTimeDeltaPartialTick(ignoreFrozen: Boolean): Float = partial

	fun getGameTimeDeltaTicks(): Float = partial
}

object SharedConstants {
	class Version(val protocolVersion: Int, val name: String)

	private val version = Version(47, "1.8.9")

	fun getCurrentVersion() = version
}

object TimeSource {
	fun interface NanoTimeSource {
		fun getAsLong(): Long
	}
}

object Util {
	enum class OS { WINDOWS, OSX, OTHER }

	private val FILE_NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")

	internal var source = TimeSource.NanoTimeSource { realNanos() }

	fun getNanos(): Long = source.getAsLong()

	fun getFilenameFormattedDateTime(): String = FILE_NAME.format(LocalDateTime.now())

	fun getPlatform(): OS {
		val name = System.getProperty("os.name").lowercase()
		return when {
			"win" in name -> OS.WINDOWS
			"mac" in name -> OS.OSX
			else -> OS.OTHER
		}
	}
}

object GameClock {
	private var source: TimeSource.NanoTimeSource? = null
	private var offset = 0L
	private var live = 0L

	internal fun set(next: TimeSource.NanoTimeSource) {
		source = next
		offset = live - next.getAsLong() / 1_000_000
	}

	@JvmStatic
	fun millis(real: Long): Long {
		live = source?.let { it.getAsLong() / 1_000_000 + offset } ?: real
		return live
	}
}

internal fun setTimeSource(source: TimeSource.NanoTimeSource) {
	Util.source = source
	GameClock.set(source)
}

internal fun maxTextureSize(): Int = Minecraft.getMaxTextureSize()

internal fun mouseSensitivity(): Float = Minecraft.getInstance().options.mouseSensitivity

internal fun currentWorldName(): String = Minecraft.getInstance().run { singleplayerServer?.worldName ?: currentServer?.name }.orEmpty()

internal object CursorLock {
	private var x = 0
	private var y = 0

	fun lock(u: Float, v: Float) {
		x = (u * Display.getWidth()).toInt()
		y = ((1f - v) * Display.getHeight()).toInt()
		Mouse.setGrabbed(true)
		motion { _, _ -> }
	}

	fun unlock() = Mouse.setGrabbed(false)

	fun motion(look: (Float, Float) -> Unit) {
		val dx = Mouse.getDX()
		val dy = Mouse.getDY()
		Mouse.setCursorPosition(x, y)
		look(dx.toFloat(), -dy.toFloat())
	}
}

internal fun Minecraft.execute(task: Runnable) {
	submit(task)
}

internal fun Minecraft.resizeGui() {
	val window = Window(this)
	screen?.resize(this, window.width, window.height)
}

internal val Minecraft.isWindowActive get() = Display.isActive()

internal fun Minecraft.hasControlDown() = Screen.hasControlDown()

internal fun Minecraft.hasAltDown() = Screen.isAltDown()

internal fun Minecraft.hasShiftDown() = Screen.hasShiftDown()

internal fun videoOptionsScreen(parent: Screen): Screen =
	ArgentumCompat.videoOptionsScreen(parent) ?: VideoOptionsScreen(parent, Minecraft.getInstance().options)

internal fun Gui.screen(): Screen? = Minecraft.getInstance().screen

internal fun Gui.overlay(): Any? = null

internal fun Gui.setScreen(screen: Screen?) = Minecraft.getInstance().setScreen(screen)

internal val Gui.hud: Gui get() = this

internal fun Gui.tick(paused: Boolean) = tick()

internal val Gui.isHidden: Boolean get() = Minecraft.getInstance().options.hideGui

internal fun Gui.toggle() {
	val options = Minecraft.getInstance().options
	options.hideGui = !options.hideGui
}

internal val Minecraft.debugEntries get() = DebugEntries

internal var Minecraft.profilerChart: Boolean
	get() = options.debugProfilerEnabled
	set(value) {
		options.debugProfilerEnabled = value
	}

internal object DebugEntries {
	var isOverlayVisible: Boolean
		get() = Minecraft.getInstance().options.debugEnabled
		set(value) {
			Minecraft.getInstance().options.debugEnabled = value
		}
}

internal typealias LevelLoadingScreen = ReceivingLevelScreen

internal object Component {
	fun literal(text: String): Component = LiteralText(text)
}

internal fun Minecraft.disconnect(next: Screen, keepResourcePacks: Boolean) {
	setWorld(null)
	setScreen(next)
}

internal fun LocalPlayer.clientSideCloseContainer() = closeMenu()

internal fun LocalPlayer.sendOverlayMessage(message: String) = Minecraft.getInstance().gui.setOverlayMessage(message, false)

internal fun GameRenderer.mainRenderTarget(): RenderTarget = Minecraft.getInstance().mainRenderTarget

internal fun resizeRenderTargets(width: Int, height: Int) {
	val mc = Minecraft.getInstance()
	mc.mainRenderTarget.resize(width, height)
	mc.gameRenderer.onResolutionChanged(width, height)
}

internal fun ResourceManager.open(id: Identifier): InputStream = getResource(id).asStream()

internal val Connection.isMemoryConnection: Boolean get() = isLocal

internal object FixedTickRate {
	fun runsNormally() = false

	fun nanosecondsPerTick() = 0L
}

internal fun ClientLevel.tickRateManager() = FixedTickRate

internal fun LevelRenderer.hasRenderedAllSections(): Boolean {
	ArgentumCompat.terrainComplete(this)?.let { return it }
	val renderer = this
	val dispatcher = renderer.chunkRenderDispatcher
	return renderer.dirtyChunks.isEmpty() &&
		dispatcher.pendingTasks.isEmpty() &&
		dispatcher.pendingUploads.isEmpty()
}

internal class FramebufferSize(private val width: Int, private val height: Int) {
	fun width() = width
	fun height() = height
}

internal object GameWindow {
	private val mc get() = Minecraft.getInstance()

	var width: Int
		get() = mc.width
		set(value) {
			mc.width = value
		}

	var height: Int
		get() = mc.height
		set(value) {
			mc.height = value
		}

	fun queryFramebufferSize() = FramebufferSize(Display.getWidth(), Display.getHeight())
}

internal val Minecraft.gameWindow get() = GameWindow

internal fun swapRedBlue(color: Int): Int =
	(color and 0xFF00FF00.toInt()) or ((color and 0xFF) shl 16) or ((color ushr 16) and 0xFF)

internal class NativeImage(val width: Int, val height: Int, clear: Boolean) : AutoCloseable {
	val pixelsRGBA = IntArray(width * height)

	fun getPixel(x: Int, y: Int): Int = swapRedBlue(pixelsRGBA[y * width + x])

	fun setPixel(x: Int, y: Int, argb: Int) {
		pixelsRGBA[y * width + x] = swapRedBlue(argb)
	}

	fun setPixelABGR(x: Int, y: Int, abgr: Int) {
		pixelsRGBA[y * width + x] = abgr
	}

	fun fillRect(x: Int, y: Int, fillWidth: Int, fillHeight: Int, abgr: Int) {
		for (row in y until y + fillHeight) pixelsRGBA.fill(abgr, row * width + x, row * width + x + fillWidth)
	}

	override fun close() {}

	companion object {
		fun read(stream: InputStream): NativeImage {
			val source = ImageIO.read(stream)
			val image = NativeImage(source.width, source.height, false)
			source.getRGB(0, 0, source.width, source.height, image.pixelsRGBA, 0, source.width)
			for (i in image.pixelsRGBA.indices) image.pixelsRGBA[i] = swapRedBlue(image.pixelsRGBA[i])
			return image
		}

		fun read(data: ByteArray): NativeImage = read(ByteArrayInputStream(data))
	}
}

internal fun DynamicTexture(image: NativeImage): DynamicTexture = DynamicTexture(image.width, image.height).also {
	for (i in image.pixelsRGBA.indices) it.pixels[i] = swapRedBlue(image.pixelsRGBA[i])
	it.upload()
}

internal enum class TextureFormat { RGBA8 }

internal class GpuTexture(
	val id: Int,
	private val width: Int,
	private val height: Int,
	val framebuffer: Int = -1,
	val u: Float = 1f,
	val v: Float = 1f,
) {
	val format get() = TextureFormat.RGBA8

	fun getWidth(mip: Int) = width

	fun getHeight(mip: Int) = height

	fun close() {
		if (framebuffer < 0) TextureUtil.deleteTextures(id)
	}

	companion object {
		const val USAGE_COPY_DST = 0
		const val USAGE_COPY_SRC = 0
		const val USAGE_TEXTURE_BINDING = 0
		const val USAGE_RENDER_ATTACHMENT = 0
	}
}

internal class GpuTextureView(val texture: GpuTexture) {
	fun close() {}
}

internal val RenderTarget.colorTexture
	get() = if (GLX.useFbo()) GpuTexture(colorTextureId, viewWidth, viewHeight, frameBufferId) else GpuTexture(-1, viewWidth, viewHeight)

private val gl32 by lazy { GLContext.getCapabilities().OpenGL32 }

private val npotTextures by lazy { GLContext.getCapabilities().let { it.OpenGL20 || it.GL_ARB_texture_non_power_of_two } }

internal fun supportsGl32() = gl32

internal fun backBufferProblem(width: Int, height: Int): String? {
	if (GLX.useFbo() || (width <= Display.getWidth() && height <= Display.getHeight())) return null
	return "with Use FBOs off, the export can't be larger than the window (${Display.getWidth()}x${Display.getHeight()}), got ${width}x$height"
}

internal class GpuFence(private val sync: Long) {
	fun awaitCompletion(timeout: Long): Boolean =
		sync == 0L || GL32.glClientWaitSync(sync, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, timeout).let { it == GL32.GL_ALREADY_SIGNALED || it == GL32.GL_CONDITION_SATISFIED }

	fun close() {
		if (sync != 0L) GL32.glDeleteSync(sync)
	}
}

internal class GpuBuffer(private val size: Int) {
	val id = if (gl32) GL15.glGenBuffers() else 0
	val memory: ByteBuffer? = if (id == 0) BufferUtils.createByteBuffer(size) else null

	init {
		if (id != 0) {
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
			GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, size.toLong(), GL15.GL_STREAM_READ)
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		}
	}

	fun map(read: Boolean, write: Boolean): MappedView {
		memory?.let { return MappedView(0, it.clear()) }
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
		val data = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY, size.toLong(), null)!!
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		return MappedView(id, data)
	}

	fun close() {
		if (id != 0) GL15.glDeleteBuffers(id)
	}

	class MappedView(private val id: Int, private val data: ByteBuffer) : AutoCloseable {
		fun data() = data

		override fun close() {
			if (id == 0) return
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, id)
			GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER)
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
		}
	}

	companion object {
		const val USAGE_MAP_READ = 0
		const val USAGE_COPY_DST = 0
	}
}

internal object CommandEncoder {
	private fun readFrom(source: GpuTexture, read: () -> Unit) {
		if (source.framebuffer < 0) return read()
		val previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING)
		GLX.bindFramebuffer(GLX.GL_FRAMEBUFFER, source.framebuffer)
		read()
		GLX.bindFramebuffer(GLX.GL_FRAMEBUFFER, previous)
	}

	fun copyTextureToBuffer(texture: GpuTexture, buffer: GpuBuffer, offset: Int, callback: Runnable, mip: Int) {
		val width = texture.getWidth(0)
		val height = texture.getHeight(0)
		readFrom(texture) {
			val memory = buffer.memory
			if (memory != null) {
				GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, memory.clear())
			} else {
				GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer.id)
				GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, offset.toLong())
				GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
			}
		}
		callback.run()
	}

	fun copyTextureToTexture(source: GpuTexture, destination: GpuTexture, mip: Int, x: Int, y: Int, sourceX: Int, sourceY: Int, width: Int, height: Int) {
		readFrom(source) {
			GlStateManager.bindTexture(destination.id)
			GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, mip, x, y, sourceX, sourceY, width, height)
		}
	}

	fun writeToTexture(texture: GpuTexture, image: NativeImage) {
		val pixels = ByteBuffer.allocateDirect(image.pixelsRGBA.size * Int.SIZE_BYTES).order(ByteOrder.nativeOrder())
		pixels.asIntBuffer().put(image.pixelsRGBA)
		GlStateManager.bindTexture(texture.id)
		GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, image.width, image.height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
	}

	fun presentTexture(view: GpuTextureView) {
		val texture = view.texture
		val width = Display.getWidth().toDouble()
		val height = Display.getHeight().toDouble()
		GlStateManager.colorMask(true, true, true, false)
		GlStateManager.disableDepthTest()
		GlStateManager.depthMask(false)
		GlStateManager.matrixMode(GL11.GL_PROJECTION)
		GlStateManager.loadIdentity()
		GlStateManager.ortho(0.0, width, height, 0.0, 1000.0, 3000.0)
		GlStateManager.matrixMode(GL11.GL_MODELVIEW)
		GlStateManager.loadIdentity()
		GlStateManager.translatef(0f, 0f, -2000f)
		GlStateManager.viewport(0, 0, Display.getWidth(), Display.getHeight())
		GlStateManager.enableTexture()
		GlStateManager.disableLighting()
		GlStateManager.disableAlphaTest()
		GlStateManager.disableBlend()
		GlStateManager.enableColorMaterial()
		GlStateManager.color4f(1f, 1f, 1f, 1f)
		GlStateManager.bindTexture(texture.id)
		val u = texture.u.toDouble()
		val v = texture.v.toDouble()
		val tesselator = Tesselator.getInstance()
		val buffer = tesselator.buffer
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
		buffer.vertex(0.0, height, 0.0).texture(0.0, 0.0).color(255, 255, 255, 255).nextVertex()
		buffer.vertex(width, height, 0.0).texture(u, 0.0).color(255, 255, 255, 255).nextVertex()
		buffer.vertex(width, 0.0, 0.0).texture(u, v).color(255, 255, 255, 255).nextVertex()
		buffer.vertex(0.0, 0.0, 0.0).texture(0.0, v).color(255, 255, 255, 255).nextVertex()
		tesselator.end()
		GlStateManager.bindTexture(0)
		GlStateManager.depthMask(true)
		GlStateManager.colorMask(true, true, true, true)
	}

	fun createFence() = GpuFence(if (gl32) GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0) else 0L)

	fun submit() {}
}

internal object RenderSystem.getDevice() {
	fun createCommandEncoder() = CommandEncoder

	fun createBuffer(label: () -> String, usage: Int, size: Int) = GpuBuffer(size)

	fun createTexture(label: () -> String, usage: Int, format: TextureFormat, width: Int, height: Int, depth: Int, mips: Int): GpuTexture {
		val storedWidth = if (npotTextures) width else powerOfTwo(width)
		val storedHeight = if (npotTextures) height else powerOfTwo(height)
		val id = TextureUtil.genTextures()
		GlStateManager.bindTexture(id)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP)
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, storedWidth, storedHeight, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null as ByteBuffer?)
		return GpuTexture(id, width, height, u = width.toFloat() / storedWidth, v = height.toFloat() / storedHeight)
	}

	private fun powerOfTwo(size: Int) = if (size <= 1) 1 else Integer.highestOneBit(size - 1) shl 1

	fun createTextureView(texture: GpuTexture) = GpuTextureView(texture)
}

internal fun glTextureId(texture: GpuTexture): Int? = texture.id.takeIf { it >= 0 }

internal fun glBufferId(buffer: GpuBuffer): Int? = buffer.id.takeIf { it != 0 }

internal fun identifier(namespace: String, path: String): Identifier = Identifier(namespace, path)

object ArgentumCompat {
	private val loaded = FabricLoader.getInstance().isModLoaded("argentum")

	private var ownFontBatching: Boolean? = null

	@JvmStatic
	fun keepMainFramebuffer() {
		linked { (Minecraft.getInstance() as MinecraftExtension).`argentum$requestFramebuffer`() }
	}

	fun terrainComplete(renderer: LevelRenderer): Boolean? =
		linked { runCatching { worldRenderer(renderer).isTerrainRenderComplete }.getOrNull() }

	@JvmStatic
	fun finishCulling(renderer: LevelRenderer) {
		linked { worldRenderer(renderer).renderSectionManager?.finishAllGraphUpdates() }
	}

	fun forceUnbatchedFont(force: Boolean) {
		linked {
			val config = Argentum.CONFIG ?: return
			if (force) {
				if (ownFontBatching == null) ownFontBatching = config.fontBatching
				config.fontBatching = false
			} else {
				ownFontBatching?.let { config.fontBatching = it }
				ownFontBatching = null
			}
		}
	}

	fun videoOptionsScreen(parent: Screen): Screen? = linked { dev.rdh.argentum.impl.gui.VideoOptionsScreen(parent) }

	private fun worldRenderer(renderer: LevelRenderer) = (renderer as WorldRendererExtension).`argentum$getWorldRenderer`()

	private inline fun <T> linked(call: () -> T): T? {
		if (!loaded) return null
		return try {
			call()
		} catch (_: LinkageError) {
			null
		}
	}
}

internal fun pushServerPack(id: UUID, path: Path) {
	Minecraft.getInstance().resourcePacks.applyServerPack(path.toFile())
}
*///?}
