package com.animepowers.network;

import com.animepowers.power.TelekinesisPower;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server: "Ich habe die Telekinesis-Taste gedrueckt" (Block aufnehmen bzw. loslassen).
 * Enthaelt bewusst KEINE Daten: Ziel, Reichweite und Zustand bestimmt allein der Server.
 */
public class TelekinesisGrabPacket {

    public TelekinesisGrabPacket() {
    }

    public static void encode(TelekinesisGrabPacket msg, FriendlyByteBuf buf) {
    }

    public static TelekinesisGrabPacket decode(FriendlyByteBuf buf) {
        return new TelekinesisGrabPacket();
    }

    public static void handle(TelekinesisGrabPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                TelekinesisPower.onGrabKey(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
