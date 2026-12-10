package example.storage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UploadPolicyTest {
    @Test void exactLimitIsAccepted() throws Exception {
        var target = new ByteArrayOutputStream();
        assertEquals(3, UploadPolicy.copyToQuarantine(new ByteArrayInputStream(new byte[]{1,2,3}), target, 3));
        assertArrayEquals(new byte[]{1,2,3}, target.toByteArray());
    }

    @Test void actualStreamLimitCannotBeBypassedByReportedSize() {
        var target = new ByteArrayOutputStream();
        assertThrows(UploadPolicy.UploadTooLargeException.class, () -> UploadPolicy.copyToQuarantine(
            new ByteArrayInputStream(new byte[9000]), target, 8500));
        assertEquals(8192, target.size()); // Caller must discard this partial quarantine output.
    }

    @Test void emptyAndInvalidLimitsFail() {
        assertThrows(UploadPolicy.EmptyUploadException.class, () -> UploadPolicy.copyToQuarantine(
            new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream(), 10));
        assertThrows(IllegalArgumentException.class, () -> UploadPolicy.copyToQuarantine(
            new ByteArrayInputStream(new byte[]{1}), new ByteArrayOutputStream(), 0));
    }

    @Test void ownerAndTenantMustBothMatch() {
        var object = new UploadPolicy.StoredObject("north", "alice", UploadPolicy.State.READY);
        assertTrue(UploadPolicy.mayRead(new UploadPolicy.Actor("north", "alice"), object));
        assertFalse(UploadPolicy.mayRead(new UploadPolicy.Actor("south", "alice"), object));
        assertFalse(UploadPolicy.mayRead(new UploadPolicy.Actor("north", "bob"), object));
        assertFalse(UploadPolicy.mayRead(new UploadPolicy.Actor("north", "alice"), null));
    }

    @Test void incompleteAndRejectedObjectsAreNeverReadable() {
        var actor = new UploadPolicy.Actor("north", "alice");
        for (var state : UploadPolicy.State.values()) {
            assertEquals(state == UploadPolicy.State.READY,
                UploadPolicy.mayRead(actor, new UploadPolicy.StoredObject("north", "alice", state)));
        }
        assertFalse(UploadPolicy.mayRead(actor, new UploadPolicy.StoredObject("north", "alice", null)));
    }

    @Test void invalidIdentityFailsClosed() {
        assertThrows(IllegalArgumentException.class, () -> new UploadPolicy.Actor("", "alice"));
        assertThrows(IllegalArgumentException.class, () -> new UploadPolicy.Actor("north", null));
    }

    @Test void emptyFilePolicyCanPreserveExistingApi() throws Exception {
        assertEquals(0, UploadPolicy.copyToQuarantine(new ByteArrayInputStream(new byte[0]),
            new ByteArrayOutputStream(), 10, true));
    }

    @Test void infrastructureFailureIsNotReportedAsUploadTooLarge() {
        var failure = new IOException("synthetic transport failure");
        var source = new java.io.InputStream() {
            @Override public int read() throws IOException { throw failure; }
        };
        assertSame(failure, assertThrows(IOException.class, () -> UploadPolicy.copyToQuarantine(
            source, new ByteArrayOutputStream(), 10)));
    }
}
