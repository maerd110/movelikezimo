package com.movelikezimo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class SlideNetwork {
    private static final String VERSION = "7";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(MovelikeZimo.ID, "slide"), () -> VERSION, VERSION::equals, VERSION::equals);

    private record Request(int sequence, boolean start) {}
    private record ProneRequest(int sequence, boolean down, boolean crouch) {}
    record Status(int entity, int sequence, boolean active, boolean prone, int proneSteps, boolean crouchedStart, boolean started) {}

    private SlideNetwork() {}

    static void register() {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.sequence());
                    buffer.writeBoolean(message.start());
                })
                .decoder(buffer -> new Request(buffer.readVarInt(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    var sender = context.get().getSender();
                    if (sender != null) SlideServer.request(sender, message.sequence(), message.start());
                }).add();
        CHANNEL.messageBuilder(Status.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.entity());
                    buffer.writeVarInt(message.sequence());
                    buffer.writeBoolean(message.active());
                    buffer.writeBoolean(message.prone());
                    buffer.writeByte(message.proneSteps());
                    buffer.writeBoolean(message.crouchedStart());
                    buffer.writeBoolean(message.started());
                })
                .decoder(buffer -> new Status(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                        buffer.readBoolean(), buffer.readUnsignedByte(), buffer.readBoolean(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> SlideClient.receive(message))).add();
        CHANNEL.messageBuilder(ProneRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.sequence());
                    buffer.writeBoolean(message.down());
                    buffer.writeBoolean(message.crouch());
                })
                .decoder(buffer -> new ProneRequest(buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    var sender = context.get().getSender();
                    if (sender != null) SlideServer.requestProne(sender, message.sequence(), message.down(), message.crouch());
                }).add();
    }

    static void request(int sequence, boolean start) {
        CHANNEL.sendToServer(new Request(sequence, start));
    }

    static void requestProne(int sequence, boolean down, boolean crouch) {
        CHANNEL.sendToServer(new ProneRequest(sequence, down, crouch));
    }

    static void publish(ServerPlayer player) {
        publish(player, false);
    }

    static void publish(ServerPlayer player, boolean started) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), status(player, started));
    }

    static void reply(ServerPlayer recipient, ServerPlayer target) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> recipient), status(target, false));
    }

    private static Status status(ServerPlayer player, boolean started) {
        var state = SlideState.get(player);
        return new Status(player.getId(), state.sequence, state.active,
                state.prone.down(), state.prone.steps(), state.prone.crouchedStart(), started);
    }
}
