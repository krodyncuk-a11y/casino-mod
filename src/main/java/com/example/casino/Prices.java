package com.example.casino;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.LinkedHashMap;
import java.util.Map;

/** Все цены в одном месте: меняйте числа под себя. */
public final class Prices {
    /** Цена продажи за 1 штуку. Всё, чего нет в списке, стоит 1$. */
    private static final Map<Item, Integer> SELL = new LinkedHashMap<>();

    private static void put(Item item, int price) {
        SELL.put(item, price);
    }

    static {
        put(Items.OAK_LOG, 4);
        put(Items.COAL, 5);
        put(Items.COAL_BLOCK, 45);
        put(Items.BREAD, 4);
        put(Items.COOKED_BEEF, 6);
        put(Items.IRON_INGOT, 15);
        put(Items.IRON_BLOCK, 135);
        put(Items.GOLD_INGOT, 25);
        put(Items.GOLD_BLOCK, 225);
        put(Items.ENDER_PEARL, 30);
        put(Items.OBSIDIAN, 20);
        put(Items.GOLDEN_APPLE, 220);
        put(Items.EMERALD, 40);
        put(Items.EMERALD_BLOCK, 360);
        put(Items.DIAMOND, 100);
        put(Items.DIAMOND_BLOCK, 900);
        put(Items.SHULKER_SHELL, 500);
        put(Items.NETHERITE_INGOT, 1200);
        put(Items.TRIDENT, 1500);
        put(Items.TOTEM_OF_UNDYING, 1500);
        put(Items.ENCHANTED_GOLDEN_APPLE, 3000);
        put(Items.NETHER_STAR, 4000);
        put(Items.ELYTRA, 5000);
        put(Items.BEACON, 6000);
    }

    /** Покупка втрое дороже продажи, чтобы нельзя было зарабатывать перепродажей. */
    public static long buy(Item item) {
        return SELL.getOrDefault(item, 1) * 3L;
    }

    public static Item[] shop() {
        return SELL.keySet().toArray(new Item[0]);
    }

    /** Цена всей стопки с учётом износа и чар. */
    public static long sell(ItemStack stack) {
        long price = (long) SELL.getOrDefault(stack.getItem(), 1) * stack.getCount();
        if (stack.isDamageable()) {
            price = Math.max(1, price * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage());
        }
        for (int level : EnchantmentHelper.getEnchantments(stack).values()) price += 50L * level;
        return price;
    }

    /** Телефон и контейнеры с вещами внутри продавать нельзя. */
    public static boolean canSell(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() == CasinoMod.PHONE.get()) return false;
        return stack.getTag() == null || !stack.getTag().contains("BlockEntityTag");
    }
}
