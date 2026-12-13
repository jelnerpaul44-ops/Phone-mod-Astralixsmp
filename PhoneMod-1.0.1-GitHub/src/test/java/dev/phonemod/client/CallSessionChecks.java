package dev.phonemod.client;

import java.util.UUID;

public final class CallSessionChecks {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var call = new CallSession();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        check(!call.acceptedByPeer(a), "Unsolicited acceptance");
        call.start(a, "A", true);
        call.enableLocally();
        check(call.permit() == null, "Sharing while ringing");
        check(!call.acceptedByPeer(a), "Remote accepted incoming call on our behalf");
        check(call.acceptLocally() && call.permit() == null, "Answering must keep video off");
        call.enableLocally();
        var first = call.permit();
        check(call.allows(first) && a.equals(first.peer()), "Explicit grant failed");
        check(!call.start(b, "B", true) && call.connectedTo(a), "Peer switched during call");
        call.stopSharing();
        check(!call.allows(first), "Frame survived revocation");
        call.enableLocally();
        check(!call.allows(first), "Stale frame after re-enabling");
        var second = call.permit();
        call.reset();
        check(!call.allows(second), "Frame survived disconnect");
        check(call.start(a, "A", false), "New outgoing call failed");
        check(!call.acceptedByPeer(b), "Wrong peer accepted");
        check(call.acceptedByPeer(a) && call.permit() == null, "Outgoing video enabled by peer");
        call.enableLocally();
        check(!call.allows(second), "Frame survived redial");
        System.out.println("Call consent checks passed.");
    }
}
