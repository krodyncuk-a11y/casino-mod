package com.example.casino;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;

/** Баланс хранится в данных игрока и не пропадает после смерти. */
public final class Money {
    public static CompoundNBT data(PlayerEntity player) {
        CompoundNBT root = player.getPersistentData();
        CompoundNBT saved = root.getCompound(PlayerEntity.PERSISTED_NBT_TAG);
        root.put(PlayerEntity.PERSISTED_NBT_TAG, saved);
        return saved;
    }

    public static long get(PlayerEntity p) {
        return data(p).getLong("casinoMoney");
    }

    public static void add(PlayerEntity p, long amount) {
        data(p).putLong("casinoMoney", get(p) + amount);
    }

    public static boolean take(PlayerEntity p, long amount) {
        if (amount < 0 || get(p) < amount) return false;
        add(p, -amount);
        return true;
    }
}
