package com.example.godboss.compat;

import com.example.godboss.GodBossMod;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/**
 * Thin reflection bridge to the Pehkui API:
 * {@code ScaleTypes.BASE.getScaleData(entity).setScale(x) / setTargetScale(x)}.
 * Reflection keeps the build independent of Pehkui's Maven coordinates; the dependency is
 * still declared (mandatory) in mods.toml so the game refuses to start without Pehkui.
 */
public final class PehkuiCompat {
    private static boolean initialised;
    private static boolean available;
    private static Object baseType;
    private static Method getScaleData;
    private static Method setScale;
    private static Method setTargetScale;
    private static Method getScale;
    private static Method setScaleTickDelay;   // optional - missing in very old versions

    private PehkuiCompat() {}

    private static synchronized void init() {
        if (initialised) return;
        initialised = true;
        try {
            Class<?> scaleTypes = Class.forName("virtuoel.pehkui.api.ScaleTypes");
            Class<?> scaleType = Class.forName("virtuoel.pehkui.api.ScaleType");
            Class<?> scaleData = Class.forName("virtuoel.pehkui.api.ScaleData");
            baseType = scaleTypes.getField("BASE").get(null);
            getScaleData = scaleType.getMethod("getScaleData", Entity.class);
            setScale = scaleData.getMethod("setScale", float.class);
            setTargetScale = scaleData.getMethod("setTargetScale", float.class);
            getScale = scaleData.getMethod("getScale");
            try { setScaleTickDelay = scaleData.getMethod("setScaleTickDelay", int.class); } catch (NoSuchMethodException ignored) { }
            available = true;
        } catch (ReflectiveOperationException | LinkageError ex) {
            GodBossMod.LOGGER.warn("Pehkui API not found - the boss will stay at normal size.", ex);
        }
    }

    public static boolean isAvailable() {
        init();
        return available;
    }

    /** Instantly sets Pehkui's BASE scale (no tween) and makes it the target. */
    public static void setBaseScale(Entity entity, float scale) {
        init();
        if (!available) return;
        try {
            Object data = getScaleData.invoke(baseType, entity);
            setScale.invoke(data, scale);
            setTargetScale.invoke(data, scale);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            GodBossMod.LOGGER.error("Failed to apply Pehkui scale", ex);
        }
    }

    /** Tweens to {@code scale} over {@code ticks} (falls back to an instant change if the delay API is missing). */
    public static void setBaseScaleSmooth(Entity entity, float scale, int ticks) {
        init();
        if (!available) return;
        try {
            Object data = getScaleData.invoke(baseType, entity);
            if (setScaleTickDelay != null) setScaleTickDelay.invoke(data, ticks);
            setTargetScale.invoke(data, scale);
            if (setScaleTickDelay == null) setScale.invoke(data, scale);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            GodBossMod.LOGGER.error("Failed to tween Pehkui scale", ex);
        }
    }

    public static float getBaseScale(Entity entity) {
        init();
        if (!available) return 1.0F;
        try {
            Object data = getScaleData.invoke(baseType, entity);
            return (Float) getScale.invoke(data);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return 1.0F;
        }
    }
}
