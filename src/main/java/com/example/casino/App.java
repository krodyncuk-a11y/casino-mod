package com.example.casino;

import net.minecraft.item.ItemStack;

/** Одно «приложение» в телефоне. */
abstract class App {
    protected final PhoneMenu menu;

    App(PhoneMenu menu) {
        this.menu = menu;
    }

    abstract void draw();

    void inventoryClick(ItemStack stack) {
    }

    void close() {
    }
}
