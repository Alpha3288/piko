package app.morphe.extension.instagram.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
public class PikoDownloadHistoryDbTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private PikoDownloadHistoryDb history;

    @Before
    public void setUp() {
        history = new PikoDownloadHistoryDb(context);
        history.loadKeys();
        // Each test starts empty even if the runner reuses the database file.
        history.clear();
    }

    @After
    public void tearDown() {
        history.close();
    }

    @Test
    public void keyJoinsPkAndKind() {
        assertEquals("3141:video", PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_VIDEO));
    }

    @Test
    public void recordedKindIsKnownAndOtherKindsAreNot() {
        history.record(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_IMAGE));
        assertTrue(history.contains(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_IMAGE)));
        assertFalse(history.contains(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_VIDEO)));
        assertTrue(history.containsAnyVisual("3141"));
        assertFalse(history.containsAnyVisual("2718"));
    }

    @Test
    public void audioAloneDoesNotMarkTheMediaAsDownloaded() {
        history.record(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_AUDIO));
        assertFalse(history.containsAnyVisual("3141"));
    }

    @Test
    public void historySurvivesReopening() {
        history.record(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_VIDEO));
        history.close();
        history = new PikoDownloadHistoryDb(context);
        history.loadKeys();
        assertTrue(history.contains(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_VIDEO)));
    }

    @Test
    public void recordingTwiceKeepsOneRow() {
        String key = PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_IMAGE);
        history.record(key);
        history.record(key);
        assertEquals(1, history.count());
    }

    @Test
    public void clearForgetsEverything() {
        history.record(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_IMAGE));
        history.record(PikoDownloadHistoryDb.key("2718", PikoDownloadHistoryDb.KIND_VIDEO));
        history.clear();
        assertEquals(0, history.count());
        assertFalse(history.containsAnyVisual("3141"));
    }

    @Test
    public void malformedKeysAreIgnored() {
        history.record(null);
        history.record("3141");
        history.record("3141:");
        history.record(":image");
        assertEquals(0, history.count());
    }

    @Test
    public void listenersRunOnTheMainThreadAfterARecord() {
        AtomicInteger calls = new AtomicInteger();
        history.addListener(calls::incrementAndGet);
        history.record(PikoDownloadHistoryDb.key("3141", PikoDownloadHistoryDb.KIND_IMAGE));
        assertEquals(0, calls.get());
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, calls.get());
    }
}
