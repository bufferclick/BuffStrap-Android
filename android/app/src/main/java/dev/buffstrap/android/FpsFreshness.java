package dev.buffstrap.android;

/** Rejects old SurfaceFlinger history until a frame advances, and after it stalls. */
final class FpsFreshness {
    private long lastFrame, changedAt;
    boolean accept(long frame, long now) {
        if (frame <= 0) { reset(); return false; }
        if (frame != lastFrame) {
            changedAt = lastFrame != 0 && frame > lastFrame ? now : 0;
            lastFrame = frame;
        }
        return changedAt != 0 && now - changedAt <= 4000;
    }
    void reset() { lastFrame = 0; changedAt = 0; }
}
