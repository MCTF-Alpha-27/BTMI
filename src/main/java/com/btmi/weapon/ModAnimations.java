package com.btmi.weapon;

import com.btmi.BTMI;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationBuilder;
import yesman.epicfight.api.animation.AnimationManager.AnimationRegistryEvent;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.MirroredAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.gameasset.ColliderPreset;
import yesman.epicfight.model.armature.HumanoidArmature;

// 在代码里注册本模组的动画：这样注册时机早于武器类型解析，
// livingmotion_modifier 里引用它们才不会拿到 null。
// 关键帧仍然来自 assets/btmi/animmodels/animations/biped/** 下的 json。
@EventBusSubscriber(modid = BTMI.MODID)
public final class ModAnimations {
    public static AnimationManager.AnimationAccessor<StaticAnimation> COLON_HOLD;
    public static AnimationManager.AnimationAccessor<StaticAnimation> COLON_SHOT;
    public static AnimationManager.AnimationAccessor<StaticAnimation> COLON_FAN;
    public static AnimationManager.AnimationAccessor<StaticAnimation> SCARLET_FANG_HOLD;
    public static AnimationManager.AnimationAccessor<StaticAnimation> DASH_SHOT;
    public static AnimationManager.AnimationAccessor<StaticAnimation> EQUAL_SLASH;
    public static AnimationManager.AnimationAccessor<StaticAnimation> SPEAR_CHARGE;
    public static AnimationManager.AnimationAccessor<StaticAnimation> BELL_TOLL;
    public static AnimationManager.AnimationAccessor<StaticAnimation> BLOOD_RUSH;
    public static AnimationManager.AnimationAccessor<StaticAnimation> DEATH_KNELL;
    public static AnimationManager.AnimationAccessor<StaticAnimation> DASH_CLEAVE;
    public static AnimationManager.AnimationAccessor<StaticAnimation> CALAMITY_CALL;
    public static AnimationManager.AnimationAccessor<AttackAnimation> DEATH_SIGN_POINT;

    private ModAnimations() {
    }

    @SubscribeEvent
    public static void registerAnimations(AnimationRegistryEvent event) {
        AnimationManager.addNoWarningModId(BTMI.MODID);
        event.newBuilder(BTMI.MODID, ModAnimations::build);
    }

    private static void build(AnimationBuilder builder) {
        // 持握：循环，右臂前伸
        COLON_HOLD = builder.nextAccessor("biped/living/colon_hold",
                (accessor) -> new StaticAnimation(true, accessor, Armatures.BIPED));
        // 开火：一次性后坐
        COLON_SHOT = builder.nextAccessor("biped/combat/colon_shot",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 六发齐射：保持举枪姿态，连续后坐六次
        COLON_FAN = builder.nextAccessor("biped/combat/colon_fan",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 猩红之牙持枪：双手持步枪站姿
        SCARLET_FANG_HOLD = builder.nextAccessor("biped/living/scarlet_fang_hold",
                (accessor) -> new StaticAnimation(true, accessor, Armatures.BIPED));
        // 破折号开火：双手持枪瞄准 + 后坐
        DASH_SHOT = builder.nextAccessor("biped/combat/dash_shot",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 等号的左手斩击：镜像原版斧挥砍，让左臂完成动作
        EQUAL_SLASH = builder.nextAccessor("biped/combat/equal_slash",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 删除线蓄力：举起长矛的循环姿态
        SPEAR_CHARGE = builder.nextAccessor("biped/combat/spear_charge",
                (accessor) -> action(new StaticAnimation(true, accessor, Armatures.BIPED)));
        // 钟鸣：拉长前置蓄力的重击
        BELL_TOLL = builder.nextAccessor("biped/combat/bell_toll",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 血影突进：短促下蹲后向前突刺
        BLOOD_RUSH = builder.nextAccessor("biped/combat/blood_rush",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 示亡号丧钟：抬臂蓄势后砸下的重击
        DEATH_KNELL = builder.nextAccessor("biped/combat/death_knell",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        // 破折号进阶：以枪撑起身体，向前翻越后竖劈落地并收势
        DASH_CLEAVE = builder.nextAccessor("biped/skill/dash_cleave",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        CALAMITY_CALL = builder.nextAccessor("biped/skill/calamity_call",
                (accessor) -> action(new StaticAnimation(false, accessor, Armatures.BIPED)));
        DEATH_SIGN_POINT = builder.nextAccessor("biped/combat/death_sign_point",
                (accessor) -> {
                    AttackAnimation animation = new AttackAnimation(0.1F, 0.08F, 0.12F, 0.22F, 0.55F,
                            ColliderPreset.LONGSWORD, ((HumanoidArmature) Armatures.BIPED.get()).toolR,
                            accessor, Armatures.BIPED);
                    animation.addProperty(ClientAnimationProperties.PRIORITY, Layer.Priority.HIGHEST);
                    return animation;
                });
    }

    private static StaticAnimation action(StaticAnimation animation) {
        animation.newTimePair(0.0F, Float.MAX_VALUE);
        animation.addStateRemoveOld(EntityState.UPDATE_LIVING_MOTION, false);
        animation.addProperty(ClientAnimationProperties.PRIORITY, Layer.Priority.HIGHEST);
        return animation;
    }
}
