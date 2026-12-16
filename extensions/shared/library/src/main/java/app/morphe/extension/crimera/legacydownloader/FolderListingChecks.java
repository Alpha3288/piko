/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.crimera.legacydownloader;

import android.database.Cursor;

import java.io.IOException;

/** Checks that keep an incomplete folder listing from reading as documents missing from the folder. */
final class FolderListingChecks {
    private FolderListingChecks() {}

    /**
     * A cross-process cursor stops moving, without an error, when the next window of rows cannot be
     * fetched from the provider, so its reported count is the only sign that rows were lost.
     */
    static void requireAllRows(Cursor cursor, int rowsRead) throws IOException {
        if (rowsRead < cursor.getCount()) throw new IOException("Download folder listing ended early");
    }

    /** An unknown created name is not proof of a rename, so it never fails a download on its own. */
    static boolean isRenamed(String requestedName, String createdName) {
        return createdName != null && !createdName.equals(requestedName);
    }
}
