package com.shadowslice.autotntcart;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public record TriggerPayload(BlockPos pos) implements CustomPayload {
    public static final Id<TriggerPayload> ID = new Id<>(Identifier.of("autotntcart", "trigger"));
    public static final PacketCodec<RegistryByteBuf, TriggerPayload> CODEC =
        BlockPos.PACKET_CODEC.xmap(TriggerPayload::new, TriggerPayload::pos).cast();
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
