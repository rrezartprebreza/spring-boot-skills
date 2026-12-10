package example.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;

public final class UploadPolicy {
    private UploadPolicy() { }

    public enum State { QUARANTINED, READY, REJECTED, DELETED }

    public static final class UploadTooLargeException extends IOException {
        public UploadTooLargeException() { super("Upload exceeds byte limit"); }
    }

    public static final class EmptyUploadException extends IOException {
        public EmptyUploadException() { super("Empty upload is not allowed by this policy"); }
    }

    public record Actor(String tenant, String subject) {
        public Actor {
            if (tenant == null || tenant.isBlank() || subject == null || subject.isBlank()) {
                throw new IllegalArgumentException("Verified identity is required");
            }
        }
    }

    public record StoredObject(String tenant, String owner, State state) { }

    /** Owner-only example policy; the repository query must enforce this scope too. */
    public static boolean mayRead(Actor actor, StoredObject object) {
        Objects.requireNonNull(actor);
        return object != null && object.state() == State.READY
            && actor.tenant().equals(object.tenant()) && actor.subject().equals(object.owner());
    }

    /**
     * Copy at most maxBytes to private quarantine; caller owns both streams.
     * On any failure the caller must delete partial output, never mark it READY.
     */
    public static long copyToQuarantine(InputStream source, OutputStream quarantine, long maxBytes)
            throws IOException {
        return copyToQuarantine(source, quarantine, maxBytes, false);
    }

    /** Explicitly preserve an application's policy permitting zero-byte documents. */
    public static long copyToQuarantine(InputStream source, OutputStream quarantine, long maxBytes,
                                       boolean allowEmpty) throws IOException {
        Objects.requireNonNull(source);
        Objects.requireNonNull(quarantine);
        if (maxBytes < 1) throw new IllegalArgumentException("Positive byte limit required");
        byte[] buffer = new byte[8192];
        long written = 0;
        int count;
        while ((count = source.read(buffer)) != -1) {
            if (count > maxBytes - written) throw new UploadTooLargeException();
            quarantine.write(buffer, 0, count);
            written += count;
        }
        if (written == 0 && !allowEmpty) throw new EmptyUploadException();
        return written;
    }
}
