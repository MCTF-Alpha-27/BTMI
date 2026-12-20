package com.btmi.belltower.skill;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.btmi.BTMI;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = BTMI.MODID)
public final class CalamityWaterCleanup {
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private CalamityWaterCleanup() {
    }

    public static void schedule(ServerLevel level, BlockPos pos, int delayTicks) {
        long due = level.getGameTime() + Math.max(1, delayTicks);
        ENTRIES.add(new Entry(level.dimension(), pos.immutable(), due));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ENTRIES.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        Iterator<Entry> iterator = ENTRIES.iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next();
            if (now < entry.due()) {
                continue;
            }
            iterator.remove();
            ServerLevel level = server.getLevel(entry.dimension());
            if (level == null || !level.isLoaded(entry.pos())) {
                continue;
            }
            if (level.getBlockState(entry.pos()).is(Blocks.WATER)) {
                level.setBlock(entry.pos(), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private record Entry(ResourceKey<Level> dimension, BlockPos pos, long due) {
    }
}
