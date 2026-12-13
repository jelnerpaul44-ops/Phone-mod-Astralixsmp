package dev.phonemod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

import java.io.*;
import java.util.UUID;

import static dev.phonemod.client.PhoneState.CALL;

public class PhoneModClient implements ClientModInitializer {

    private int faceTimeTickCounter;
    private CallSession.Permit inFlight;

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.playC2S().register(PhonePayload.ID, PhonePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PhonePayload.ID, PhonePayload.CODEC);

        // Eingehende Pakete vom Paper-Plugin
        ClientPlayNetworking.registerGlobalReceiver(PhonePayload.ID, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().player != null && context.client().getNetworkHandler() == context.player().networkHandler) {
                        handleServerPacket(payload.data());
                    }
                }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PhoneState.disconnect();
            inFlight = null;
        });

        // Handy öffnen bei Rechtsklick auf das Paper-Item (1.21.11 ActionResult & world.isClient())
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient()) {
                ItemStack stack = player.getStackInHand(hand);
                if (isPhoneItem(stack)) {
                    MinecraftClient.getInstance().setScreen(new PhoneScreen());
                    return ActionResult.SUCCESS;
                }
            }
            return ActionResult.PASS;
        });

        // Push-Notification Banner oben im HUD (1.21.11 HudElementRegistry)
        HudElementRegistry.addLast(Identifier.of("phonemod", "notification_hud"), (drawContext, tickCounter) -> {
            PhoneState.Notification n = PhoneState.activeNotification;
            if (n == null) return;
            if (System.currentTimeMillis() > n.expiresAtMs()) {
                PhoneState.activeNotification = null;
                return;
            }
            MinecraftClient mc = MinecraftClient.getInstance();
            int w = 220, h = 38;
            int x = (mc.getWindow().getScaledWidth() - w) / 2;
            int y = 10;

            drawContext.fill(x, y, x + w, y + h, 0xE618181B); // Dunkles Banner
            drawContext.fill(x, y, x + 4, y + h, 0xFF3B82F6); // Blauer Akzentstreifen
            drawContext.drawTextWithShadow(mc.textRenderer, "§b" + n.senderName(), x + 10, y + 7, 0xFFFFFFFF);
            drawContext.drawTextWithShadow(mc.textRenderer, n.preview(), x + 10, y + 20, 0xFFD4D4D8);
        });

        // FaceTime Frame-Sender (~10 FPS = alle 2 Ticks)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CallSession.Permit permit = CALL.permit();
            if (permit == null) return;
            if (!(client.currentScreen instanceof PhoneScreen) || client.world == null) {
                CALL.stopSharing();
                return;
            }
            if (inFlight != null || ++faceTimeTickCounter < 2) return;
            faceTimeTickCounter = 0;
            inFlight = permit;
            CameraCaptureUtil.captureJpegAsync(160, 90, 0.45f).whenComplete((jpeg, err) ->
                    client.execute(() -> {
                        if (inFlight == permit) inFlight = null;
                        if (CALL.allows(permit) && client.currentScreen instanceof PhoneScreen
                                && client.world != null && err == null && jpeg.length > 0 && jpeg.length < 28000) {
                            sendFaceTimeFrame(permit.peer(), jpeg);
                        }
                    }));
        });
    }

    private boolean isPhoneItem(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) return false;
        NbtCompound nbt = customData.copyNbt();
        NbtCompound bukkitValues = nbt.getCompoundOrEmpty("PublicBukkitValues");
        return bukkitValues.getByte("phonemod:is_phone", (byte) 0) == 1;
    }

    private void handleServerPacket(byte[] data) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            byte type = in.readByte();
            MinecraftClient mc = MinecraftClient.getInstance();

            if (type == 0x05) { // Online-Spielerliste
                int count = in.readInt();
                if (count < 0 || count > 4096) return;
                PhoneState.ONLINE_PLAYERS.clear();
                for (int i = 0; i < count; i++) {
                    UUID id = UUID.fromString(in.readUTF());
                    String name = in.readUTF();
                    if (mc.player == null || !id.equals(mc.player.getUuid())) {
                        PhoneState.ONLINE_PLAYERS.put(id, name);
                    }
                }
                return;
            }

            UUID senderId = UUID.fromString(in.readUTF());
            String senderName = in.readUTF();

            switch (type) {
                case 0x01 -> { // Textnachricht
                    String text = in.readUTF();
                    PhoneState.addMessage(senderId, new PhoneState.ChatMessage(senderName, false, text, null));
                    if (!(mc.currentScreen instanceof PhoneScreen)) {
                        PhoneState.showNotification(senderName, text);
                    }
                }
                case 0x02 -> { // Foto-Chunk
                    String photoId = in.readUTF();
                    int idx = in.readInt();
                    int total = in.readInt();
                    int len = in.readInt();
                    if (!photoId.matches("[0-9a-f]{8}") || total < 1 || total > 32
                            || idx < 0 || idx >= total || len < 1 || len > 16384 || len != in.available()) return;
                    String key = senderId + "_" + photoId;
                    if (PhoneState.PHOTO_BUFFERS.size() >= 16 && !PhoneState.PHOTO_BUFFERS.containsKey(key)) return;
                    byte[] chunk = in.readNBytes(len);

                    byte[][] chunks = PhoneState.PHOTO_BUFFERS.computeIfAbsent(key, k -> new byte[total][]);
                    if (chunks.length != total) return;
                    chunks[idx] = chunk;

                    boolean complete = true;
                    int totalLen = 0;
                    for (byte[] c : chunks) {
                        if (c == null) { complete = false; break; }
                        totalLen += c.length;
                    }
                    if (complete) {
                        PhoneState.PHOTO_BUFFERS.remove(key);
                        byte[] fullImage = new byte[totalLen];
                        int pos = 0;
                        for (byte[] c : chunks) {
                            System.arraycopy(c, 0, fullImage, pos, c.length);
                            pos += c.length;
                        }
                        CameraCaptureUtil.registerJpegTexture(fullImage, "photo_" + key, texId -> {
                            PhoneState.addMessage(senderId, new PhoneState.ChatMessage(senderName, false, "[Foto]", texId));
                            if (!(mc.currentScreen instanceof PhoneScreen)) {
                                PhoneState.showNotification(senderName, "Hat ein Foto gesendet");
                            }
                        });
                    }
                }
                case 0x03 -> { // FaceTime-Signal
                    byte sig = in.readByte();
                    if (sig == 0 && CALL.start(senderId, senderName, true)) {
                        PhoneState.showNotification("Videoanruf", senderName + " ruft an...");
                        PhoneState.refreshScreen();
                    } else if (sig == 1 && CALL.acceptedByPeer(senderId)) {
                        PhoneState.refreshScreen();
                    } else if (sig == 2 && senderId.equals(CALL.peer())) {
                        PhoneState.endCall();
                    }
                }
                case 0x04 -> {
                    if (!CALL.connectedTo(senderId)) return;
                    int len = in.readInt();
                    if (len <= 0 || len >= 28000 || len != in.available()) return;
                    byte[] frame = in.readNBytes(len);
                    CameraCaptureUtil.registerJpegTexture(frame, "facetime_live", texId -> {
                        if (CALL.connectedTo(senderId)) PhoneState.remoteVideoTexture = texId;
                    });
                }
            }
        } catch (IOException | IllegalArgumentException ignored) {}
    }

    public static void sendText(UUID target, String text) {
        sendRaw(out -> {
            out.writeByte(0x01);
            out.writeUTF(target.toString());
            out.writeUTF(text);
        });
    }

    public static void sendPhotoChunked(UUID target, byte[] jpegBytes) {
        String photoId = UUID.randomUUID().toString().substring(0, 8);
        int chunkSize = 16384; // 16 KB sicher unter dem 32-KB-Limit
        int totalChunks = (int) Math.ceil((double) jpegBytes.length / chunkSize);

        for (int i = 0; i < totalChunks; i++) {
            int start = i * chunkSize;
            int len = Math.min(chunkSize, jpegBytes.length - start);
            int idx = i;
            sendRaw(out -> {
                out.writeByte(0x02);
                out.writeUTF(target.toString());
                out.writeUTF(photoId);
                out.writeInt(idx);
                out.writeInt(totalChunks);
                out.writeInt(len);
                out.write(jpegBytes, start, len);
            });
        }
    }

    public static void sendFaceTimeSignal(UUID target, byte signal) {
        sendRaw(out -> {
            out.writeByte(0x03);
            out.writeUTF(target.toString());
            out.writeByte(signal);
        });
    }

    private static void sendFaceTimeFrame(UUID target, byte[] jpegBytes) {
        sendRaw(out -> {
            out.writeByte(0x04);
            out.writeUTF(target.toString());
            out.writeInt(jpegBytes.length);
            out.write(jpegBytes);
        });
    }

    @FunctionalInterface
    private interface PacketWriter {
        void write(DataOutputStream out) throws IOException;
    }

    private static void sendRaw(PacketWriter writer) {
        if (MinecraftClient.getInstance().getNetworkHandler() == null) return;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(baos);
            writer.write(out);
            ClientPlayNetworking.send(new PhonePayload(baos.toByteArray()));
        } catch (IOException ignored) {}
    }
}
