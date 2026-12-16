package app.morphe.extension.crimera.legacydownloader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;
import android.database.MatrixCursor;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
public class FolderListingChecksTest {
    private static final String[] COLUMNS = {"_display_name", "document_id", "mime_type"};

    /** Behaves like a cross-process cursor whose next window could not be fetched after {@code readable} rows. */
    private static final class LosingCursor extends MatrixCursor {
        private final int readable;

        LosingCursor(int readable) {
            super(COLUMNS);
            this.readable = readable;
        }

        @Override
        public boolean onMove(int oldPosition, int newPosition) {
            return newPosition < readable;
        }
    }

    private static <T extends MatrixCursor> T withFolders(T cursor, int count) {
        for (int i = 0; i < count; i++) cursor.addRow(new Object[]{"folder" + i, "id" + i, "vnd.android.document/directory"});
        return cursor;
    }

    private static int drain(Cursor cursor) {
        int rows = 0;
        while (cursor.moveToNext()) rows++;
        return rows;
    }

    @Test
    public void completeListingPasses() throws IOException {
        Cursor cursor = withFolders(new MatrixCursor(COLUMNS), 3);
        FolderListingChecks.requireAllRows(cursor, drain(cursor));
    }

    @Test
    public void emptyListingPasses() throws IOException {
        Cursor cursor = new MatrixCursor(COLUMNS);
        FolderListingChecks.requireAllRows(cursor, drain(cursor));
    }

    @Test
    public void listingThatStopsEarlyFails() {
        Cursor cursor = withFolders(new LosingCursor(1), 3);
        int rows = drain(cursor);
        assertEquals(1, rows);
        IOException error = assertThrows(IOException.class, () -> FolderListingChecks.requireAllRows(cursor, rows));
        assertEquals("Download folder listing ended early", error.getMessage());
    }

    @Test
    public void folderSavedUnderAnotherNameIsARename() {
        assertTrue(FolderListingChecks.isRenamed("alice", "alice (1)"));
    }

    @Test
    public void folderSavedUnderTheRequestedNameIsNotARename() {
        assertFalse(FolderListingChecks.isRenamed("alice", "alice"));
    }

    @Test
    public void unknownCreatedNameIsNotARename() {
        assertFalse(FolderListingChecks.isRenamed("alice", null));
    }
}
