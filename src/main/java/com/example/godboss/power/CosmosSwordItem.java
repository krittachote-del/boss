package com.example.godboss.power;

import com.example.godboss.entity.CelestialDragonEntity;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.entity.SkillFxEntity;
import com.example.godboss.registry.ModEntities;
import com.example.godboss.skill.ForceErase;
import com.example.godboss.skill.TerminationQueue;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * THE SWORD OF COSMOS. It does not deal damage, so nothing that protects HP applies to it: armour, invulnerability, totems,
 * negative or zero HP, "cannot die" overrides... A struck target is erased through the tick-queued termination
 * (kill(), then setRemoved(KILLED)). A boss that refuses to die is pushed into its lethal flow (the sword is the one weapon that counts).
 * Damage and attack speed are shown as flickering "???" and there is no cooldown.
 */
public class CosmosSwordItem extends Item {
    private static boolean striking;

    public CosmosSwordItem(Properties properties) { super(properties); }

    /** True only while the sword resolves a strike on a player, so God Power's protection steps aside for exactly that call. */
    public static boolean isStriking() { return striking; }

    @Override public Component getName(ItemStack stack) { return ErrorText.flicker("THE SWORD OF COSMOS"); }
    @Override public boolean isFoil(ItemStack stack) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.empty());
        tooltip.add(Component.literal(" ").append(ErrorText.flicker("???")).append(Component.literal(" Attack Damage").withStyle(ChatFormatting.DARK_GRAY)));
        tooltip.add(Component.literal(" ").append(ErrorText.flicker("???")).append(Component.literal(" Attack Speed").withStyle(ChatFormatting.DARK_GRAY)));
        tooltip.add(Component.empty());
        tooltip.add(ErrorText.flicker("Ignores every protection. What it touches is erased."));
    }

    /** Forge hook, called before the vanilla attack: returning true cancels the normal hit (and its cooldown). */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (!(player instanceof ServerPlayer sp)) return false;
        strike(sp, target);
        return true;
    }

    public static void strike(ServerPlayer attacker, Entity target) {
        ServerLevel level = attacker.serverLevel();
        if (target.isRemoved()) return;
        if (target instanceof GodBossEntity boss) {
            boss.swordStrike();
        } else if (target instanceof CelestialDragonEntity dragon) {
            dragon.eraseBySword();
        } else if (target.getType().is(ModEntities.ERASE_IMMUNE)) {
            return;                                                        // modpack authors can still opt entities out with this tag
        } else if (target instanceof ServerPlayer victim) {
            var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL);
            striking = true;
            try { victim.hurt(new DamageSource(holder, attacker, attacker), Float.MAX_VALUE); } finally { striking = false; }
        } else {
            ForceErase.prepare(target);
            TerminationQueue.enqueue(level, target);
        }
        double size = Math.max(2.0, Math.max(target.getBbWidth(), target.getBbHeight()));
        SkillFxEntity.spawn(level, SkillFxEntity.SHOCKWAVE, target.position().add(0, target.getBbHeight() * 0.5, 0), 0.4F, (float) size, 4, 12, 6);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.5F, 0.5F);
    }
}
