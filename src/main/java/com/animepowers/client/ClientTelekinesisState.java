package com.animepowers.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Clientseitiger Zustand von Telekinesis fuer alle sichtbaren Spieler: ob die Power aktiv ist (Fade fuer die
 * Aktivierungs-/Deaktivierungsanimation), die Zeit fuer die Orbit-Bewegung und ein evtl. gehaltener Block.
 * Der Server sagt nur "Power an/aus" (PowerStatePacket) und "Block gehalten/losgelassen" (TelekinesisHoldPacket);
 * Bewegung, Glaettung und Partikel sind reine Optik. Wird jeden Client-Tick aktualisiert.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientTelekinesisState {
    private static final float FADE_IN_STEP = 0.07F;   // ca. 14 Ticks Aktivierung
    private static final float FADE_OUT_STEP = 0.09F;  // ca. 11 Ticks Deaktivierung
    /** Abstand des gehaltenen Blocks vor den Augen und wie weit er unter die Blickrichtung haengt (Bloecke). */
    private static final double HOLD_DISTANCE = 3.0D;
    private static final double HOLD_DROP = 0.55D;
    /** Wie schnell der gehaltene Block seinem Ziel folgt (Anteil des Restwegs pro Tick; kleiner = weicher). */
    private static final double FOLLOW = 0.28D;
    /** Weiter entfernte Spieler bekommen keine Partikel (Performance). */
    private static final double EFFECT_RANGE_SQR = 40.0D * 40.0D;

    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.62F, 0.25F, 1.0F), 1.0F);
    private static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(0.85F, 0.55F, 1.0F), 0.8F);

    /** Ein vom Spieler gehaltener Block (nur die leuchtende Kopie; die Welt bleibt unveraendert). */
    public static final class Held {
        public final BlockState state;
        public final BlockPos origin;
        public Vec3 pos;
        public Vec3 posO;
        public float scale = 0.3F;
        public float scaleO = 0.3F;
        public float spin;
        public float spinO;
        public boolean releasing;
        int age;
        int releaseAge;

        Held(BlockState state, BlockPos origin) {
            this.state = state;
            this.origin = origin;
            this.pos = Vec3.atCenterOf(origin);
            this.posO = this.pos;
        }
    }

    public static final class Anim {
        public boolean active;
        public float fade;
        public float fadeO;
        public int age;
        public final int seed;
        public Held held;

        Anim(UUID id) {
            this.seed = id.hashCode();
        }
    }

    private static final Map<UUID, Anim> ANIMS = new HashMap<>();
    private static final Map<UUID, Anim> VIEW = Collections.unmodifiableMap(ANIMS);
    private static final float[] TMP = new float[6];

    private ClientTelekinesisState() {
    }

    public static Map<UUID, Anim> all() {
        return VIEW;
    }

    /** Vom PowerStatePacket ueber ClientPowerVisuals aufgerufen (Client-Thread). */
    public static void setActive(UUID id, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player player = level == null ? null : level.getPlayerByUUID(id);
        Anim anim = ANIMS.get(id);
        if (active) {
            if (anim == null) {
                anim = new Anim(id);
                ANIMS.put(id, anim);
            }
            if (!anim.active) {
                anim.active = true;
                if (player != null) {
                    burst(level, player, true);
                }
            }
        } else if (anim != null && anim.active) {
            anim.active = false;
            if (player != null) {
                burst(level, player, false);
            }
        }
    }

    /** Vom TelekinesisHoldPacket aufgerufen (Client-Thread). */
    public static void setHeld(UUID id, boolean holding, BlockState state, BlockPos origin) {
        Anim anim = ANIMS.get(id);
        if (holding) {
            if (state.isAir()) {
                return;
            }
            if (anim == null) {
                anim = new Anim(id);
                ANIMS.put(id, anim);
            }
            anim.held = new Held(state, origin);
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null) {
                Vec3 c = Vec3.atCenterOf(origin);
                RandomSource rnd = level.random;
                for (int k = 0; k < 10; k++) {
                    level.addParticle(k % 2 == 0 ? VIOLET : LILAC, c.x + (rnd.nextDouble() - 0.5D) * 0.9D,
                            c.y + (rnd.nextDouble() - 0.5D) * 0.9D, c.z + (rnd.nextDouble() - 0.5D) * 0.9D,
                            0.0D, 0.06D, 0.0D);
                }
            }
        } else if (anim != null && anim.held != null) {
            anim.held.releasing = true;
        }
    }

    public static void clear() {
        ANIMS.clear();
    }

    /** Einmal pro Client-Tick, nicht waehrend der Pause. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ANIMS.clear();
            return;
        }
        Iterator<Map.Entry<UUID, Anim>> it = ANIMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Anim> entry = it.next();
            Anim anim = entry.getValue();
            Player player = level.getPlayerByUUID(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }

            anim.fadeO = anim.fade;
            anim.fade = Mth.clamp(anim.fade + (anim.active ? FADE_IN_STEP : -FADE_OUT_STEP), 0.0F, 1.0F);
            anim.age++;

            Held held = anim.held;
            if (held != null) {
                tickHeld(level, player, anim, held);
            }

            if (!anim.active && anim.fade <= 0.0F && anim.held == null) {
                it.remove();
                continue;
            }

            if (!player.isInvisible() && !player.isSpectator() && mc.player != null
                    && player.distanceToSqr(mc.player) <= EFFECT_RANGE_SQR) {
                ambient(level, player, anim);
            }
        }
    }

    private static void tickHeld(ClientLevel level, Player player, Anim anim, Held held) {
        held.posO = held.pos;
        held.scaleO = held.scale;
        held.spinO = held.spin;
        held.spin += 1.6F;
        held.age++;
        if (!anim.active) {
            held.releasing = true; // Power aus: Block geht zurueck
        }
        if (!held.releasing) {
            Vec3 target = holdTarget(player);
            held.pos = held.pos.add(target.subtract(held.pos).scale(FOLLOW));
            held.scale += (1.0F - held.scale) * 0.2F;
        } else {
            held.releaseAge++;
            Vec3 home = Vec3.atCenterOf(held.origin);
            held.pos = held.pos.add(home.subtract(held.pos).scale(0.3D));
            held.scale = Math.max(0.0F, held.scale - 0.09F);
            if (held.scale <= 0.02F || held.releaseAge > 25) {
                dissolve(level, held);
                anim.held = null;
            }
        }
    }

    /** Wo der gehaltene Block hingehoert: vor den Augen in Blickrichtung, etwas tiefer, damit er nicht die Sicht verdeckt. */
    private static Vec3 holdTarget(Player player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        return eye.add(look.scale(HOLD_DISTANCE)).add(0.0D, -HOLD_DROP, 0.0D);
    }

    private static void dissolve(ClientLevel level, Held held) {
        RandomSource rnd = level.random;
        Vec3 c = Vec3.atCenterOf(held.origin);
        for (int k = 0; k < 8; k++) {
            level.addParticle(k % 2 == 0 ? VIOLET : LILAC, c.x + (rnd.nextDouble() - 0.5D) * 0.8D,
                    c.y + (rnd.nextDouble() - 0.5D) * 0.8D, c.z + (rnd.nextDouble() - 0.5D) * 0.8D, 0.0D, 0.04D, 0.0D);
        }
        level.addParticle(ParticleTypes.WITCH, c.x, c.y + 0.3D, c.z, 0.0D, 0.0D, 0.0D);
    }

    /** Einmaliger Burst beim Aktivieren (Ring nach aussen) bzw. Deaktivieren (nach innen). Wenige Partikel. */
    private static void burst(ClientLevel level, Player player, boolean activating) {
        RandomSource rnd = level.random;
        int count = 20;
        for (int k = 0; k < count; k++) {
            double a = k * (Math.PI * 2.0D / count);
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            double r = activating ? 0.3D : 1.3D;
            double speed = activating ? 0.12D : -0.10D;
            level.addParticle(k % 2 == 0 ? VIOLET : LILAC, player.getX() + cos * r,
                    player.getY() + 0.15D + rnd.nextDouble() * 0.4D, player.getZ() + sin * r,
                    cos * speed, activating ? 0.07D : 0.02D, sin * speed);
        }
        for (int k = 0; k < 6; k++) {
            level.addParticle(ParticleTypes.WITCH, player.getX() + (rnd.nextDouble() - 0.5D) * 1.0D,
                    player.getY() + rnd.nextDouble() * 1.8D, player.getZ() + (rnd.nextDouble() - 0.5D) * 1.0D,
                    0.0D, 0.0D, 0.0D);
        }
    }

    /** Dauerhafte Effekte: wenige violette Partikel und Steinbrocken an den schwebenden Bloecken. */
    private static void ambient(ClientLevel level, Player player, Anim anim) {
        RandomSource rnd = level.random;
        double bx = player.getX();
        double by = player.getY();
        double bz = player.getZ();
        float time = anim.age;

        if (anim.fade > 0.5F) {
            if (anim.age % 2 == 0) {
                int i = (anim.age / 2) % TelekinesisOrbit.BLOCKS;
                TelekinesisOrbit.block(i, time, anim.seed, anim.fade, TMP);
                level.addParticle(VIOLET, bx + TMP[0] + (rnd.nextDouble() - 0.5D) * 0.3D, by + TMP[1] + (rnd.nextDouble() - 0.5D) * 0.3D,
                        bz + TMP[2] + (rnd.nextDouble() - 0.5D) * 0.3D, 0.0D, 0.01D, 0.0D);
            }
            if (anim.age % 6 == 0) {
                int i = rnd.nextInt(TelekinesisOrbit.BLOCKS);
                TelekinesisOrbit.block(i, time, anim.seed, anim.fade, TMP);
                level.addParticle(ParticleTypes.WITCH, bx + TMP[0], by + TMP[1], bz + TMP[2], 0.0D, 0.0D, 0.0D);
            }
            if (anim.age % 9 == 0) {
                int i = rnd.nextInt(TelekinesisOrbit.BLOCKS);
                TelekinesisOrbit.block(i, time, anim.seed, anim.fade, TMP);
                // kleiner Steinbrocken, der von einem Block abbroeckelt und sanft nach unten sinkt
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, TelekinesisOrbit.blockState(anim.seed, i)),
                        bx + TMP[0], by + TMP[1] - 0.1D, bz + TMP[2], 0.0D, -0.02D, 0.0D);
            }
        }

        Held held = anim.held;
        if (held != null && !held.releasing) {
            Vec3 p = held.pos;
            level.addParticle(anim.age % 2 == 0 ? VIOLET : LILAC, p.x + (rnd.nextDouble() - 0.5D) * 0.7D,
                    p.y + (rnd.nextDouble() - 0.5D) * 0.7D, p.z + (rnd.nextDouble() - 0.5D) * 0.7D, 0.0D, 0.0D, 0.0D);
            if (anim.age % 7 == 0) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, held.state),
                        p.x + (rnd.nextDouble() - 0.5D) * 0.5D, p.y - 0.3D, p.z + (rnd.nextDouble() - 0.5D) * 0.5D,
                        0.0D, -0.03D, 0.0D);
            }
        }
    }
}
