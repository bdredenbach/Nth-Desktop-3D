package com.nth.desktop3d;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** The escapement advances on the same second boundary as the audio sample. */
final class WatchTick {
    private SoundPool pool;
    private boolean ready;
    private int sample, lastSecond;

    void update(Context context, float elapsed, boolean audible) {
        if (!audible) {
            release();
            return;
        }
        int second = (int)elapsed;
        if (pool == null) {
            AudioAttributes audio = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            pool = new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(audio).build();
            pool.setOnLoadCompleteListener((loaded, id, status) -> {
                if (loaded == pool && id == sample) ready = status == 0;
            });
            sample = pool.load(context, R.raw.watch_tick, 1);
        } else if (ready && second != lastSecond) {
            pool.play(sample, .35f, .35f, 1, 0, second % 2 == 0 ? 1f : .92f);
        }
        lastSecond = second;
    }

    void release() {
        if (pool != null) {
            pool.release();
            pool = null;
            ready = false;
        }
    }
}
