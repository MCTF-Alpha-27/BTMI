package com.btmi.weapon;

import net.minecraft.nbt.CompoundTag;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.weaponinnate.WeaponInnateSkill;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public class DashCleaveSkill extends WeaponInnateSkill {
    public DashCleaveSkill(WeaponInnateSkill.Builder<?> builder) {
        super(builder);
    }

    @Override
    public void executeOnServer(SkillContainer container, CompoundTag arguments) {
        ServerPlayerPatch executor = container.getServerExecutor();
        DashCleaveEffect.cast(executor);
        super.executeOnServer(container, arguments);
    }
}
