package com.btmi.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.btmi.entity.QuakeWave;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class QuakeWaveRenderer extends EntityRenderer<QuakeWave> {
    private final Map<QuakeWave, List<BlockPop>> cache = new WeakHashMap<>();

    public QuakeWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(QuakeWave entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(QuakeWave entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick - entity.delayTicks();
        if (age < 0.0F) {
            return;
        }
        if (age > entity.lifeTicks() + 1.0F) {
            this.cache.remove(entity);
            return;
        }
        List<BlockPop> blocks = this.cache.computeIfAbsent(entity, this::build);
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        double ox = entity.getX();
        double oy = entity.getY();
        double oz = entity.getZ();
        for (BlockPop pop : blocks) {
            float u = (age - pop.arrival) / pop.bounceTicks;
            if (u <= 0.0F || u >= 1.0F) {
                continue;
            }
            float lift = 4.0F * pop.peak * u * (1.0F - u);
            if (lift < 0.015F) {
                continue;
            }
            pose.pushPose();
            pose.translate(pop.x - ox + pop.jitterX, pop.y - oy + lift + 0.01D, pop.z - oz + pop.jitterZ);
            blockRenderer.renderSingleBlock(pop.state, pose, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private List<BlockPop> build(QuakeWave entity) {
        List<BlockPop> list = new ArrayList<>();
        Level level = entity.level();
        float radius = entity.radius();
        int minX = Mth.floor(entity.getX() - radius - 1.0F);
        int maxX = Mth.ceil(entity.getX() + radius + 1.0F);
        int minZ = Mth.floor(entity.getZ() - radius - 1.0F);
        int maxZ = Mth.ceil(entity.getZ() + radius + 1.0F);
        RandomSource random = RandomSource.create(entity.getId() * 341873128712L + 132897987541L);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double dx = x + 0.5D - entity.getX();
                double dz = z + 0.5D - entity.getZ();
                if (dx * entity.dirX() + dz * entity.dirZ() < 0.0D) {
                    continue;
                }
                float dist = (float) Math.sqrt(dx * dx + dz * dz);
                if (dist < QuakeWave.INNER_RADIUS || dist > radius + 0.5F) {
                    continue;
                }
                BlockPos pos = QuakeWave.findSurface(level, x + 0.5D, z + 0.5D, entity.getY());
                if (pos == null) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (!QuakeWave.canRise(level, pos, state)) {
                    continue;
                }
                float arrival = Math.max(0.0F, (dist - QuakeWave.INNER_RADIUS) / Math.max(0.01F, entity.speed()));
                float roll = random.nextFloat();
                float falloff = 1.0F - Mth.clamp(dist / Math.max(1.0F, radius), 0.0F, 1.0F) * 0.35F;
                float peak = (0.42F + roll * 0.40F) * falloff;
                float bounce = QuakeWave.BOUNCE_TICKS + random.nextFloat() * 2.0F;
                float jitterX = (random.nextFloat() - 0.5F) * 0.08F;
                float jitterZ = (random.nextFloat() - 0.5F) * 0.08F;
                list.add(new BlockPop(pos.getX(), pos.getY(), pos.getZ(), state,
                        arrival, peak, bounce, jitterX, jitterZ));
            }
        }
        return list;
    }

    @Override
    public ResourceLocation getTextureLocation(QuakeWave entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    private record BlockPop(int x, int y, int z, BlockState state, float arrival,
                            float peak, float bounceTicks, float jitterX, float jitterZ) {
    }
}
