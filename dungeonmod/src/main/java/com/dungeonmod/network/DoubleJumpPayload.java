package com.dungeonmod.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Demande client du double saut des Bottes de Mercure ; le serveur valide et applique. */
public record DoubleJumpPayload() implements CustomPayload {

    public static final CustomPayload.Id<DoubleJumpPayload> ID =
        new CustomPayload.Id<>(Identifier.of("dungeonmod", "double_jump"));

    public static final PacketCodec<RegistryByteBuf, DoubleJumpPayload> CODEC = PacketCodec.of(
        (value, buf) -> {},
        buf -> new DoubleJumpPayload()
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
