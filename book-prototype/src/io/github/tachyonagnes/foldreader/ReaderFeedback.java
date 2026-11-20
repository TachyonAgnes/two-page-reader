// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;
import io.github.tachyonagnes.foldreader.prototype.R;

/** Short page sound and rate-limited haptics, both controlled by global preferences. */
final class ReaderFeedback implements AutoCloseable {
    private final SharedPreferences preferences;
    private final HapticGate hapticGate = new HapticGate();
    private SoundPool sounds;
    private Vibrator vibrator;
    private boolean scaledTick;
    private int pageSound, stream;
    private boolean ready, active, closed;

    ReaderFeedback(Context context, SharedPreferences preferences) {
        this.preferences = preferences;
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                vibrator = context.getSystemService(Vibrator.class);
                scaledTick = vibrator != null && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK);
            } catch (RuntimeException ignored) { vibrator = null; }
        }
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
    void resetHaptics() { hapticGate.reset(); }
    void magnifierMoved(View view, float distancePixels) {
        if (!active || !FeedbackPreferences.magnifierHaptic(preferences) || !view.isShown() || !view.isHapticFeedbackEnabled()) return;
        float scale = hapticGate.move(SystemClock.uptimeMillis(), distancePixels / view.getResources().getDisplayMetrics().density,
                FeedbackPreferences.hapticFrequency(preferences));
        if (scale <= 0) return;
        if (Build.VERSION.SDK_INT >= 33 && scaledTick) {
            try {
                VibrationEffect effect = VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale).compose();
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH));
                return;
            } catch (RuntimeException ignored) { scaledTick = false; }
        }
        int effect = Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK;
        view.performHapticFeedback(effect);
    }
    @Override public void close() {
        if (closed) return;
        pause(); closed = true; ready = false;
        if (sounds != null) { sounds.release(); sounds = null; }
    }
}
