// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import io.github.tachyonagnes.foldreader.prototype.R;

/** Short page sound and rate-limited haptics, both controlled by global preferences. */
final class ReaderFeedback implements AutoCloseable {
    private final SharedPreferences preferences;
    private final HapticGate hapticGate = new HapticGate();
    private SoundPool sounds;
    private int pageSound, stream;
    private boolean ready, active, closed;

    ReaderFeedback(Context context, SharedPreferences preferences) {
        this.preferences = preferences;
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            sounds = new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attributes).build();
            sounds.setOnLoadCompleteListener((pool, sample, status) -> {
                if (!closed && sample == pageSound) ready = status == 0;
            });
            pageSound = sounds.load(context, R.raw.page_turn, 1);
        } catch (RuntimeException | OutOfMemoryError unavailable) {
            if (sounds != null) sounds.release();
            sounds = null;
        }
    }
    void resume() { active = true; }
    void pause() {
        active = false; hapticGate.reset();
        if (sounds != null && stream != 0) { sounds.stop(stream); stream = 0; }
    }
    void pageTurn() {
        if (!active || !ready || sounds == null || !FeedbackPreferences.pageSound(preferences)) return;
        if (stream != 0) sounds.stop(stream);
        stream = sounds.play(pageSound, .35f, .35f, 1, 0, 1f);
    }
    void magnifierMoved(View view) {
        if (!active || !FeedbackPreferences.magnifierHaptic(preferences) || !view.isShown()) return;
        if (hapticGate.allow(SystemClock.uptimeMillis())) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    @Override public void close() {
        if (closed) return;
        pause(); closed = true; ready = false;
        if (sounds != null) { sounds.release(); sounds = null; }
    }
}
