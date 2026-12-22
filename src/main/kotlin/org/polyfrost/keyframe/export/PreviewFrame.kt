package org.polyfrost.keyframe.export

import net.minecraft.client.Minecraft
//? if >1.8.9 {
import net.minecraft.client.gui.GuiGraphicsExtractor
import org.polyfrost.keyframe.compat.blitPreview
//? if >=1.21.1 <1.21.11 {
/*import org.polyfrost.keyframe.compat.popMatrix
import org.polyfrost.keyframe.compat.pushMatrix
import org.polyfrost.keyframe.compat.scale
import org.polyfrost.keyframe.compat.translate
*///?}
import org.polyfrost.keyframe.editor.Editor
import org.polyfrost.keyframe.editor.hudArea
import org.polyfrost.keyframe.playback.Keyframe
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.HudViewport
import kotlin.math.ceil

private const val BLACK = 0xFF000000.toInt()

object PreviewFrame {
	var fitX = 0f
		private set

	var fitScale = 0f
		private set

	private var windowGuiWidth = 0
	private var windowGuiHeight = 0

	fun draw(graphics: GuiGraphicsExtractor) {
		val area = PreviewTexture.bounds ?: return
		if (!Keyframe.previewing && !Editor.frozen) return
		val view = PreviewTexture.target() ?: return
		val mc = Minecraft.getInstance()
		val window = mc.window
		val left = (area.left * window.width).toInt()
		val top = (area.top * window.height).toInt()
		val right = (area.right * window.width).toInt()
		val bottom = (area.bottom * window.height).toInt()
		graphics.pose().pushMatrix().scale(1f / window.guiScale)
		graphics.fill(left, top, right, bottom, BLACK)
		if (PreviewTexture.filled) graphics.blitPreview(view, left, top, right, bottom, PreviewTexture.crop.u0, PreviewTexture.crop.u1, 1f, 0f)
		graphics.pose().popMatrix()
	}

	@JvmOverloads
	fun fitGui(graphics: GuiGraphicsExtractor, screenScale: Int? = null, extract: Runnable) {
		if (!Keyframe.previewing || Editor.away || PreviewTexture.bounds == null) {
			HudManager.viewport = null
			return extract.run()
		}
		val mc = Minecraft.getInstance()
		val window = mc.window
		val guiWidth = window.guiScaledWidth
		val guiHeight = window.guiScaledHeight
		val area = hudArea(guiWidth, guiHeight, PreviewTexture.crop, exportGuiHeight(screenScale ?: mc.options.guiScale().get()))
		val pixels = window.guiScale.toFloat()
		if (screenScale == null) HudManager.viewport = HudViewport(area.x * pixels, 0f, area.width.toFloat(), area.height.toFloat(), area.scale * pixels)
		graphics.pose().pushMatrix().translate(area.x, 0f).scale(area.scale)
		window.guiScaledWidth = area.width
		window.guiScaledHeight = area.height
		fitX = area.x
		fitScale = area.scale
		windowGuiWidth = guiWidth
		windowGuiHeight = guiHeight
		try {
			extract.run()
		} finally {
			fitScale = 0f
			window.guiScaledWidth = guiWidth
			window.guiScaledHeight = guiHeight
			graphics.pose().popMatrix()
		}
	}

	fun unfitted(draw: Runnable) {
		if (fitScale == 0f) return draw.run()
		val window = Minecraft.getInstance().window
		val fitWidth = window.guiScaledWidth
		val fitHeight = window.guiScaledHeight
		window.guiScaledWidth = windowGuiWidth
		window.guiScaledHeight = windowGuiHeight
		try {
			draw.run()
		} finally {
			window.guiScaledWidth = fitWidth
			window.guiScaledHeight = fitHeight
		}
	}

	private fun exportGuiHeight(guiScale: Int): Int {
		val mc = Minecraft.getInstance()
		val window = mc.window
		val width = window.width
		val height = window.height
		window.width = Editor.exportWidth
		window.height = Editor.exportHeight
		val scale = window.calculateScale(guiScale, mc.isEnforceUnicode)
		window.width = width
		window.height = height
		return ceil(Editor.exportHeight.toDouble() / scale).toInt()
	}
}
//?} else {
/*import net.minecraft.client.gui.GuiElement
import net.minecraft.client.render.Window
import com.mojang.blaze3d.platform.GlStateManager
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import org.polyfrost.keyframe.editor.Editor
import org.polyfrost.keyframe.editor.hudArea
import org.polyfrost.keyframe.playback.Keyframe
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.HudViewport
import kotlin.math.ceil

private const val BLACK = 0xFF000000.toInt()
private const val MIN_GUI_WIDTH = 320
private const val MIN_GUI_HEIGHT = 240

object PreviewFrame {
	@JvmStatic
	var guiWidth = 0
		private set

	@JvmStatic
	var guiHeight = 0
		private set

	@JvmStatic
	var guiScale = 0
		private set

	private var viewportX = 0
	private var viewportWidth = 0
	private var viewportHeight = 0

	@JvmStatic
	fun viewport(x: Int, y: Int, width: Int, height: Int) {
		val mc = Minecraft.getInstance()
		val sx = viewportWidth.toDouble() / mc.width
		val sy = viewportHeight.toDouble() / mc.height
		GlStateManager.viewport(viewportX + (x * sx).toInt(), (y * sy).toInt(), (width * sx).toInt(), (height * sy).toInt())
	}

	fun draw() {
		val area = PreviewTexture.bounds ?: return
		if (!Keyframe.previewing && !Editor.frozen) return
		val view = PreviewTexture.target() ?: return
		val mc = Minecraft.getInstance()
		val left = (area.left * mc.width).toDouble()
		val top = (area.top * mc.height).toDouble()
		val right = (area.right * mc.width).toDouble()
		val bottom = (area.bottom * mc.height).toDouble()
		val scale = 1f / Window(mc).scale
		GlStateManager.pushMatrix()
		GlStateManager.scalef(scale, scale, 1f)
		GuiElement.fill(left.toInt(), top.toInt(), right.toInt(), bottom.toInt(), BLACK)
		if (!PreviewTexture.filled) return GlStateManager.popMatrix()
		GlStateManager.enableTexture()
		GlStateManager.disableAlphaTest()
		GlStateManager.color4f(1f, 1f, 1f, 1f)
		val texture = view.texture
		GlStateManager.bindTexture(texture.id)
		val u0 = PreviewTexture.crop.u0.toDouble() * texture.u
		val u1 = PreviewTexture.crop.u1.toDouble() * texture.u
		val v = texture.v.toDouble()
		val tesselator = Tesselator.getInstance()
		val buffer = tesselator.buffer
		buffer.begin(7, DefaultVertexFormat.POSITION_TEX)
		buffer.vertex(left, top, 0.0).texture(u0, v).nextVertex()
		buffer.vertex(left, bottom, 0.0).texture(u0, 0.0).nextVertex()
		buffer.vertex(right, bottom, 0.0).texture(u1, 0.0).nextVertex()
		buffer.vertex(right, top, 0.0).texture(u1, v).nextVertex()
		tesselator.end()
		GlStateManager.enableAlphaTest()
		GlStateManager.popMatrix()
	}

	@JvmStatic
	@JvmOverloads
	fun fitGui(screenScale: Int? = null, draw: Runnable) {
		if (!Keyframe.previewing || Editor.away || PreviewTexture.bounds == null) {
			HudManager.viewport = null
			return draw.run()
		}
		val mc = Minecraft.getInstance()
		val window = Window(mc)
		val area = hudArea(window.width, window.height, PreviewTexture.crop, exportGuiHeight(screenScale ?: mc.options.guiScale))
		val pixels = window.scale * area.scale
		if (screenScale == null) HudManager.viewport = HudViewport(area.x * window.scale, 0f, area.width.toFloat(), area.height.toFloat(), pixels)
		viewportX = (area.x * window.scale).toInt()
		viewportWidth = (area.width * pixels).toInt()
		viewportHeight = mc.height
		GlStateManager.viewport(viewportX, 0, viewportWidth, viewportHeight)
		guiWidth = area.width
		guiHeight = area.height
		guiScale = window.scale
		val displayWidth = mc.width
		val displayHeight = mc.height
		mc.width = area.width * window.scale
		mc.height = area.height * window.scale
		try {
			mc.gameRenderer.setupGuiState()
			draw.run()
		} finally {
			guiWidth = 0
			guiHeight = 0
			guiScale = 0
			mc.width = displayWidth
			mc.height = displayHeight
			GlStateManager.viewport(0, 0, mc.width, mc.height)
			mc.gameRenderer.setupGuiState()
		}
	}

	private fun exportGuiHeight(guiScale: Int): Int {
		val mc = Minecraft.getInstance()
		val limit = guiScale.takeIf { it != 0 } ?: 1000
		var scale = 1
		while (scale < limit && Editor.exportWidth / (scale + 1) >= MIN_GUI_WIDTH && Editor.exportHeight / (scale + 1) >= MIN_GUI_HEIGHT) scale++
		if (mc.isUnicode && scale % 2 != 0 && scale != 1) scale--
		return ceil(Editor.exportHeight.toDouble() / scale).toInt()
	}
}
*///?}
