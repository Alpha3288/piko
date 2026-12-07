/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.download;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import app.morphe.extension.crimera.legacydownloader.DownloadRequest;

final class DownloadHistoryFilter {
    private DownloadHistoryFilter() {}

    /** Drops Skip-mode requests for media already in the history; other policies decide by file name alone. */
    static List<DownloadRequest> dropKnown(List<DownloadRequest> requests, Predicate<String> known) {
        List<DownloadRequest> kept = new ArrayList<>(requests.size());
        for (DownloadRequest request : requests) {
            boolean skip = request.conflictPolicy == DownloadRequest.ConflictPolicy.SKIP
                    && request.historyKey != null
                    && known.test(request.historyKey);
            if (!skip) kept.add(request);
        }
        return kept;
    }
}
