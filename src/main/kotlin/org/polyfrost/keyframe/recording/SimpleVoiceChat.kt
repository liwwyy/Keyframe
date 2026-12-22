package org.polyfrost.keyframe.recording

//? if >1.8.9 {
import de.maxhenkel.voicechat.api.VoicechatPlugin
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent
import de.maxhenkel.voicechat.api.events.ClientSoundEvent
import de.maxhenkel.voicechat.api.events.EventRegistration
import org.polyfrost.keyframe.KeyframeMod
import org.polyfrost.keyframe.export.AudioCapture

class SimpleVoiceChat : VoicechatPlugin {
	override fun getPluginId() = KeyframeMod.MOD_ID

	override fun registerEvents(registration: EventRegistration) {
		registration.registerEvent(ClientReceiveSoundEvent.EntitySound::class.java) {
			val at = AudioCapture.entityPosition(it.entityId)
			val position = VoicePosition(it.entityId, at?.get(0) ?: Double.NaN, at?.get(1) ?: Double.NaN, at?.get(2) ?: Double.NaN, it.distance)
			Recorder.writeVoice(it.id.hashCode(), it.rawAudio, false, position)
		}
		registration.registerEvent(ClientReceiveSoundEvent.LocationalSound::class.java) {
			val position = VoicePosition(null, it.position.x, it.position.y, it.position.z, it.distance)
			Recorder.writeVoice(it.id.hashCode(), it.rawAudio, false, position)
		}
		registration.registerEvent(ClientReceiveSoundEvent.StaticSound::class.java) { Recorder.writeVoice(it.id.hashCode(), it.rawAudio, false) }
		registration.registerEvent(ClientSoundEvent::class.java) { Recorder.writeVoice(SPOKEN, it.rawAudio, false, null, OWN_VOICE_TRACK) }
	}

	private companion object {
		const val SPOKEN = 1
	}
}
//?}
