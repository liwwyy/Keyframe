package org.polyfrost.keyframe.playback

import org.polyfrost.keyframe.KeyframeConfig
import org.polyfrost.keyframe.compat.CursorLock
import org.polyfrost.keyframe.compat.mouseSensitivity
import org.polyfrost.keyframe.compat.realNanos
import org.polyfrost.keyframe.editor.CameraEase
import org.polyfrost.keyframe.editor.CameraKey
import org.polyfrost.keyframe.editor.CameraPose
import org.polyfrost.keyframe.editor.MAX_FOV
import org.polyfrost.keyframe.editor.MIN_FOV
import org.polyfrost.keyframe.editor.cameraPose
import org.polyfrost.keyframe.export.PreviewTexture
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import net.minecraft.client.Minecraft
import net.minecraft.world.phys.AABB
//? if >1.8.9 {
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
//?}

private const val SPECTATOR_FLYING_SPEED = 0.05
private const val FLYING_SPEED_STEP = 0.005
private const val MAX_FLYING_SPEED = 0.2
private const val INPUT_SCALE = 0.98
private const val VERTICAL_IMPULSE = 3.0
private const val BOOST = 2.0
private const val MAX_FRAME_SECONDS = 0.1
private const val TILT_DEGREES_PER_SECOND = 45.0
private const val ZOOM_DEGREES_PER_SECOND = 30.0
private const val TICKS_PER_SECOND = 20.0
private const val HORIZONTAL_DRAG = 0.91
private const val VERTICAL_DRAG = 0.6
private const val STILL = 1e-3
private const val CAMERA_RADIUS = 0.1

internal fun lookDegreesPerPixel(sensitivity: Float): Float {
	val scale = sensitivity * 0.6f + 0.2f
	return scale * scale * scale * 8f * 0.15f
}

enum class FlyInput { FORWARD, BACK, LEFT, RIGHT, UP, DOWN, BOOST, TILT_LEFT, TILT_RIGHT, ZOOM_IN, ZOOM_OUT }

object FreeCamera {
	private var keys: List<CameraKey> = emptyList()
	private var ease = CameraEase.SMOOTH
	private var lastFrame = 0L
	private var startFov = 70f
	private var vx = 0.0
	private var vy = 0.0
	private var vz = 0.0

	var fly: CameraPose? = null
		private set
	var steering = false
		private set
	private var flyingSpeed = SPECTATOR_FLYING_SPEED
	val speed: Double
		get() = flyingSpeed * INPUT_SCALE / (1 - HORIZONTAL_DRAG) * TICKS_PER_SECOND
	private val verticalSpeed: Double
		get() = flyingSpeed * VERTICAL_IMPULSE / (1 - VERTICAL_DRAG) * TICKS_PER_SECOND
	val held = HashSet<FlyInput>()

	var seen: CameraPose? = null
		private set
	var current: CameraPose? = null
		private set

	val engaged: Boolean
		get() = current != null || Keyframe.active && fly != null

	fun load(keys: List<CameraKey>, ease: CameraEase) {
		this.keys = keys
		this.ease = ease
	}

	fun startFlying(from: CameraPose?) {
		val pose = from ?: seen ?: return
		fly = pose
		startFov = pose.fov
		vx = 0.0
		vy = 0.0
		vz = 0.0
		grabMouse()
	}

	fun grabMouse() {
		if (fly == null || steering) return
		val spot = PreviewTexture.bounds?.center
		CursorLock.lock(spot?.x ?: 0.5f, spot?.y ?: 0.5f)
		lastFrame = 0L
		steering = true
	}

	fun releaseMouse() {
		if (steering) CursorLock.unlock()
		steering = false
		held.clear()
	}

	fun resetLens() {
		fly = fly?.copy(roll = 0f, fov = startFov)
	}

	fun stopFlying() {
		releaseMouse()
		fly = null
	}

	fun look(dx: Float, dy: Float) {
		val pose = fly ?: return
		val degreesPerPixel = lookDegreesPerPixel(mouseSensitivity())
		fly = pose.copy(
			yaw = pose.yaw + dx * degreesPerPixel,
			pitch = Math.clamp(pose.pitch + dy * degreesPerPixel, -90f, 90f),
		)
	}

	fun zoom(steps: Float) {
		val pose = fly ?: return
		fly = pose.copy(fov = Math.clamp(pose.fov + steps * 2f, MIN_FOV, MAX_FOV))
	}

	fun roll(degrees: Float) {
		val pose = fly ?: return
		fly = pose.copy(roll = pose.roll + degrees)
	}

	fun changeSpeed(steps: Float) {
		flyingSpeed = Math.clamp(flyingSpeed + steps * FLYING_SPEED_STEP, 0.0, MAX_FLYING_SPEED)
	}

	fun reset() {
		keys = emptyList()
		releaseMouse()
		seen = null
		current = null
	}

	fun frame(time: Double, view: CameraPose?): CameraPose? {
		if (steering) CursorLock.motion(::look)
		val pose = fly?.let(::move) ?: cameraPose(keys, ease, time, view)
		current = pose.takeIf { Keyframe.active }
		return current
	}

	fun saw(pose: CameraPose) {
		seen = pose
	}

	private fun move(pose: CameraPose): CameraPose {
		val now = realNanos()
		val seconds = if (lastFrame == 0L) 0.0 else minOf((now - lastFrame) / 1e9, MAX_FRAME_SECONDS)
		lastFrame = now
		val still = abs(vx) < STILL && abs(vy) < STILL && abs(vz) < STILL
		if (seconds <= 0.0 || held.isEmpty() && still) return pose
		val boost = if (FlyInput.BOOST in held) BOOST else 1.0
		fun axis(plus: FlyInput, minus: FlyInput) = (if (plus in held) 1.0 else 0.0) - (if (minus in held) 1.0 else 0.0)
		val forward = axis(FlyInput.FORWARD, FlyInput.BACK)
		val right = axis(FlyInput.RIGHT, FlyInput.LEFT)
		val target = speed * boost / maxOf(hypot(forward, right), 1.0)
		val yaw = Math.toRadians(pose.yaw.toDouble())
		val dx = glide(vx, (-sin(yaw) * forward - cos(yaw) * right) * target, HORIZONTAL_DRAG, seconds).also { vx = it.first }.second
		val dy = glide(vy, axis(FlyInput.UP, FlyInput.DOWN) * verticalSpeed, VERTICAL_DRAG, seconds).also { vy = it.first }.second
		val dz = glide(vz, (cos(yaw) * forward - sin(yaw) * right) * target, HORIZONTAL_DRAG, seconds).also { vz = it.first }.second
		val (mx, my, mz) = if (KeyframeConfig.freeCameraCollision) collide(pose, dx, dy, dz) else Triple(dx, dy, dz)
		if (mx != dx) vx = 0.0
		if (my != dy) vy = 0.0
		if (mz != dz) vz = 0.0
		return pose.copy(
			x = pose.x + mx,
			y = pose.y + my,
			z = pose.z + mz,
			roll = (pose.roll + axis(FlyInput.TILT_RIGHT, FlyInput.TILT_LEFT) * TILT_DEGREES_PER_SECOND * seconds * boost).toFloat(),
			fov = Math.clamp(pose.fov + axis(FlyInput.ZOOM_OUT, FlyInput.ZOOM_IN) * ZOOM_DEGREES_PER_SECOND * seconds * boost, MIN_FOV.toDouble(), MAX_FOV.toDouble()).toFloat(),
		).also { fly = it }
	}

	private fun glide(velocity: Double, goal: Double, drag: Double, seconds: Double): Pair<Double, Double> {
		val rate = -ln(drag) * TICKS_PER_SECOND
		val fade = exp(-rate * seconds)
		return goal + (velocity - goal) * fade to goal * seconds + (velocity - goal) * (1 - fade) / rate
	}
}

private fun collide(pose: CameraPose, dx: Double, dy: Double, dz: Double): Triple<Double, Double, Double> {
	val level = Minecraft.getInstance().level ?: return Triple(dx, dy, dz)
	val box = AABB(pose.x - CAMERA_RADIUS, pose.y - CAMERA_RADIUS, pose.z - CAMERA_RADIUS, pose.x + CAMERA_RADIUS, pose.y + CAMERA_RADIUS, pose.z + CAMERA_RADIUS)
	//? if >=26.2 {
	val moved = Entity.collideBoundingBox(CollisionContext.empty(), Vec3(dx, dy, dz), box, level, emptyList())
	return Triple(moved.x, moved.y, moved.z)
	//?} elif >1.8.9 {
	/*val moved = Entity.collideBoundingBox(null, Vec3(dx, dy, dz), box, level, emptyList())
	return Triple(moved.x, moved.y, moved.z)
	*///?} else {
	/*val shapes = level.getBlockCollisions(box.expanded(dx, dy, dz))
	var swept = box
	val my = shapes.fold(dy) { y, shape -> shape.intersectY(swept, y) }.also { swept = swept.moved(0.0, it, 0.0) }
	val mx = shapes.fold(dx) { x, shape -> shape.intersectX(swept, x) }.also { swept = swept.moved(it, 0.0, 0.0) }
	val mz = shapes.fold(dz) { z, shape -> shape.intersectZ(swept, z) }
	return Triple(mx, my, mz)
	*///?}
}
