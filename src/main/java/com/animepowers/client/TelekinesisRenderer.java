package com.animepowers.client;

import com.animepowers.AnimePowers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;

/**
 * Zeichnet alle Telekinesis-Objekte direkt in der Welt (RenderLevelStageEvent, nach den Entities):
 * die schwebenden Bloecke und Steinfragmente um jeden Spieler und den gehaltenen Block.
 * Das sind reine Zeichnungen (Block-Modell + selbst berechnete leuchtende lila Huelle), es gibt keine Entities und
 * keine Welt-Aenderungen, also nichts, was aufgeraeumt werden muesste. Funktioniert auch fuer den eigenen Spieler in
 * der Ego-Ansicht, in der Vanilla den eigenen Spieler nicht zeichnet.
 * Zwei Durchgaenge: erst alle undurchsichtigen Bloecke, dann alle durchscheinenden Huellen (richtige Mischung).
 */
@Mod.EventBusSubscriber(modid = AnimePowers.MOD_ID, value = Dist.CLIENT)
public final class TelekinesisRenderer {
    public static final ResourceLocation TEXTURE =
            new ResourceLocation(AnimePowers.MOD_ID, "textures/entity/telekinesis_energy.png");

    // ------------------------------------------------------------ Einstellbare Werte
    /** Groesse des gehaltenen Blocks (Kantenlaenge in Bloecken). */
    private static final float HELD_SIZE = 0.85F;
    /** Huelle ist um diesen Faktor groesser als der Block. */
    private static final float SHELL_FACTOR = 1.16F;
    /** Weiter entfernte Spieler werden nicht gezeichnet. */
    private static final double RENDER_RANGE_SQR = 64.0D * 64.0D;

    private static final float[] TMP = new float[6];

    private TelekinesisRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Map<UUID, ClientTelekinesisState.Anim> anims = ClientTelekinesisState.all();
        if (anims.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drewSomething = false;
        for (int pass = 0; pass < 2; pass++) {
            boolean shell = pass == 1;
            for (Map.Entry<UUID, ClientTelekinesisState.Anim> entry : anims.entrySet()) {
                Player player = level.getPlayerByUUID(entry.getKey());
                if (player == null || player.isInvisible() || player.isSpectator()) {
                    continue;
                }
                drewSomething |= drawPlayer(event, mc, buffers, player, entry.getValue(), shell);
            }
            if (drewSomething) {
                buffers.endBatch(); // Bloecke zuerst vollstaendig zeichnen, dann die Huellen darueber
            }
        }
    }

    private static boolean drawPlayer(RenderLevelStageEvent event, Minecraft mc, MultiBufferSource.BufferSource buffers,
                                      Player player, ClientTelekinesisState.Anim anim, boolean shell) {
        float partial = event.getPartialTick();
        Vec3 cam = event.getCamera().getPosition();
        double px = Mth.lerp(partial, player.xo, player.getX());
        double py = Mth.lerp(partial, player.yo, player.getY());
        double pz = Mth.lerp(partial, player.zo, player.getZ());
        double dx = px - cam.x;
        double dy = py - cam.y;
        double dz = pz - cam.z;
        if (dx * dx + dy * dy + dz * dz > RENDER_RANGE_SQR) {
            return false;
        }
        if (!event.getFrustum().isVisible(new AABB(px - 4.5D, py - 1.5D, pz - 4.5D, px + 4.5D, py + 4.5D, pz + 4.5D))) {
            return false;
        }

        float fade = Mth.lerp(partial, anim.fadeO, anim.fade);
        float time = anim.age + partial;
        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
        PoseStack ps = event.getPoseStack();
        boolean drew = false;

        if (fade > 0.01F) {
            ps.pushPose();
            ps.translate(dx, dy, dz);
            for (int i = 0; i < TelekinesisOrbit.BLOCKS; i++) {
                TelekinesisOrbit.block(i, time, anim.seed, fade, TMP);
                drawCube(ps, buffers, dispatcher, TelekinesisOrbit.blockState(anim.seed, i), shell,
                        TMP[0], TMP[1], TMP[2], TMP[3], TMP[4], TMP[5], fade);
            }
            if (!shell) {
                for (int j = 0; j < TelekinesisOrbit.FRAGMENTS; j++) {
                    TelekinesisOrbit.fragment(j, time, anim.seed, fade, TMP);
                    drawCube(ps, buffers, dispatcher, TelekinesisOrbit.fragmentState(anim.seed, j), false,
                            TMP[0], TMP[1], TMP[2], TMP[3], TMP[4], TMP[5], fade);
                }
            }
            ps.popPose();
            drew = true;
        }

        ClientTelekinesisState.Held held = anim.held;
        if (held != null) {
            float scale = Mth.lerp(partial, held.scaleO, held.scale);
            if (scale > 0.01F) {
                Vec3 p = new Vec3(Mth.lerp(partial, held.posO.x, held.pos.x), Mth.lerp(partial, held.posO.y, held.pos.y),
                        Mth.lerp(partial, held.posO.z, held.pos.z));
                float bob = Mth.sin(time * 0.12F) * 0.05F;
                float spin = Mth.lerp(partial, held.spinO, held.spin);
                ps.pushPose();
                ps.translate(p.x - cam.x, p.y - cam.y + bob, p.z - cam.z);
                drawCube(ps, buffers, dispatcher, held.state, shell, 0.0F, 0.0F, 0.0F, HELD_SIZE * scale,
                        spin, spin * 0.35F + 12.0F, Math.min(1.0F, scale));
                if (!shell) {
                    // vier kleine Fragmente umkreisen den gehaltenen Block
                    for (int j = 0; j < 4; j++) {
                        float a = time * 0.09F + j * Mth.HALF_PI;
                        drawCube(ps, buffers, dispatcher, TelekinesisOrbit.fragmentState(anim.seed, j), false,
                                Mth.cos(a) * 0.8F * scale, Mth.sin(a * 1.3F) * 0.25F, Mth.sin(a) * 0.8F * scale,
                                0.09F * scale, time * 5.0F, time * 3.0F, 1.0F);
                    }
                }
                ps.popPose();
                drew = true;
            }
        }
        return drew;
    }

    /**
     * Ein Wuerfel um (x, y, z) relativ zum aktuellen PoseStack: im ersten Durchgang das Block-Modell, im zweiten die
     * leuchtende Huelle. Leuchtend = volle Helligkeit, damit die Bloecke wie Energie wirken.
     */
    private static void drawCube(PoseStack ps, MultiBufferSource.BufferSource buffers, BlockRenderDispatcher dispatcher,
                                 BlockState state, boolean shell, float x, float y, float z, float size,
                                 float spinY, float spinX, float alpha) {
        if (size <= 0.005F) {
            return;
        }
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(Axis.YP.rotationDegrees(spinY));
        ps.mulPose(Axis.XP.rotationDegrees(spinX));
        ps.scale(size, size, size);
        if (!shell) {
            ps.translate(-0.5F, -0.5F, -0.5F); // Block-Modelle gehen von 0 bis 1
            dispatcher.renderSingleBlock(state, ps, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        } else {
            ps.scale(SHELL_FACTOR, SHELL_FACTOR, SHELL_FACTOR);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
            shellCube(vc, ps, 0.62F * Mth.clamp(alpha, 0.0F, 1.0F));
        }
        ps.popPose();
    }

    /** Einheitswuerfel um den Ursprung (Kantenlaenge 1), 6 Flaechen, beidseitig sichtbar. */
    private static void shellCube(VertexConsumer vc, PoseStack ps, float alpha) {
        PoseStack.Pose last = ps.last();
        Matrix4f m = last.pose();
        Matrix3f n = last.normal();
        float h = 0.5F;
        quad(vc, m, n, 0, 1, 0, -h, h, -h, -h, h, h, h, h, h, h, h, -h, alpha);
        quad(vc, m, n, 0, -1, 0, -h, -h, h, -h, -h, -h, h, -h, -h, h, -h, h, alpha);
        quad(vc, m, n, 1, 0, 0, h, -h, -h, h, h, -h, h, h, h, h, -h, h, alpha);
        quad(vc, m, n, -1, 0, 0, -h, -h, h, -h, h, h, -h, h, -h, -h, -h, -h, alpha);
        quad(vc, m, n, 0, 0, 1, -h, -h, h, h, -h, h, h, h, h, -h, h, h, alpha);
        quad(vc, m, n, 0, 0, -1, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, alpha);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float alpha) {
        vertex(vc, m, n, nx, ny, nz, x0, y0, z0, 0.0F, 0.0F, alpha);
        vertex(vc, m, n, nx, ny, nz, x1, y1, z1, 0.0F, 1.0F, alpha);
        vertex(vc, m, n, nx, ny, nz, x2, y2, z2, 1.0F, 1.0F, alpha);
        vertex(vc, m, n, nx, ny, nz, x3, y3, z3, 1.0F, 0.0F, alpha);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float nx, float ny, float nz,
                               float x, float y, float z, float u, float v, float alpha) {
        vc.vertex(m, x, y, z)
                .color(0.80F, 0.55F, 1.0F, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(n, nx, ny, nz)
                .endVertex();
    }
}
