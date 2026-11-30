package dev.buffstrap.android;

import java.util.TreeSet;

/** Parses actual-present timestamps, not device refresh rate or our overlay's FPS. */
final class FpsFrameData {
    final long newest;
    final double fps;
    private FpsFrameData(long newest, double fps) { this.newest = newest; this.fps = fps; }
    static FpsFrameData parse(String latency) {
        TreeSet<Long> frames = new TreeSet<>();
        for (String line : latency.split("\\r?\\n")) {
            String[] cols = line.trim().split("\\s+");
            if (cols.length != 3) continue;
            try { long t = Long.parseLong(cols[1]); if (t > 0 && t != Long.MAX_VALUE) frames.add(t); } catch (NumberFormatException ignored) {}
        }
        if (frames.size() < 4) return null;
        long newest = frames.last(); TreeSet<Long> recent = new TreeSet<>(frames.tailSet(newest - 1_500_000_000L, true));
        if (recent.size() < 4 || newest - recent.first() < 250_000_000L) return null;
        double fps = (recent.size() - 1) * 1_000_000_000.0 / (newest - recent.first());
        if (fps < 1 || fps > 360 || Double.isNaN(fps)) return null;
        return new FpsFrameData(newest, fps);
    }
}
