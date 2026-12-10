package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.Collections;

public final class Entities {

    private Entities() {
    }

    /** Every loaded client-side entity, without copying the level's entity storage. */
    @SuppressWarnings("unchecked")
    public static Iterable<Entity> all() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return Collections.emptyList();
        }
        return (Iterable<Entity>) (Iterable<?>) mc.level.getEntities().getAll();
    }
}
