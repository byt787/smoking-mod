package at.milka.rauchen;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

/**
 * Wird nur geladen, wenn Simple Voice Chat installiert ist. Dann läuft das Radio auf Servern ohne diese Mod
 * über den Sprachchat, zusammen mit dem eigenen Mikrofon. Die anderen brauchen dafür nur den Sprachchat.
 */
public final class VoiceChatPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return RauchenClient.ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        // Kommt alle 20 ms, auch wenn das Mikrofon stumm ist.
        registration.registerEvent(MergeClientSoundEvent.class, event -> {
            short[] music = RadioVoice.next();
            if (music != null) event.mergeAudio(music);
        });
    }
}
