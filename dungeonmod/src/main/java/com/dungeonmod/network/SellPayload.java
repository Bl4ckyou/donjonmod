package com.dungeonmod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Le client ne choisit que l'action (index d'offre ou -1/-2) ; la récompense est calculée serveur. */
public record SellPayload(int syncId, int tradeIndex) implements CustomPayload {
    public static final CustomPayload.Id<SellPayload> ID = new CustomPayload.Id<>(Identifier.of("dungeonmod", "sell"));
    public static final PacketCodec<PacketByteBuf, SellPayload> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeVarInt(value.syncId);
            buf.writeVarInt(value.tradeIndex);
        },
        buf -> new SellPayload(buf.readVarInt(), buf.readVarInt())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
