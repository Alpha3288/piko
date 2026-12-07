package app.morphe.extension.instagram.patches.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import app.morphe.extension.crimera.legacydownloader.DownloadRequest;

public class DownloadHistoryFilterTest {
    private static final Predicate<String> KNOWN = "1:image"::equals;

    private static DownloadRequest request(String historyKey, DownloadRequest.ConflictPolicy policy) {
        DownloadRequest request = new DownloadRequest("https://example.invalid/m.jpg", null, "m.jpg");
        request.historyKey = historyKey;
        request.conflictPolicy = policy;
        return request;
    }

    @Test
    public void skipModeDropsKnownMedia() {
        List<DownloadRequest> kept = DownloadHistoryFilter.dropKnown(
                Collections.singletonList(request("1:image", DownloadRequest.ConflictPolicy.SKIP)), KNOWN);
        assertEquals(0, kept.size());
    }

    @Test
    public void skipModeKeepsUnknownAndUntrackedMedia() {
        DownloadRequest unknown = request("2:image", DownloadRequest.ConflictPolicy.SKIP);
        DownloadRequest untracked = request(null, DownloadRequest.ConflictPolicy.SKIP);
        List<DownloadRequest> kept = DownloadHistoryFilter.dropKnown(Arrays.asList(unknown, untracked), KNOWN);
        assertEquals(Arrays.asList(unknown, untracked), kept);
    }

    @Test
    public void renameAndOverwriteIgnoreTheHistory() {
        DownloadRequest rename = request("1:image", DownloadRequest.ConflictPolicy.RENAME);
        DownloadRequest overwrite = request("1:image", DownloadRequest.ConflictPolicy.OVERWRITE);
        List<DownloadRequest> kept = DownloadHistoryFilter.dropKnown(Arrays.asList(rename, overwrite), KNOWN);
        assertEquals(Arrays.asList(rename, overwrite), kept);
    }

    @Test
    public void keptRequestsKeepTheirOrder() {
        DownloadRequest first = request("3:video", DownloadRequest.ConflictPolicy.SKIP);
        DownloadRequest known = request("1:image", DownloadRequest.ConflictPolicy.SKIP);
        DownloadRequest last = request("4:video", DownloadRequest.ConflictPolicy.SKIP);
        List<DownloadRequest> kept = DownloadHistoryFilter.dropKnown(Arrays.asList(first, known, last), KNOWN);
        assertEquals(2, kept.size());
        assertSame(first, kept.get(0));
        assertSame(last, kept.get(1));
    }
}
