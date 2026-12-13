package dev.phonemod.client;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record PhonePayload(byte[] data) implements CustomPayload {

    public static final CustomPayload.Id<PhonePayload> ID =
            new CustomPayload.Id<>(Identifier.of("phonemod", "main"));

    // Rohe Bytes ohne zusätzliches Längenpräfix für Paper Plugin Messaging.
    public static final PacketCodec<RegistryByteBuf, PhonePayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeBytes(value.data),
            buf -> {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new PhonePayload(bytes);
            }
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
