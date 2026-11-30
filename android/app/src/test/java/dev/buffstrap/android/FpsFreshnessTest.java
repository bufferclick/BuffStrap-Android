package dev.buffstrap.android;
import org.junit.Test;
import static org.junit.Assert.*;
public class FpsFreshnessTest {
    @Test public void refusesHistoryUntilItAdvancesAndAfterStall() {
        FpsFreshness f = new FpsFreshness();
        assertFalse(f.accept(100, 1000)); assertFalse(f.accept(100, 2000));
        assertTrue(f.accept(200, 3000)); assertTrue(f.accept(200, 6500));
        assertFalse(f.accept(200, 7100)); assertFalse(f.accept(50, 8000));
        assertTrue(f.accept(60, 9000)); f.reset(); assertFalse(f.accept(60, 10000));
    }
}
