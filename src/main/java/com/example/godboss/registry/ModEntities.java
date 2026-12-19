package com.example.godboss.registry;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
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

    /** Entity type tag: anything listed in data/godboss/tags/entity_types/erase_immune.json survives erasure. */
    public static final TagKey<EntityType<?>> ERASE_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(GodBossMod.MOD_ID, "erase_immune"));

    private ModEntities() {}
}
