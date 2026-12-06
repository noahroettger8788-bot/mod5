package com.animepowers.client;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Reine Mathematik der schwebenden Bloecke um einen Spieler. Alles ist eine Funktion von Zeit, Spieler-Seed und Fade
 * (0..1: Aktivierung bzw. Deaktivierung), daher braucht es weder Netzwerk noch gespeicherte Positionen, und jeder
 * Client berechnet fuer jeden Spieler dasselbe. Renderer und Partikel benutzen dieselben Funktionen.
 *
 * Ergebnis-Array: [0..2] Versatz zu den Fuessen des Spielers (x, y, z), [3] Kantenlaenge, [4] Drehung um Y (Grad),
 * [5] Drehung um X (Grad).
 */
@OnlyIn(Dist.CLIENT)
public final class TelekinesisOrbit {
    // ------------------------------------------------------------ Einstellbare Werte
    public static final int BLOCKS = 6;
    public static final int FRAGMENTS = 9;
    /** Umlaufgeschwindigkeit der grossen Bloecke in Bogenmass pro Tick (0.028 = ein Umlauf in ca. 11 Sekunden). */
    private static final float ORBIT_SPEED = 0.028F;
    /** Drehgeschwindigkeit der Bloecke um sich selbst in Grad pro Tick (Grundwert). */
    private static final float SPIN_SPEED = 1.1F;

    private static final BlockState[] ORBIT_STATES = {
            Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.DEEPSLATE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(),
            Blocks.AMETHYST_BLOCK.defaultBlockState(), Blocks.TUFF.defaultBlockState()
    };
    private static final BlockState[] FRAGMENT_STATES = {
            Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.DEEPSLATE.defaultBlockState()
    };

    private TelekinesisOrbit() {
    }

    public static BlockState blockState(int seed, int i) {
        return ORBIT_STATES[Math.floorMod(seed + i, ORBIT_STATES.length)];
    }

    public static BlockState fragmentState(int seed, int j) {
        return FRAGMENT_STATES[Math.floorMod(seed + j * 7, FRAGMENT_STATES.length)];
    }

    /** Sanftes Ein-/Ausblenden (easeOutCubic). */
    public static float ease(float fade) {
        float f = 1.0F - Mth.clamp(fade, 0.0F, 1.0F);
        return 1.0F - f * f * f;
    }

    /** Grosser Block Nr. i (0 .. BLOCKS-1). */
    public static void block(int i, float time, int seed, float fade, float[] out) {
        float e = ease(fade);
        float h = rand(seed, i);
        float dir = (i % 2 == 0) ? 1.0F : -0.8F;
        // Radius atmet leicht, waechst beim Aktivieren aus der Mitte
        float radius = (1.05F + 0.40F * frac(i * 0.618F + h * 0.3F))
                * (1.0F + 0.10F * Mth.sin(time * 0.031F + i * 1.9F)) * (0.25F + 0.75F * e);
        // beim Ein-/Ausblenden zusaetzlich spiralfoermig mitdrehen
        float angle = h * Mth.TWO_PI + time * ORBIT_SPEED * dir * (0.8F + 0.1F * i) + (1.0F - e) * 5.0F;
        float height = (0.35F + 1.50F * frac(i * 0.381F + 0.17F)) * e + 0.12F * Mth.sin(time * 0.045F + i * 2.1F);
        out[0] = Mth.cos(angle) * radius;
        out[1] = height;
        out[2] = Mth.sin(angle) * radius;
        out[3] = (0.26F + 0.12F * frac(i * 0.73F + 0.1F)) * e;
        out[4] = time * (SPIN_SPEED + 0.3F * i) * dir + h * 360.0F;
        out[5] = time * (0.7F + 0.2F * i) + h * 90.0F;
    }

    /** Kleines Steinfragment Nr. j (0 .. FRAGMENTS-1): kleiner, schneller, andere Abstaende. */
    public static void fragment(int j, float time, int seed, float fade, float[] out) {
        float e = ease(fade);
        float h = rand(seed, 100 + j);
        float dir = (j % 3 == 0) ? -1.0F : 1.0F;
        float radius = (0.65F + 1.05F * frac(j * 0.447F + h * 0.5F)) * (0.2F + 0.8F * e);
        float angle = h * Mth.TWO_PI + time * 0.055F * dir * (0.8F + 0.05F * j) + (1.0F - e) * 7.0F;
        float height = (0.20F + 1.85F * frac(j * 0.293F + 0.31F)) * e + 0.10F * Mth.sin(time * 0.09F + j * 1.7F);
        out[0] = Mth.cos(angle) * radius;
        out[1] = height;
        out[2] = Mth.sin(angle) * radius;
        out[3] = (0.06F + 0.05F * frac(j * 0.57F + 0.2F)) * e;
        out[4] = time * (4.0F + j) * dir;
        out[5] = time * (3.0F + 0.5F * j);
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    /** Einfacher, deterministischer Zufallswert 0..1 aus Seed und Index. */
    private static float rand(int seed, int i) {
        int h = (seed + i * 0x9E3779B1) * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0xC2B2AE35;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535.0F;
    }
}
