package dev.phonemod.client;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.Perspective;
import net.minecraft.text.Text;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static dev.phonemod.client.PhoneState.CALL;

public class PhoneScreen extends Screen {

    private static final int PHONE_W = 196;
    private static final int PHONE_H = 340;

    private enum Page { HOME, CONTACTS, CHAT, PHOTO }
    private Page currentPage = Page.HOME;

    private UUID selectedPartner = null;
    private TextFieldWidget messageInput;
    private boolean chooseForPhoto;
    private Perspective oldPerspective;
    private int photoDelay;
    private long photoRequest;

    public PhoneScreen() {
        super(Text.literal("Pixel 7 Pro"));
    }

    @Override
    protected void init() {
        clearChildren();
        int px = (width - PHONE_W) / 2;
        int py = (height - PHONE_H) / 2;

        if (CALL.peer() != null) {
            cancelPhoto();
            UUID peer = CALL.peer();
            if (CALL.phase() == CallSession.Phase.INCOMING) {
                addDrawableChild(ButtonWidget.builder(Text.literal("Annehmen"), b -> {
                    if (peer.equals(CALL.peer()) && CALL.acceptLocally()) {
                        PhoneModClient.sendFaceTimeSignal(peer, (byte) 1);
                        init();
                    }
                }).dimensions(px + 18, py + 230, 74, 22).build());
            } else if (CALL.connectedTo(peer)) {
                String share = CALL.permit() == null ? "Spielbild teilen" : "Übertragung stoppen";
                addDrawableChild(ButtonWidget.builder(Text.literal(share), b -> {
                    if (!CALL.connectedTo(peer)) return;
                    if (CALL.permit() == null) CALL.enableLocally();
                    else CALL.stopSharing();
                    init();
                }).dimensions(px + 18, py + 198, 160, 22).build());
            }
            addDrawableChild(ButtonWidget.builder(Text.literal("Auflegen"), b -> {
                if (!peer.equals(CALL.peer())) return;
                PhoneState.endCall();
                PhoneModClient.sendFaceTimeSignal(peer, (byte) 2);
            }).dimensions(px + PHONE_W - 92, py + 230, 74, 22).build());
            return;
        }

        if (currentPage == Page.PHOTO && selectedPartner != null) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Aufnehmen und senden"), b -> takeAndSendSelfie())
                    .dimensions(px + 18, py + 168, 160, 22).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Abbrechen"), b -> {
                currentPage = chooseForPhoto ? Page.CONTACTS : Page.CHAT;
                init();
            }).dimensions(px + 18, py + 196, 160, 22).build());
            return;
        }

        // 2. Pixel Homescreen (Material You)
        if (currentPage == Page.HOME) {
            int appY = py + 155;
            addDrawableChild(ButtonWidget.builder(Text.literal("Messages"), b -> {
                currentPage = Page.CONTACTS;
                init();
            }).dimensions(px + 18, appY, 74, 26).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Kamera"), b -> {
                chooseForPhoto = true;
                currentPage = Page.CONTACTS;
                init();
            }).dimensions(px + 104, appY, 74, 26).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Meet Call"), b -> {
                currentPage = Page.CONTACTS;
                init();
            }).dimensions(px + 18, appY + 34, 160, 26).build());
            return;
        }

        // 3. Google Messages Kontakte-Liste
        if (currentPage == Page.CONTACTS) {
            addDrawableChild(ButtonWidget.builder(Text.literal("< Home"), b -> {
                chooseForPhoto = false;
                currentPage = Page.HOME;
                init();
            }).dimensions(px + 10, py + 24, 52, 18).build());

            int btnY = py + 56;
            if (PhoneState.ONLINE_PLAYERS.isEmpty() && client != null && client.player != null) {
                UUID selfId = client.player.getUuid();
                addDrawableChild(ButtonWidget.builder(Text.literal("● Test-Chat (Du)"), b -> {
                    selectedPartner = selfId;
                    currentPage = chooseForPhoto ? Page.PHOTO : Page.CHAT;
                    init();
                }).dimensions(px + 12, btnY, PHONE_W - 24, 24).build());
            } else {
                for (Map.Entry<UUID, String> entry : PhoneState.ONLINE_PLAYERS.entrySet()) {
                    addDrawableChild(ButtonWidget.builder(Text.literal("● " + entry.getValue()), b -> {
                        selectedPartner = entry.getKey();
                        currentPage = chooseForPhoto ? Page.PHOTO : Page.CHAT;
                        init();
                    }).dimensions(px + 12, btnY, PHONE_W - 24, 24).build());
                    btnY += 28;
                }
            }
            return;
        }

        // 4. Chat-Ansicht
        if (currentPage == Page.CHAT && selectedPartner != null) {
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
                currentPage = Page.CONTACTS;
                init();
            }).dimensions(px + 8, py + 24, 22, 18).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Selfie"), b -> {
                        chooseForPhoto = false;
                        currentPage = Page.PHOTO;
                        init();
                    })
                    .dimensions(px + PHONE_W - 92, py + 24, 42, 18).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Meet"), b -> {
                if (!CALL.start(selectedPartner, getPartnerName(selectedPartner), false)) return;
                PhoneModClient.sendFaceTimeSignal(selectedPartner, (byte) 0);
                init();
            }).dimensions(px + PHONE_W - 46, py + 24, 38, 18).build());

            messageInput = new TextFieldWidget(textRenderer, px + 10, py + PHONE_H - 42, PHONE_W - 58, 20, Text.literal("Nachricht"));
            addDrawableChild(messageInput);

            addDrawableChild(ButtonWidget.builder(Text.literal("->"), b -> sendMessage())
                    .dimensions(px + PHONE_W - 44, py + PHONE_H - 42, 34, 20).build());
        }
    }

    private String getPartnerName(UUID id) {
        if (client != null && client.player != null && id.equals(client.player.getUuid())) {
            return "Test-Chat (Du)";
        }
        return PhoneState.ONLINE_PLAYERS.getOrDefault(id, "Spieler");
    }

    private void sendMessage() {
        String txt = messageInput.getText().trim();
        if (txt.isEmpty() || selectedPartner == null) return;
        PhoneModClient.sendText(selectedPartner, txt);
        PhoneState.addMessage(selectedPartner, new PhoneState.ChatMessage("Du", true, txt, null));
        messageInput.setText("");
    }

    private void takeAndSendSelfie() {
        if (client == null || selectedPartner == null || client.world == null || CALL.peer() != null) return;
        if (!PhoneState.ONLINE_PLAYERS.containsKey(selectedPartner)
                && (client.player == null || !selectedPartner.equals(client.player.getUuid()))) return;
        clearChildren();
        oldPerspective = client.options.getPerspective();
        client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        photoDelay = 3;
    }

    private void cancelPhoto() {
        photoRequest++;
        photoDelay = 0;
        if (oldPerspective != null) {
            client.options.setPerspective(oldPerspective);
            oldPerspective = null;
        }
    }

    private void capturePhoto() {
        UUID target = selectedPartner;
        long request = ++photoRequest;
        long connection = PhoneState.connection;
        CameraCaptureUtil.captureJpegAsync(320, 180, 0.65f).whenComplete((jpeg, error) ->
                client.execute(() -> {
                    if (request != photoRequest) return;
                    cancelPhoto();
                    if (client.currentScreen != this || client.world == null || connection != PhoneState.connection) return;
                    if (error == null && jpeg.length > 0) {
                        PhoneModClient.sendPhotoChunked(target, jpeg);
                        CameraCaptureUtil.registerJpegTexture(jpeg, "selfie_local_" + System.currentTimeMillis(), texId ->
                                PhoneState.addMessage(target, new PhoneState.ChatMessage("Du", true, "[Selfie]", texId)));
                    } else {
                        PhoneState.showNotification("Kamera", "Aufnahme fehlgeschlagen");
                    }
                    chooseForPhoto = false;
                    currentPage = Page.CHAT;
                    init();
                }));
    }

    @Override
    public void removed() {
        cancelPhoto();
        CALL.stopSharing();
        super.removed();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int px = (width - PHONE_W) / 2;
        int py = (height - PHONE_H) / 2;

        // Let the game render without phone widgets before reading the framebuffer.
        if (oldPerspective != null) {
            if (photoDelay > 0 && --photoDelay == 0) capturePhoto();
            return;
        }

        // Pixel 7 Pro Obsidian-Alurahmen
        ctx.fill(px - 6, py - 6, px + PHONE_W + 6, py + PHONE_H + 6, 0xFF3F434A);
        ctx.fill(px - 4, py - 4, px + PHONE_W + 4, py + PHONE_H + 4, 0xFF0E0F12);

        // Material You Display-Hintergrund
        int bgColor = (currentPage == Page.HOME && CALL.peer() == null) ? 0xFF141B29 : 0xFF121316;
        ctx.fill(px, py, px + PHONE_W, py + PHONE_H, bgColor);

        // Statusleiste
        String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        ctx.drawTextWithShadow(textRenderer, timeStr, px + 10, py + 6, 0xFFE2E8F0);
        ctx.drawTextWithShadow(textRenderer, "5G 98%", px + PHONE_W - 44, py + 6, 0xFFE2E8F0);

        // Zentrierte Pixel 7 Pro Punch-Hole Kamera
        int camX = px + PHONE_W / 2;
        ctx.fill(camX - 4, py + 5, camX + 4, py + 13, 0xFF050507);
        ctx.fill(camX - 2, py + 7, camX + 2, py + 11, 0xFF1E293B);

        // Android Gestenleiste unten
        ctx.fill(px + PHONE_W / 2 - 28, py + PHONE_H - 7, px + PHONE_W / 2 + 28, py + PHONE_H - 5, 0xCCFFFFFF);

        if (CALL.peer() != null) {
            int center = px + PHONE_W / 2;
            ctx.drawCenteredTextWithShadow(textRenderer, CALL.name(), center, py + 25, 0xFFFFFFFF);
            if (CALL.connectedTo(CALL.peer())) {
                if (PhoneState.remoteVideoTexture != null) {
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, PhoneState.remoteVideoTexture,
                            px + 18, py + 48, 0.0f, 0.0f, 160, 90, 160, 90);
                }
                boolean live = CALL.permit() != null;
                ctx.drawCenteredTextWithShadow(textRenderer, live ? "LIVE · Spielbild wird geteilt" : "Dein Video ist aus",
                        center, py + 151, live ? 0xFFFF7777 : 0xFF93C5FD);
                ctx.drawCenteredTextWithShadow(textRenderer, "HUD und Chat sind sichtbar",
                        center, py + 169, 0xFFCBD5E1);
            } else {
                String status = CALL.phase() == CallSession.Phase.INCOMING ? "Eingehender Anruf" : "Warte auf Antwort…";
                ctx.drawCenteredTextWithShadow(textRenderer, status, center, py + 122, 0xFF94A3B8);
                ctx.drawCenteredTextWithShadow(textRenderer, "Dein Video ist aus", center, py + 144, 0xFF93C5FD);
            }
            super.render(ctx, mouseX, mouseY, delta);
            return;
        }

        if (currentPage == Page.PHOTO) {
            int center = px + PHONE_W / 2;
            ctx.drawCenteredTextWithShadow(textRenderer, "Selfie senden an", center, py + 84, 0xFFCBD5E1);
            ctx.drawCenteredTextWithShadow(textRenderer, getPartnerName(selectedPartner), center, py + 104, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, "Spielbild inklusive HUD", center, py + 136, 0xFF93C5FD);
            super.render(ctx, mouseX, mouseY, delta);
            return;
        }

        // Ansicht 2: Pixel Homescreen
        if (currentPage == Page.HOME) {
            String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d. MMM", Locale.GERMAN));
            ctx.drawTextWithShadow(textRenderer, dateStr, px + 18, py + 38, 0xFFF8FAFC);
            int onlineCount = PhoneState.ONLINE_PLAYERS.size();
            String subText = onlineCount == 0 ? "Pixel 7 Pro • Testmodus" : onlineCount + " Spieler online";
            ctx.drawTextWithShadow(textRenderer, subText, px + 18, py + 52, 0xFF93C5FD);

            ctx.drawCenteredTextWithShadow(textRenderer, timeStr, px + PHONE_W / 2, py + 95, 0xFFDBEAFE);

            int barY = py + PHONE_H - 36;
            ctx.fill(px + 16, barY, px + PHONE_W - 16, barY + 20, 0xFF282C34);
            ctx.drawTextWithShadow(textRenderer, "§9G §7Suchen...", px + 24, barY + 6, 0xFFCBD5E1);

            super.render(ctx, mouseX, mouseY, delta);
            return;
        }

        // Ansicht 3: Kontakte
        if (currentPage == Page.CONTACTS) {
            ctx.drawTextWithShadow(textRenderer, chooseForPhoto ? "Foto senden an" : "Messages", px + 74, py + 29, 0xFFF1F5F9);
            super.render(ctx, mouseX, mouseY, delta);
            return;
        }

        // Ansicht 4: Chat
        if (currentPage == Page.CHAT && selectedPartner != null) {
            ctx.drawTextWithShadow(textRenderer, getPartnerName(selectedPartner), px + 36, py + 29, 0xFFF1F5F9);

            List<PhoneState.ChatMessage> msgs = PhoneState.CHATS.getOrDefault(selectedPartner, List.of());
            int curY = py + 52;
            int start = Math.max(0, msgs.size() - 7);
            for (int i = start; i < msgs.size(); i++) {
                PhoneState.ChatMessage m = msgs.get(i);
                int bubbleColor = m.fromMe() ? 0xFF1D4ED8 : 0xFF272A30;
                int bx = m.fromMe() ? px + 54 : px + 10;

                if (m.imageTexture() != null) {
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, m.imageTexture(),
                            bx, curY, 0.0f, 0.0f, 110, 62, 110, 62);
                    curY += 68;
                } else {
                    ctx.fill(bx, curY, bx + 132, curY + 18, bubbleColor);
                    ctx.drawTextWithShadow(textRenderer, m.text(), bx + 6, curY + 5, 0xFFFFFFFF);
                    curY += 22;
                }
            }
        }

        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
