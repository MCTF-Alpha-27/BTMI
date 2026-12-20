package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.CalamityWave;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class CalamityWaveRenderer extends EntityRenderer<CalamityWave> {
    private static final ResourceLocation TSUNAMI_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/calamity_tsunami.png");
    private static final ResourceLocation AVALANCHE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/calamity_avalanche.png");
    private static final ResourceLocation LANDSLIDE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/calamity_landslide.png");
    private static final ResourceLocation SANDSTORM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/calamity_sandstorm.png");

    public CalamityWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(CalamityWave entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(CalamityWave entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        int kind = entity.kind();
        if (kind == CalamityWave.SANDSTORM) {
            renderSandstorm(entity, partialTick, pose, buffer);
        } else if (kind == CalamityWave.TSUNAMI || kind == CalamityWave.AVALANCHE
                || kind == CalamityWave.LANDSLIDE) {
            renderCurtain(entity, partialTick, pose, buffer);
        }
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private static float fade(CalamityWave entity) {
        float progress = Mth.clamp(entity.progress(), 0.0F, 1.0F);
        float alpha = Mth.clamp(progress * 10.0F, 0.0F, 1.0F);
        if (progress > 0.82F) {
            alpha *= Mth.clamp((1.0F - progress) / 0.18F, 0.0F, 1.0F);
        }
        return alpha;
    }

    private static void renderCurtain(CalamityWave entity, float partialTick, PoseStack pose,
                                      MultiBufferSource buffer) {
        float alpha = fade(entity);
        if (alpha <= 0.01F) {
            return;
        }
        ResourceLocation texture = switch (entity.kind()) {
            case CalamityWave.TSUNAMI -> TSUNAMI_TEXTURE;
            case CalamityWave.AVALANCHE -> AVALANCHE_TEXTURE;
            default -> LANDSLIDE_TEXTURE;
        };
        Vec3 dir = flatDirection(entity);
        float dirX = (float) dir.x;
        float dirZ = (float) dir.z;
        float sideX = -dirZ;
        float sideZ = dirX;
        float width = Math.max(0.6F, entity.halfWidth());
        float height = Math.max(0.5F, entity.height());
        float age = entity.tickCount + partialTick;
        float phase = age * 0.22F + entity.getId() * 0.7F;
        float curlScale = entity.kind() == CalamityWave.TSUNAMI ? 0.95F
                : entity.kind() == CalamityWave.AVALANCHE ? 0.6F : 0.45F;
        int segments = 20;
        int rows = 3;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(texture));
        Matrix4f matrix = pose.last().pose();
        int colorAlpha = (int) (alpha * 255.0F);

        float[][] columns = new float[segments + 1][rows * 3];
        for (int i = 0; i <= segments; i++) {
            float u = i / (float) segments;
            float s = Mth.lerp(u, -width, width);
            float profile = 0.72F + 0.28F * Mth.cos((u * 2.0F - 1.0F) * (float) (Math.PI * 0.5D));
            float wobble = Mth.sin(s * 0.9F + phase) * 0.07F * height
                    + Mth.sin(s * 2.1F - phase * 1.3F) * 0.04F * height;
            float top = Math.max(0.4F, height * profile + wobble);
            float curl = curlScale * (0.35F + 0.65F * profile)
                    + Mth.sin(phase * 0.8F + s * 0.4F) * 0.08F;
            float bx = sideX * s;
            float bz = sideZ * s;
            columns[i][0] = bx;
            columns[i][1] = -1.3F;
            columns[i][2] = bz;
            columns[i][3] = bx + dirX * curl * 0.22F;
            columns[i][4] = top * 0.5F;
            columns[i][5] = bz + dirZ * curl * 0.22F;
            columns[i][6] = bx + dirX * curl;
            columns[i][7] = top;
            columns[i][8] = bz + dirZ * curl;
        }
        float[] vs = {1.0F, 0.48F, 0.0F};
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float[] c0 = columns[i];
            float[] c1 = columns[i + 1];
            for (int r = 0; r < rows - 1; r++) {
                int o0 = r * 3;
                int o1 = (r + 1) * 3;
                vertex(consumer, matrix, c0[o0], c0[o0 + 1], c0[o0 + 2], u0, vs[r], colorAlpha);
                vertex(consumer, matrix, c0[o1], c0[o1 + 1], c0[o1 + 2], u0, vs[r + 1], colorAlpha);
                vertex(consumer, matrix, c1[o1], c1[o1 + 1], c1[o1 + 2], u1, vs[r + 1], colorAlpha);
                vertex(consumer, matrix, c1[o0], c1[o0 + 1], c1[o0 + 2], u1, vs[r], colorAlpha);
            }
        }
    }

    private static void renderSandstorm(CalamityWave entity, float partialTick, PoseStack pose,
                                        MultiBufferSource buffer) {
        float alpha = fade(entity);
        if (alpha <= 0.01F) {
            return;
        }
        float width = Math.max(0.8F, entity.halfWidth());
        float height = Math.max(0.8F, entity.height());
        float age = entity.tickCount + partialTick;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(SANDSTORM_TEXTURE));
        Matrix4f matrix = pose.last().pose();
        int segments = 26;
        int rows = 3;
        for (int layer = 0; layer < 2; layer++) {
            float radiusBottom = width * (layer == 0 ? 0.62F : 0.24F);
            float radiusTop = width * (layer == 0 ? 1.02F : 0.58F);
            float layerHeight = height * (layer == 0 ? 1.0F : 1.16F);
            float rotation = age * (layer == 0 ? 0.055F : -0.085F) + layer * 1.3F + entity.getId() * 0.37F;
            float twist = layer == 0 ? 0.55F : 1.15F;
            float layerFade = alpha * (layer == 0 ? 0.72F : 0.88F);
            int colorAlpha = (int) (layerFade * 255.0F);
            int tintR = layer == 0 ? 255 : 255;
            int tintG = layer == 0 ? 242 : 228;
            int tintB = layer == 0 ? 210 : 186;
            float[][] grid = new float[segments + 1][rows * 3];
            for (int i = 0; i <= segments; i++) {
                float u = i / (float) segments;
                float angleBase = u * (float) (Math.PI * 2.0D);
                for (int r = 0; r < rows; r++) {
                    float t = r / (float) (rows - 1);
                    float radius = Mth.lerp((float) Math.pow(t, 0.75D), radiusBottom, radiusTop)
                            + width * 0.06F * Mth.sin(t * (float) Math.PI * 3.0F + rotation * 0.5F);
                    float angle = angleBase + rotation + t * twist;
                    int o = r * 3;
                    grid[i][o] = Mth.cos(angle) * radius;
                    grid[i][o + 1] = -0.6F + t * layerHeight;
                    grid[i][o + 2] = Mth.sin(angle) * radius;
                }
            }
            for (int i = 0; i < segments; i++) {
                float u0 = i / (float) segments;
                float u1 = (i + 1) / (float) segments;
                float[] c0 = grid[i];
                float[] c1 = grid[i + 1];
                for (int r = 0; r < rows - 1; r++) {
                    int o0 = r * 3;
                    int o1 = (r + 1) * 3;
                    float v0 = r / (float) (rows - 1);
                    float v1 = (r + 1) / (float) (rows - 1);
                    vertex(consumer, matrix, tintR, tintG, tintB, colorAlpha,
                            c0[o0], c0[o0 + 1], c0[o0 + 2], u0, v0);
                    vertex(consumer, matrix, tintR, tintG, tintB, colorAlpha,
                            c0[o1], c0[o1 + 1], c0[o1 + 2], u0, v1);
                    vertex(consumer, matrix, tintR, tintG, tintB, colorAlpha,
                            c1[o1], c1[o1 + 1], c1[o1 + 2], u1, v1);
                    vertex(consumer, matrix, tintR, tintG, tintB, colorAlpha,
                            c1[o0], c1[o0 + 1], c1[o0 + 2], u1, v0);
                }
            }
        }
    }

    private static Vec3 flatDirection(CalamityWave entity) {
        double dx = entity.dirX();
        double dz = entity.dirZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-5D) {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        return new Vec3(dx / len, 0.0D, dz / len);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix,
                               float x, float y, float z, float u, float v, int alpha) {
        vertex(consumer, matrix, 255, 255, 255, alpha, x, y, z, u, v);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, int r, int g, int b, int a,
                               float x, float y, float z, float u, float v) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(CalamityWave entity) {
        return switch (entity.kind()) {
            case CalamityWave.TSUNAMI -> TSUNAMI_TEXTURE;
            case CalamityWave.AVALANCHE -> AVALANCHE_TEXTURE;
            case CalamityWave.LANDSLIDE -> LANDSLIDE_TEXTURE;
            default -> SANDSTORM_TEXTURE;
        };
    }
}
