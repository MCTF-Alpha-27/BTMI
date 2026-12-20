package com.btmi.network;

import com.btmi.BTMI;
import com.btmi.client.DashCleaveClientAnimations;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DashCleaveAnimPayload(boolean landing) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DashCleaveAnimPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "dash_cleave_anim"));

    public static final StreamCodec<FriendlyByteBuf, DashCleaveAnimPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBoolean(payload.landing),
            buffer -> new DashCleaveAnimPayload(buffer.readBoolean()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DashCleaveAnimPayload payload, IPayloadContext context) {
        context.enqueueWork(DashCleaveClientAnimations::play);
    }
}
