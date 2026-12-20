package com.bjjeire.api.testsupport;

import com.bjjeire.api.memberapp.WebPushTransport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** Records Web Push instead of calling a push service. The next send can be made to fail. */
public class RecordingPushTransport implements WebPushTransport {
    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private final AtomicBoolean fail = new AtomicBoolean();

    /** The next {@link #send} returns false and records nothing. */
    public void failNext() {
        fail.set(true);
    }

    @Override
    public boolean send(String endpoint, String p256dh, String auth, String payload) {
        if (fail.getAndSet(false)) {
            return false;
        }
        sent.add(new Sent(endpoint, payload));
        return true;
    }

    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    /** Waits up to five seconds for at least {@code count} pushes. */
    public List<Sent> await(int count) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (sent.size() < count && Instant.now().isBefore(deadline)) {
            try {
                Thread.sleep(20);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return sent();
    }

    public void reset() {
        sent.clear();
        fail.set(false);
    }

    /** One accepted push. The payload is the JSON the phone would show. */
    public record Sent(String endpoint, String payload) {}
}
