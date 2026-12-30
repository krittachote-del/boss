package com.example.godboss;

import com.example.godboss.entity.CelestialDragonEntity;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.entity.SkillFxEntity;
import com.example.godboss.power.GodPower;
import com.example.godboss.registry.ModEntities;
import com.example.godboss.skill.DomainManager;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The rules of the Eternal Heaven domain: inside it, weapons, items, blocks, healing, totems (the death-prevention
 * system) and teleportation are all cancelled for everything except the boss, its dragon and beings tagged
 * godboss:beyond_domain. Status effects and absorption are stripped by the boss every few ticks.
 * Everything here runs on the server only.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class DomainEvents {
    private DomainEvents() {}

    public static boolean ruled(Entity e) {
        if (e == null || e.level().isClientSide) return false;
        if (GodPower.has(e)) return false;                       // God Power holders are not under the domain's rules
        if (e instanceof GodBossEntity || e instanceof CelestialDragonEntity || e instanceof SkillFxEntity) return false;
        if (e.getType().is(ModEntities.BEYOND_DOMAIN)) return false;
        return DomainManager.isInside(e.level(), e.position());
    }

    @SubscribeEvent public static void onLivingAttack(LivingAttackEvent e) { if (ruled(e.getSource().getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onPlayerAttack(AttackEntityEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onUseItem(LivingEntityUseItemEvent.Start e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onBow(ArrowLooseEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onTotem(LivingUseTotemEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onHeal(LivingHealEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onTeleport(EntityTeleportEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) { if (ruled(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void onBreak(BlockEvent.BreakEvent e) { if (ruled(e.getPlayer())) e.setCanceled(true); }
    @SubscribeEvent public static void onPlace(BlockEvent.EntityPlaceEvent e) { if (ruled(e.getEntity())) e.setCanceled(true); }
}
