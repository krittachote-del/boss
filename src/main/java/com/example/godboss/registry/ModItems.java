package com.example.godboss.registry;

import com.example.godboss.GodBossMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GodBossMod.MOD_ID);

    public static final RegistryObject<Item> GOD_BOSS_SPAWN_EGG = ITEMS.register("god_boss_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GOD_BOSS, 0xFFC93C, 0xFFFFFF, new Item.Properties()));

    public static final RegistryObject<Item> COSMOS_SWORD = ITEMS.register("cosmos_sword",
            () -> new com.example.godboss.power.CosmosSwordItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));

    private ModItems() {}
}
