package com.btmi.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class FlameCapeShape {
    public static final int COLS = 8;
    public static final int ROWS = 10;
    public static final float TOP_Y = 1.46F;
    public static final float LENGTH = 1.20F;
    public static final float WIDTH = 1.24F;

    private static final float TOP_PX = -0.4F;
    private static final float LENGTH_PX = LENGTH * 16.0F;
    private static final float WIDTH_PX = WIDTH * 16.0F;
    private static final float BASE_BACK_PX = 4.4F;
    private static final float CURVE_BACK_PX = 1.5F;
    private static final float FLARE_BACK_PX = 2.4F;

    private FlameCapeShape() {
    }

    /**
     * Grid in torso-local model coordinates (blocks, +Y down the back, +Z behind the player).
     */
    public static Vec3[][] grid(AbstractClientPlayer player, float partialTick) {
        float time = player.tickCount + partialTick;
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.horizontalDistance();
        double fallSpeed = Math.max(0.0D, -motion.y);
        float lag = (float) Mth.clamp(speed * 0.85D + fallSpeed * 1.05D + player.fallDistance * 0.05D, 0.0D, 0.72D);

        Vec3[][] grid = new Vec3[COLS + 1][ROWS + 1];
        for (int i = 0; i <= COLS; i++) {
            float u = i / (float) COLS;
            float f = (u - 0.5F) * 2.0F;
            for (int j = 0; j <= ROWS; j++) {
                float v = j / (float) ROWS;
                float widthAtV = WIDTH_PX * 0.5F * (0.94F + 0.06F * v);
                float wave = Mth.sin(f * 2.4F + time * 0.22F) * 0.65F * v * v;
                float flutter = Mth.sin(f * 1.8F - time * 0.33F) * 0.45F * v;
                float curve = CURVE_BACK_PX * (1.0F - f * f) * (1.0F - 0.28F * v);
                float backZ = BASE_BACK_PX + curve + FLARE_BACK_PX * v * v + lag * 4.6F * v * v;
                float yPx = TOP_PX + LENGTH_PX * v - lag * 2.4F * v * v + flutter;
                float xPx = f * widthAtV + wave;
                grid[i][j] = new Vec3(xPx / 16.0D, yPx / 16.0D, backZ / 16.0D);
            }
        }
        return grid;
    }
}
