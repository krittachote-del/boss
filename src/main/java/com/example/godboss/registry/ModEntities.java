package com.example.godboss.registry;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.CelestialDragonEntity;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.entity.SkillFxEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GodBossMod.MOD_ID);

    /** Base hitbox 1.5 x 4.0 blocks. Pehkui scales it x10 at runtime (15 x 40 blocks). */
    public static final RegistryObject<EntityType<GodBossEntity>> GOD_BOSS = ENTITIES.register("god_boss",
            () -> EntityType.Builder.of(GodBossEntity::new, MobCategory.MONSTER)
                    .sized(1.5F, 4.0F)
                    .fireImmune()
                    .clientTrackingRange(24)   // chunks -> 384 blocks, so the yellow sky (250 blocks) always works
                    .updateInterval(2)
                    .build(new ResourceLocation(GodBossMod.MOD_ID, "god_boss").toString()));

    /** Visual-only 3D effects (rift, shock wave, black hole, universe, big bang...). Never saved, cannot be /summoned. */
    public static final RegistryObject<EntityType<SkillFxEntity>> SKILL_FX = ENTITIES.register("skill_fx",
            () -> EntityType.Builder.<SkillFxEntity>of(SkillFxEntity::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(32).updateInterval(1)
                    .build(new ResourceLocation(GodBossMod.MOD_ID, "skill_fx").toString()));

    /** The celestial dragon. A plain Entity (not living): no health, nothing to hurt. */
    public static final RegistryObject<EntityType<CelestialDragonEntity>> CELESTIAL_DRAGON = ENTITIES.register("celestial_dragon",
            () -> EntityType.Builder.<CelestialDragonEntity>of(CelestialDragonEntity::new, MobCategory.MISC)
                    .sized(4.0F, 4.0F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(32).updateInterval(1)
                    .build(new ResourceLocation(GodBossMod.MOD_ID, "celestial_dragon").toString()));

    /** Entity type tag: anything listed in data/godboss/tags/entity_types/erase_immune.json survives erasure. */
    public static final TagKey<EntityType<?>> ERASE_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(GodBossMod.MOD_ID, "erase_immune"));

    /** Beings so strong they are NOT under the rules of the Eternal Heaven domain: their presence shatters it. Empty by default. */
    public static final TagKey<EntityType<?>> BEYOND_DOMAIN =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(GodBossMod.MOD_ID, "beyond_domain"));

    private ModEntities() {}
}
