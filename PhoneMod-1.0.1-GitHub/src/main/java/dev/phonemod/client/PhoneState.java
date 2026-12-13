package dev.phonemod.client;

import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PhoneState {

    public record ChatMessage(String senderName, boolean fromMe, String text, Identifier imageTexture) {}
    public record Notification(String senderName, String preview, long expiresAtMs) {}

    public static final Map<UUID, String> ONLINE_PLAYERS = new ConcurrentHashMap<>();
    public static final Map<UUID, List<ChatMessage>> CHATS = new ConcurrentHashMap<>();

    // Chunk-Puffer für eingehende Fotos
    public static final Map<String, byte[][]> PHOTO_BUFFERS = new ConcurrentHashMap<>();

    // Push-Notification oben am Bildschirm
    public static volatile Notification activeNotification = null;

    static final CallSession CALL = new CallSession();
    static Identifier remoteVideoTexture;
    static long connection;

    static void endCall() {
        CALL.reset();
        remoteVideoTexture = null;
        refreshScreen();
    }

    static void refreshScreen() {
        if (net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof PhoneScreen phone) {
            phone.init();
        }
    }

    static void disconnect() {
        connection++;
        CALL.reset();
        remoteVideoTexture = null;
        activeNotification = null;
        ONLINE_PLAYERS.clear();
        CHATS.clear();
        PHOTO_BUFFERS.clear();
    }

    public static void addMessage(UUID partnerId, ChatMessage msg) {
        CHATS.computeIfAbsent(partnerId, k -> Collections.synchronizedList(new ArrayList<>())).add(msg);
    }

    public static void showNotification(String sender, String preview) {
        activeNotification = new Notification(sender, preview, System.currentTimeMillis() + 4500);
    }
}
