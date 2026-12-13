package dev.phonemod.client;

import java.util.UUID;

/** Owned by the client thread. Only a local action can create a share permit. */
final class CallSession {
    enum Phase { IDLE, INCOMING, OUTGOING, CONNECTED }
    record Permit(UUID peer) {}

    private Phase phase = Phase.IDLE;
    private UUID peer;
    private String name = "";
    private Permit permit;

    Phase phase() { return phase; }
    UUID peer() { return peer; }
    String name() { return name; }
    Permit permit() { return permit; }

    boolean start(UUID id, String label, boolean incoming) {
        if (phase != Phase.IDLE || id == null) return false;
        peer = id;
        name = label;
        phase = incoming ? Phase.INCOMING : Phase.OUTGOING;
        return true;
    }

    boolean acceptLocally() {
        if (phase != Phase.INCOMING) return false;
        phase = Phase.CONNECTED;
        return true;
    }

    boolean acceptedByPeer(UUID id) {
        if (phase != Phase.OUTGOING || !peer.equals(id)) return false;
        phase = Phase.CONNECTED;
        return true;
    }

    boolean connectedTo(UUID id) {
        return phase == Phase.CONNECTED && peer.equals(id);
    }

    void enableLocally() {
        if (phase == Phase.CONNECTED && permit == null) permit = new Permit(peer);
    }

    void stopSharing() { permit = null; }

    boolean allows(Permit captured) {
        // Identity is intentional. A new share with the same peer invalidates old frames.
        return captured != null && captured == permit && connectedTo(captured.peer());
    }

    void reset() {
        stopSharing();
        peer = null;
        name = "";
        phase = Phase.IDLE;
    }
}
