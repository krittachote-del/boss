package com.example.godboss.power;

import com.example.godboss.GodBossMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** The boss's protections, given to God Power holders. Server side only. */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class GodPowerEvents {
    private GodPowerEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent e) { if (!CosmosSwordItem.isStriking() && GodPower.has(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent e) { if (!CosmosSwordItem.isStriking() && GodPower.has(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {                       // backup for anything that slips past the two above
        if (!CosmosSwordItem.isStriking() && GodPower.has(e.getEntity())) { e.setCanceled(true); e.getEntity().setHealth(e.getEntity().getMaxHealth()); }
    }

    @SubscribeEvent public static void onKnockBack(LivingKnockBackEvent e) { if (GodPower.has(e.getEntity())) e.setCanceled(true); }

    /** Runs at the START of the tick, before vanilla checks health: /data or setHealth(0) cannot kill a god either. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.START || e.player.level().isClientSide || !(e.player instanceof ServerPlayer p) || !GodPower.has(p)) return;
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(20.0F);
        p.setAirSupply(p.getMaxAirSupply());
        p.clearFire();
        p.fallDistance = 0.0F;
        if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
        if (p.tickCount % 10 == 0) {
            List<MobEffectInstance> harmful = new ArrayList<>();
            for (MobEffectInstance fx : p.getActiveEffects()) if (fx.getEffect().getCategory() == MobEffectCategory.HARMFUL) harmful.add(fx);
            for (MobEffectInstance fx : harmful) p.removeEffect(fx.getEffect());
        }
        if (p.tickCount % 20 == 0) GodPower.ensureAvatar(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) GodPower.sync(p, false);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) GodPower.dropAvatar(p);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        GodPower.copyState(e.getOriginal(), e.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) GodPower.sync(p, false);
    }
}
