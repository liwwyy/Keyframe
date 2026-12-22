package org.polyfrost.keyframe.editor

import kotlin.math.cos
import kotlin.math.sin

internal const val DEFAULT_FOV = 70f
internal const val MIN_FOV = 5f
internal const val MAX_FOV = 150f
private const val DEGREES_TO_RADIANS = (Math.PI / 180.0).toFloat()

data class CameraPose(
	val x: Double,
	val y: Double,
	val z: Double,
	val yaw: Float,
	val pitch: Float,
	val roll: Float = 0f,
	val fov: Float = DEFAULT_FOV,
) {
	fun listenerOrientation(): FloatArray {
		val yawRad = yaw * DEGREES_TO_RADIANS
		val pitchRad = pitch * DEGREES_TO_RADIANS
		val rollRad = roll * DEGREES_TO_RADIANS
		return floatArrayOf(
			-sin(yawRad) * cos(pitchRad),
			-sin(pitchRad),
			cos(yawRad) * cos(pitchRad),
			-sin(yawRad) * sin(pitchRad) * cos(rollRad) - cos(yawRad) * sin(rollRad),
			cos(pitchRad) * cos(rollRad),
			cos(yawRad) * sin(pitchRad) * cos(rollRad) - sin(yawRad) * sin(rollRad),
		)
	}
}

data class CameraKey(val tick: Int, val pose: CameraPose, val player: Boolean = false, val ease: KeyEase = KeyEase.AUTO)

enum class KeyEase(val label: String) {
	AUTO("Linear"),
	IN("Ease in"),
	OUT("Ease out"),
	IN_OUT("Ease in/out"),
	HOLD("Cut");

	fun apply(t: Double): Double = when (this) {
		AUTO -> t
		IN -> t * t * t
		OUT -> 1 - (1 - t) * (1 - t) * (1 - t)
		IN_OUT -> if (t < 0.5) 4 * t * t * t else 1 - 4 * (1 - t) * (1 - t) * (1 - t)
		HOLD -> 0.0
	}
}

enum class CameraEase(val label: String) {
	SMOOTH("Smooth"),
	MOMENTUM("Momentum"),
	LINEAR("Linear"),
}

internal fun withKey(keys: List<CameraKey>, key: CameraKey): List<CameraKey> = (keys.filter { it.tick != key.tick } + key).sortedBy { it.tick }

internal fun cameraPose(keys: List<CameraKey>, ease: CameraEase, time: Double, view: CameraPose? = null): CameraPose? {
	if (keys.isEmpty()) return null
	fun glides(key: CameraKey) = view != null && key.ease != KeyEase.AUTO && key.ease != KeyEase.HOLD
	var at = maxOf(keys.indexOfLast { it.tick <= time }, 0)
	if (keys[at].player) {
		val next = keys.getOrNull(at + 1)
		if (time < keys[at].tick || next == null || next.player || !glides(keys[at])) return null
		at++
	}
	var start = keys.subList(0, at).indexOfLast { it.player } + 1
	var end = keys.subList(at, keys.size).indexOfFirst { it.player }.let { if (it < 0) keys.size else at + it }
	if (start > 0 && glides(keys[start - 1])) start--
	if (end < keys.size && glides(keys[end - 1])) end++
	val path = keys.subList(start, end).map { if (it.player) it.copy(pose = view!!) else it }
	return pathPose(path, ease, time)
}

private fun pathPose(keys: List<CameraKey>, ease: CameraEase, time: Double): CameraPose {
	val first = keys.first()
	val last = keys.last()
	if (time <= first.tick) return first.pose
	if (time >= last.tick) return last.pose
	val next = keys.indexOfFirst { it.tick > time }
	val index = next - 1
	val from = keys[index]
	val to = keys[next]
	val t = from.ease.apply((time - from.tick) / (to.tick - from.tick))
	return when (ease) {
		CameraEase.LINEAR -> CameraPose(
			lerp(from.pose.x, to.pose.x, t),
			lerp(from.pose.y, to.pose.y, t),
			lerp(from.pose.z, to.pose.z, t),
			lerp(from.pose.yaw.toDouble(), from.pose.yaw + wrapAngle(to.pose.yaw - from.pose.yaw).toDouble(), t).toFloat(),
			lerp(from.pose.pitch.toDouble(), to.pose.pitch.toDouble(), t).toFloat(),
			lerp(from.pose.roll.toDouble(), to.pose.roll.toDouble(), t).toFloat(),
			lerp(from.pose.fov.toDouble(), to.pose.fov.toDouble(), t).toFloat(),
		)
		CameraEase.SMOOTH -> smooth(keys, index, t, false)
		CameraEase.MOMENTUM -> smooth(keys, index, t, true)
	}
}

private fun smooth(keys: List<CameraKey>, index: Int, t: Double, keepSpeed: Boolean): CameraPose {
	val ticks = DoubleArray(keys.size) { keys[it].tick.toDouble() }
	val yaws = DoubleArray(keys.size)
	yaws[0] = keys[0].pose.yaw.toDouble()
	for (i in 1 until keys.size) yaws[i] = yaws[i - 1] + wrapAngle(keys[i].pose.yaw - keys[i - 1].pose.yaw)
	fun channel(value: (Int) -> Double): Double {
		val span = ticks[index + 1] - ticks[index]
		fun tangent(i: Int): Double {
			val ends = i == 0 || i == keys.lastIndex
			if (ends && !keepSpeed) return 0.0
			val a = if (i == 0) 0 else i - 1
			val b = if (i == keys.lastIndex) i else i + 1
			return (value(b) - value(a)) / (ticks[b] - ticks[a]) * span
		}
		val t2 = t * t
		val t3 = t2 * t
		return (2 * t3 - 3 * t2 + 1) * value(index) + (t3 - 2 * t2 + t) * tangent(index) +
			(-2 * t3 + 3 * t2) * value(index + 1) + (t3 - t2) * tangent(index + 1)
	}
	return CameraPose(
		channel { keys[it].pose.x },
		channel { keys[it].pose.y },
		channel { keys[it].pose.z },
		channel { yaws[it] }.toFloat(),
		channel { keys[it].pose.pitch.toDouble() }.toFloat(),
		channel { keys[it].pose.roll.toDouble() }.toFloat(),
		Math.clamp(channel { keys[it].pose.fov.toDouble() }, MIN_FOV.toDouble(), MAX_FOV.toDouble()).toFloat(),
	)
}

private fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

private fun wrapAngle(degrees: Float): Float = ((degrees % 360f + 540f) % 360f) - 180f
