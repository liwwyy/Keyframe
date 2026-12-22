package org.polyfrost.keyframe.compat;

import org.jspecify.annotations.Nullable;
// Keep the Java interface and static field used by the Chatting mixin bridge.
@SuppressWarnings("PreferKotlin")
public final class ChattingCompat {

    public interface Peek {
        boolean keyframe$peeking();

        void keyframe$setPeeking(boolean peeking);
    }

    public static @Nullable Peek chatting;

    private ChattingCompat() {
    }

    public static boolean peeking() {
        return chatting != null && chatting.keyframe$peeking();
    }

    public static void setPeeking(boolean peeking) {
        if (chatting != null) chatting.keyframe$setPeeking(peeking);
    }

}
