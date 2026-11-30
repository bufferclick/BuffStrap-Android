package dev.buffstrap.android;
import org.junit.Test;
import static org.junit.Assert.*;
public class FpsFrameDataTest {
    @Test public void measuresPresentedFramesAndIgnoresBadSamples() {
        StringBuilder s = new StringBuilder("16666666\n0 0 0\n1 9223372036854775807 1\n");
        for (int i=0; i<61; i++) s.append("1 ").append(10_000_000_000L + i * 16_666_667L).append(" 1\n");
        s.append("1 10000000000 1\n");
        FpsFrameData data = FpsFrameData.parse(s.toString()); assertNotNull(data); assertEquals(60.0, data.fps, 0.01);
    }
    @Test public void noDataIsUnavailableNotRefreshRate() {
        assertNull(FpsFrameData.parse("16666666\n0 0 0\n"));
        assertNull(FpsFrameData.parse("16666666\n1 100 1\n1 100 1\n"));
    }
}
