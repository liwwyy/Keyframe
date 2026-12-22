package org.polyfrost.keyframe.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraPathTest {
	private fun key(tick: Int, x: Double, yaw: Float = 0f) = CameraKey(tick, CameraPose(x, 64.0, 0.0, yaw, 0f))

	@Test
	fun noKeysMeansNoPath() {
		assertNull(cameraPose(emptyList(), CameraEase.SMOOTH, 5.0))
	}

	@Test
	fun holdsBeforeFirstAndAfterLast() {
		val keys = listOf(key(10, 0.0), key(20, 10.0))
		assertEquals(0.0, cameraPose(keys, CameraEase.SMOOTH, 0.0)!!.x)
		assertEquals(10.0, cameraPose(keys, CameraEase.SMOOTH, 30.0)!!.x)
	}

	@Test
	fun passesThroughEveryKey() {
		val keys = listOf(key(0, 0.0), key(10, 5.0), key(40, -3.0))
		for (ease in CameraEase.entries) keys.forEach { assertEquals(it.pose.x, cameraPose(keys, ease, it.tick.toDouble())!!.x, 1e-9) }
	}

	@Test
	fun linearIsHalfwayAtMidpoint() {
		assertEquals(5.0, cameraPose(listOf(key(0, 0.0), key(10, 10.0)), CameraEase.LINEAR, 5.0)!!.x, 1e-9)
	}

	@Test
	fun smoothEasesBetweenTwoKeys() {
		val keys = listOf(key(0, 0.0), key(10, 10.0))
		assertEquals(5.0, cameraPose(keys, CameraEase.SMOOTH, 5.0)!!.x, 1e-9)
		assertEquals(0.28, cameraPose(keys, CameraEase.SMOOTH, 1.0)!!.x, 1e-9)
	}

	@Test
	fun momentumKeepsSpeedAtTheEnds() {
		assertEquals(1.0, cameraPose(listOf(key(0, 0.0), key(10, 10.0)), CameraEase.MOMENTUM, 1.0)!!.x, 1e-9)
		val keys = listOf(key(0, 0.0), key(10, 10.0), key(20, 30.0))
		val speed = { time: Double -> (cameraPose(keys, CameraEase.MOMENTUM, time + 1e-4)!!.x - cameraPose(keys, CameraEase.MOMENTUM, time)!!.x) / 1e-4 }
		assertEquals(1.0, speed(0.0), 1e-3)
		assertEquals(2.0, speed(20.0 - 1e-4), 1e-3)
	}

	@Test
	fun keyEaseShapesTheSegmentAfterIt() {
		fun at(ease: KeyEase, time: Double) = cameraPose(listOf(key(0, 0.0).copy(ease = ease), key(10, 10.0)), CameraEase.LINEAR, time)!!.x
		assertEquals(0.0, at(KeyEase.HOLD, 9.9))
		assertEquals(10.0, at(KeyEase.HOLD, 10.0))
		assertEquals(1.25, at(KeyEase.IN, 5.0), 1e-9)
		assertEquals(8.75, at(KeyEase.OUT, 5.0), 1e-9)
		assertEquals(5.0, at(KeyEase.IN_OUT, 5.0), 1e-9)
		assertEquals(5.0, at(KeyEase.AUTO, 5.0), 1e-9)
	}

	@Test
	fun yawTakesTheShortWayRound() {
		val keys = listOf(key(0, 0.0, 170f), key(10, 0.0, -170f))
		assertEquals(180f, cameraPose(keys, CameraEase.LINEAR, 5.0)!!.yaw, 1e-4f)
		assertEquals(180f, cameraPose(keys, CameraEase.SMOOTH, 5.0)!!.yaw, 1e-4f)
	}

	@Test
	fun withKeyReplacesSameTickAndSorts() {
		val keys = withKey(listOf(key(20, 1.0), key(5, 2.0)), key(20, 9.0))
		assertEquals(listOf(5, 20), keys.map { it.tick })
		assertEquals(9.0, keys.last().pose.x)
	}

	@Test
	fun playerKeyCutsToPlayerViewUntilNextKey() {
		val keys = listOf(key(0, 0.0), key(10, 10.0), key(20, 0.0).copy(player = true), key(30, 30.0), key(40, 40.0))
		assertEquals(10.0, cameraPose(keys, CameraEase.SMOOTH, 15.0)!!.x)
		assertNull(cameraPose(keys, CameraEase.SMOOTH, 20.0))
		assertNull(cameraPose(keys, CameraEase.SMOOTH, 29.0))
		assertEquals(35.0, cameraPose(keys, CameraEase.LINEAR, 35.0)!!.x, 1e-9)
		assertNull(cameraPose(listOf(key(5, 0.0).copy(player = true), key(10, 10.0)), CameraEase.SMOOTH, 0.0))
	}

	@Test
	fun easedKeysGlideToAndFromPlayerView() {
		val view = CameraPose(100.0, 64.0, 0.0, 0f, 0f)
		val player = key(10, 0.0).copy(player = true)
		val into = listOf(key(0, 0.0).copy(ease = KeyEase.IN_OUT), player)
		assertEquals(50.0, cameraPose(into, CameraEase.LINEAR, 5.0, view)!!.x, 1e-9)
		assertNull(cameraPose(into, CameraEase.LINEAR, 10.0, view))
		assertEquals(0.0, cameraPose(into.map { it.copy(ease = KeyEase.AUTO) }, CameraEase.LINEAR, 5.0, view)!!.x)
		val out = listOf(player.copy(tick = 0, ease = KeyEase.IN_OUT), key(10, 0.0))
		assertEquals(50.0, cameraPose(out, CameraEase.LINEAR, 5.0, view)!!.x, 1e-9)
		assertNull(cameraPose(out.map { it.copy(ease = KeyEase.AUTO) }, CameraEase.LINEAR, 5.0, view))
	}

	@Test
	fun listenerFacesLookDirectionAndLeansWithRoll() {
		fun assertFacing(pose: CameraPose, vararg expected: Float) =
			pose.listenerOrientation().forEachIndexed { i, value -> assertEquals(expected[i], value, 1e-5f) }
		assertFacing(CameraPose(0.0, 0.0, 0.0, 0f, 0f), 0f, 0f, 1f, 0f, 1f, 0f)
		assertFacing(CameraPose(0.0, 0.0, 0.0, 0f, 90f), 0f, -1f, 0f, 0f, 0f, 1f)
		assertFacing(CameraPose(0.0, 0.0, 0.0, 0f, 0f, 90f), 0f, 0f, 1f, -1f, 0f, 0f)
	}
}
