package com.animepowers.network;

import com.animepowers.client.ClientTelekinesisState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server -> Client (alle, die den Spieler sehen, und er selbst): Ein Spieler hat mit Telekinesis einen Block
 * aufgenommen oder losgelassen. Kommt nur bei Aufnehmen/Loslassen (selten), die Bewegung berechnet der Client selbst.
 * Der Block wird als BlockState-ID uebertragen (wie Vanilla es bei Block-Ereignissen tut).
 */
public class TelekinesisHoldPacket {
    private final UUID playerId;
    private final boolean holding;
    private final int stateId;
    private final long origin;

    public TelekinesisHoldPacket(UUID playerId, boolean holding, int stateId, BlockPos origin) {
        this(playerId, holding, stateId, origin.asLong());
    }

    private TelekinesisHoldPacket(UUID playerId, boolean holding, int stateId, long origin) {
        this.playerId = playerId;
        this.holding = holding;
        this.stateId = stateId;
        this.origin = origin;
    }

    public static void encode(TelekinesisHoldPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.playerId);
        buf.writeBoolean(msg.holding);
        buf.writeVarInt(msg.stateId);
        buf.writeLong(msg.origin);
    }

    public static TelekinesisHoldPacket decode(FriendlyByteBuf buf) {
        return new TelekinesisHoldPacket(buf.readUUID(), buf.readBoolean(), buf.readVarInt(), buf.readLong());
    }

    public static void handle(TelekinesisHoldPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientTelekinesisState.setHeld(msg.playerId, msg.holding,
                        Block.stateById(msg.stateId), BlockPos.of(msg.origin))));
        ctx.setPacketHandled(true);
    }
}
