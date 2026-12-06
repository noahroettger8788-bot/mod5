package com.animepowers.power;

import com.animepowers.network.ModNetwork;
import com.animepowers.network.TelekinesisHoldPacket;
import com.animepowers.server.PowerManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Telekinesis: Toggle-Power (Taste G). Solange sie aktiv ist, schweben Bloecke um den Spieler (reine Client-Optik,
 * fuer alle sichtbar, siehe client/TelekinesisRenderer). Mit der eigenen Taste (Standard V) kann der Spieler einen
 * angepeilten Block "aufnehmen": Der Block schwebt als leuchtende Kopie vor ihm und folgt seiner Blickrichtung.
 * Erneutes Druecken laesst ihn los.
 *
 * Sicherheit der Welt: Dieser Code aendert NIE einen Block der Welt. Aufgenommen wird nur das Aussehen
 * (BlockState) des angepeilten Blocks; der echte Block bleibt unveraendert stehen. Es gibt keine Entities, die
 * aufgeraeumt werden muessten, und nichts, was dupliziert oder verloren gehen koennte.
 *
 * Server-autoritativ: Der Server prueft Taste, aktive Power, Zielblock (Raycast vom Spieler aus) und den
 * Halte-Zustand. Der Client bekommt pro Aufnehmen/Loslassen genau ein kleines Paket (TelekinesisHoldPacket).
 * Position und Bewegung der gehaltenen Kopie berechnet jeder Client selbst aus Blickrichtung und Spielerposition,
 * dafuer sind keine Positionspakete noetig.
 */
public final class TelekinesisPower extends Power {
    /** Cooldown nach dem Ausschalten (100 Ticks = 5 Sekunden). */
    public static final int COOLDOWN_TICKS = 100;
    /** Maximale Reichweite zum Aufnehmen in Bloecken. */
    public static final double REACH = 24.0D;
    /** Mindestabstand zwischen zwei Tastendruecken (Ticks), gegen Spam. */
    private static final int GRAB_DELAY_TICKS = 6;
    /** Entfernt sich der Spieler weiter als das vom Block, wird losgelassen. */
    private static final double MAX_HOLD_DISTANCE_SQR = 64.0D * 64.0D;
    /** Wie oft (Ticks) der Halte-Zustand auf Gueltigkeit geprueft wird. */
    private static final int VALIDATE_INTERVAL = 5;

    /** Was gerade gehalten wird: der Ort (nur zur Anzeige), das Aussehen und die Dimension. */
    private record Hold(BlockPos origin, BlockState state, ResourceKey<Level> dimension) {
    }

    // Nur Server-Thread. Eintraege verschwinden bei Deaktivierung, Logout, Tod, Login und Serverstopp.
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    private static final Map<UUID, Long> LAST_GRAB = new HashMap<>();

    public TelekinesisPower() {
        super("telekinesis", COOLDOWN_TICKS, true, 0xA45CFF);
    }

    // ------------------------------------------------------------ Power-Hooks

    @Override
    public void onActivate(ServerPlayer player) {
        clear(player.getUUID());
        player.level().playSound(null, player.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON,
                SoundSource.PLAYERS, 0.5F, 1.5F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.6F, 1.1F);
        player.displayClientMessage(Component.translatable("message.animepowers.telekinesis.hint",
                Component.keybind("key.animepowers.telekinesis_grab")), true);
    }

    @Override
    public void onDeactivate(ServerPlayer player, DeactivationReason reason) {
        // Die Clients beenden Orbit-Bloecke und gehaltenen Block selbst, sobald "Power aus" bei ihnen ankommt.
        clear(player.getUUID());
        if (!reason.isQuiet()) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.PLAYERS, 0.5F, 1.7F);
        }
    }

    @Override
    public void onServerTick(ServerPlayer player) {
        Hold hold = HOLDS.get(player.getUUID());
        if (hold == null || player.tickCount % VALIDATE_INTERVAL != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        boolean valid = level.dimension() == hold.dimension()
                && player.distanceToSqr(Vec3.atCenterOf(hold.origin())) <= MAX_HOLD_DISTANCE_SQR
                && level.isLoaded(hold.origin())
                && level.getBlockState(hold.origin()) == hold.state();
        if (!valid) {
            release(player, false); // Block wurde abgebaut/veraendert, anderer Ort oder zu weit weg
        }
    }

    @Override
    public void onLogin(ServerPlayer player) {
        clear(player.getUUID());
    }

    // ------------------------------------------------------------ Aufnehmen / Loslassen

    /** Eigene Taste (TelekinesisGrabPacket): haelt etwas -> loslassen, sonst angepeilten Block aufnehmen. */
    public static void onGrabKey(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!(PowerManager.getActivePower(player) instanceof TelekinesisPower)) {
            return;
        }
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        Long last = LAST_GRAB.get(id);
        if (last != null && now - last < GRAB_DELAY_TICKS) {
            return;
        }
        LAST_GRAB.put(id, now);

        if (HOLDS.containsKey(id)) {
            release(player, true);
            return;
        }

        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(REACH));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("message.animepowers.telekinesis.no_target"), true);
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        // Nur normale sichtbare Bloecke: keine Luft, keine Fluessigkeiten, keine Block-Entities (Truhen, Schilder, ...)
        if (state.isAir() || state.getRenderShape() != RenderShape.MODEL || state.hasBlockEntity()) {
            player.displayClientMessage(Component.translatable("message.animepowers.telekinesis.not_possible"), true);
            return;
        }

        HOLDS.put(id, new Hold(pos.immutable(), state, level.dimension()));
        broadcast(player, true, state, pos);
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.9F, 0.7F);
    }

    /** Beendet das Halten (falls aktiv) und sagt es allen Zuschauern. Die Welt bleibt dabei unberuehrt. */
    private static void release(ServerPlayer player, boolean sound) {
        Hold hold = HOLDS.remove(player.getUUID());
        if (hold == null) {
            return;
        }
        broadcast(player, false, hold.state(), hold.origin());
        if (sound) {
            player.serverLevel().playSound(null, hold.origin(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                    SoundSource.PLAYERS, 0.8F, 0.9F);
        }
    }

    // ------------------------------------------------------------ Netzwerk und Aufraeumen

    private static void broadcast(ServerPlayer player, boolean holding, BlockState state, BlockPos pos) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new TelekinesisHoldPacket(player.getUUID(), holding, Block.getId(state), pos));
    }

    /** Ein Zuschauer sieht einen Spieler neu: laufenden Halte-Zustand mitschicken (aufgerufen von TelekinesisEvents). */
    public static void sendHoldTo(ServerPlayer viewer, ServerPlayer holder) {
        Hold hold = HOLDS.get(holder.getUUID());
        if (hold != null) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
                    new TelekinesisHoldPacket(holder.getUUID(), true, Block.getId(hold.state()), hold.origin()));
        }
    }

    private static void clear(UUID id) {
        HOLDS.remove(id);
        LAST_GRAB.remove(id);
    }

    /** Alles vergessen (Serverstopp: im Einzelspieler lebt die JVM weiter). */
    public static void clearAll() {
        HOLDS.clear();
        LAST_GRAB.clear();
    }
}
