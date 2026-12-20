package com.btmi.weapon;

import com.btmi.BTMI;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.weaponinnate.WeaponInnateSkill;

public final class BTMIWeaponSkills {
    public static final DeferredRegister<Skill> SKILLS =
            DeferredRegister.create(EpicFightRegistries.Keys.SKILL, BTMI.MODID);

    public static final DeferredHolder<Skill, Skill> DASH_CLEAVE = SKILLS.register("dash_cleave", key ->
            WeaponInnateSkill.createWeaponInnateBuilder(DashCleaveSkill::new).build(key));

    private BTMIWeaponSkills() {
    }
}
