package com.example.godboss.power;

import com.example.godboss.compat.PehkuiCompat;
import com.example.godboss.config.GodBossConfig;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.network.GodStatePacket;
import com.example.godboss.network.ModNetwork;
import com.example.godboss.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /godpower: the player receives the boss's protections and powers.
 *  - protections: no damage, no death, no knockback, no harmful effects, full food/air, immune to the boss's erasure and to the domain rules
 *  - powers: the wheel casts the boss's skills through an invisible-to-you "avatar" (a GodBossEntity bound to the player that follows
 *    them, so every existing skill, model and cutscene is reused). Phase 1 / Phase 2 forms swap the player's body for that avatar.
 */
public final class GodPower {
    private static final String TAG = "godboss_power", FORM = "godboss_form";
    private static final Map<UUID, UUID> AVATARS = new ConcurrentHashMap<>();

    private GodPower() {}

    // ------------------------------------------------------------------ state
    public static boolean has(Entity e) { return e instanceof Player p && p.getPersistentData().getBoolean(TAG); }
    public static int form(Player p) { return p.getPersistentData().getInt(FORM); }

    public static void copyState(Player from, Player to) {
        CompoundTag a = from.getPersistentData(), b = to.getPersistentData();
        b.putBoolean(TAG, a.getBoolean(TAG));
        b.putInt(FORM, a.getInt(FORM));
    }

    public static void sync(ServerPlayer p, boolean open) {
        ModNetwork.sendTo(p, new GodStatePacket(has(p), form(p), open));
    }

    // ------------------------------------------------------------------ grant / revoke
    /** First call grants the power and opens the wheel; later calls just reopen the wheel. */
    public static void grantOrOpen(ServerPlayer p) {
        if (!has(p)) {
            p.getPersistentData().putBoolean(TAG, true);
            p.getAbilities().mayfly = true;                          // gods fly
            p.onUpdateAbilities();
            p.sendSystemMessage(Component.literal("§6God Power: §fgranted. ใช้ปุ่ม G หรือ /godpower เพื่อเปิดวงล้อ"));
        }
        sync(p, true);
    }

    public static void revoke(ServerPlayer p) {
        setForm(p, 0);
        p.getPersistentData().putBoolean(TAG, false);
        if (!p.isCreative() && !p.isSpectator()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; }
        p.onUpdateAbilities();
        sync(p, false);
        p.sendSystemMessage(Component.literal("§6God Power: §fremoved."));
    }

    // ------------------------------------------------------------------ forms
    private static GodBossEntity avatar(ServerLevel level, Player p) {
        UUID id = AVATARS.get(p.getUUID());
        return id != null && level.getEntity(id) instanceof GodBossEntity b && !b.isRemoved() ? b : null;
    }

    public static float scaleFor(int form) {
        return (form == 2 ? GodBossConfig.PHASE2_SCALE.get() : GodBossConfig.BOSS_SCALE.get()).floatValue();
    }

    /** 0 = original body, 1 = Phase 1 body, 2 = Phase 2 body. */
    public static void setForm(ServerPlayer p, int form) {
        ServerLevel level = p.serverLevel();
        GodBossEntity av = avatar(level, p);
        if (form == 0) {
            if (av != null) av.forceRemove();
            AVATARS.remove(p.getUUID());
            PehkuiCompat.setBaseScale(p, 1.0F);
        } else {
            boolean fresh = av == null;
            if (fresh) {
                av = ModEntities.GOD_BOSS.get().create(level);
                if (av == null) return;
                av.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0.0F);
                av.bindAvatar(p, form, true);
                level.addFreshEntity(av);
                AVATARS.put(p.getUUID(), av.getUUID());
            } else {
                av.setAvatarForm(form, true);
            }
            PehkuiCompat.setBaseScale(p, scaleFor(form));
        }
        p.getPersistentData().putInt(FORM, form);
        sync(p, false);
    }

    /** Called every second for transformed players: re-creates the avatar after a reload / dimension change. */
    public static void ensureAvatar(ServerPlayer p) {
        int form = form(p);
        if (form == 0 || !has(p)) return;
        GodBossEntity av = avatar(p.serverLevel(), p);
        if (av != null) return;
        AVATARS.remove(p.getUUID());
        GodBossEntity fresh = ModEntities.GOD_BOSS.get().create(p.serverLevel());
        if (fresh == null) return;
        fresh.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0.0F);
        fresh.bindAvatar(p, form, false);
        p.serverLevel().addFreshEntity(fresh);
        AVATARS.put(p.getUUID(), fresh.getUUID());
        PehkuiCompat.setBaseScale(p, scaleFor(form));
    }

    public static void dropAvatar(ServerPlayer p) {
        GodBossEntity av = avatar(p.serverLevel(), p);
        if (av != null) av.forceRemove();
        AVATARS.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ wheel actions
    public static void act(ServerPlayer p, String id) {
        if (!has(p)) return;
        switch (id) {
            case "form0" -> setForm(p, 0);
            case "form1" -> setForm(p, 1);
            case "form2" -> setForm(p, 2);
            case "spatial" -> cast(p, GodBossEntity.SPATIAL, false);
            case "beam" -> cast(p, GodBossEntity.BEAM, false);
            case "ultimate" -> cast(p, GodBossEntity.ULTIMATE, false);
            case "dragon" -> cast(p, GodBossEntity.DRAGON, true);
            case "punch" -> cast(p, GodBossEntity.PUNCH, true);
            case "cosmos" -> cast(p, GodBossEntity.COSMOS, true);
            case "worldend" -> cast(p, GodBossEntity.WORLD_END, true);
            case "domain" -> cast(p, GodBossEntity.DOMAIN, true);
            case "sword" -> giveSword(p);
            case "erase" -> absoluteErasure(p);
            default -> { }
        }
    }

    /** ABSOLUTE ERASURE: everything within the radius, plus whatever the player is looking at, goes through the full erasure ladder. */
    private static void absoluteErasure(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        double r = GodBossConfig.GODPOWER_ERASE_RADIUS.get(), r2 = r * r;
        net.minecraft.world.phys.Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        java.util.List<Entity> targets = new java.util.ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e == p || e instanceof Player || e instanceof GodBossEntity || e instanceof com.example.godboss.entity.CelestialDragonEntity
                    || e instanceof com.example.godboss.entity.SkillFxEntity || e.isRemoved() || e.getType().is(ModEntities.ERASE_IMMUNE)) continue;
            net.minecraft.world.phys.Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0), rel = c.subtract(eye);
            double along = rel.dot(look);
            boolean onRay = along > 0 && along < 300 && rel.lengthSqr() - along * along < 64.0;      // distance-to-line maths, no hitbox
            if (onRay || e.position().distanceToSqr(p.position()) <= r2) targets.add(e);
        }
        for (Entity e : targets) {
            com.example.godboss.skill.ForceErase.prepare(e);
            com.example.godboss.skill.TerminationQueue.enqueue(level, e);
        }
        com.example.godboss.entity.SkillFxEntity.spawn(level, com.example.godboss.entity.SkillFxEntity.SHOCKWAVE,
                p.position().add(0, p.getBbHeight() * 0.5, 0), 0.5F, (float) (r / 2.6), 20, 30, 10);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, 3.0F, 0.4F);
        p.sendSystemMessage(Component.literal("§7ABSOLUTE ERASURE: " + targets.size()));
    }

    private static void giveSword(ServerPlayer p) {
        var item = com.example.godboss.registry.ModItems.COSMOS_SWORD.get();
        if (p.getInventory().contains(new net.minecraft.world.item.ItemStack(item))) return;      // one is enough
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static void cast(ServerPlayer p, int state, boolean needsPhase2) {
        ServerLevel level = p.serverLevel();
        GodBossEntity av = avatar(level, p);
        if (av == null) {                                           // casting from the original body: take Phase 2 form without the flourish
            int form = needsPhase2 ? 2 : 1;
            setForm(p, form);
            av = avatar(level, p);
            if (av == null) return;
            av.setAvatarForm(form, false);
        } else if (needsPhase2 && av.getPhase() != 2) {
            av.setAvatarForm(2, false);
            PehkuiCompat.setBaseScale(p, scaleFor(2));
            p.getPersistentData().putInt(FORM, 2);
            sync(p, false);
        }
        if (!av.castSkill(state)) p.sendSystemMessage(Component.literal("§7ยังร่ายอยู่ รอให้ท่าก่อนหน้าจบก่อน"));
    }
}
