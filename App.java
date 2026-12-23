package com.example.casino;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;

/** Одно «приложение» в телефоне. */
abstract class App {
    protected final PhoneMenu menu;

    /** Номер розыгрыша и его данные: по ним клиент запускает анимацию. */
    int round = 0;
    final CompoundNBT extra = new CompoundNBT();

    App(PhoneMenu menu) {
        this.menu = menu;
    }

    abstract void draw();

    void inventoryClick(ItemStack stack) {
    }

    void close() {
    }
}
