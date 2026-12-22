package com.example.casino;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.SoundEvents;

import java.util.Random;

/** Меню и маркетплейс. */
final class Apps {
    static class Home extends App {
        Home(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            menu.button(10, Items.CHEST, "Продать вещи", () -> menu.show(new Sell(menu)));
            menu.button(12, Items.ENDER_CHEST, "Магазин", () -> menu.show(new Shop(menu)));
            menu.button(14, Items.BARREL, "Посылки", () -> menu.show(new Parcels(menu)));
            menu.button(28, Items.GOLD_INGOT, "Слоты", () -> menu.show(new Games.Slots(menu)));
            menu.button(30, Items.PAPER, "Блэкджек", () -> menu.show(new Games.Blackjack(menu)));
            menu.button(32, Items.ANVIL, "Апгрейдер", () -> menu.show(new Games.Upgrader(menu)));
            menu.button(34, Items.SADDLE, "Ставки на скачки", () -> menu.show(new Games.Race(menu)));
            menu.button(40, Items.CLOCK, "Рулетка", () -> menu.show(new Games.Roulette(menu)));
        }
    }

    static class Sell extends App {
        Sell(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            menu.set(22, Util.icon(Items.CHEST, "Нажми на предмет в инвентаре", "Стопка продаётся целиком"));
        }

        @Override
        void inventoryClick(ItemStack stack) {
            if (stack.isEmpty()) return;
            if (!Prices.canSell(stack)) {
                menu.fail("Этот предмет продать нельзя");
                return;
            }
            long price = Prices.sell(stack);
            stack.setCount(0);
            menu.player.inventory.markDirty();
            Money.add(menu.player, price);
            Util.say(menu.player, "Продано за " + price + "$");
            menu.sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP);
        }
    }

    static class Shop extends App {
        Shop(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            Item[] items = Prices.shop();
            for (int i = 0; i < items.length && i < 36; i++) {
                Item item = items[i];
                long price = Prices.buy(item);
                ItemStack icon = new ItemStack(item);
                menu.button(9 + i, Util.icon(item, icon.getDisplayName().getString() , "Цена: " + price + "$"), () -> {
                    if (!Money.take(menu.player, price)) {
                        menu.fail("Не хватает денег");
                        return;
                    }
                    Util.give(menu.player, new ItemStack(item));
                    menu.sound(SoundEvents.ENTITY_ITEM_PICKUP);
                });
            }
        }
    }

    static class Parcels extends App {
        private static final Random RANDOM = new Random();

        Parcels(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            parcel(20, Items.PAPER, "Дешёвая посылка", 100,
                new ItemStack[]{new ItemStack(Items.BREAD, 8), new ItemStack(Items.COAL, 10), new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.GOLDEN_APPLE)},
                new int[]{40, 35, 20, 5});
            parcel(22, Items.CHEST, "Средняя посылка", 1000,
                new ItemStack[]{new ItemStack(Items.IRON_INGOT, 20), new ItemStack(Items.GOLD_INGOT, 20), new ItemStack(Items.DIAMOND, 8), new ItemStack(Items.TOTEM_OF_UNDYING, 2)},
                new int[]{45, 30, 20, 5});
            parcel(24, Items.ENDER_CHEST, "Дорогая посылка", 10000,
                new ItemStack[]{new ItemStack(Items.DIAMOND, 40), new ItemStack(Items.NETHERITE_INGOT, 5), new ItemStack(Items.ELYTRA), new ItemStack(Items.BEACON, 3), new ItemStack(Items.NETHER_STAR, 10)},
                new int[]{40, 30, 17, 9, 4});
        }

        private void parcel(int slot, Item icon, String name, long price, ItemStack[] loot, int[] weights) {
            menu.button(slot, icon, name, () -> {
                if (!Money.take(menu.player, price)) {
                    menu.fail("Не хватает денег");
                    return;
                }
                int total = 0;
                for (int w : weights) total += w;
                int roll = RANDOM.nextInt(total);
                int i = 0;
                while (roll >= weights[i]) roll -= weights[i++];
                ItemStack prize = loot[i].copy();
                Util.say(menu.player, "В посылке: " + prize.getCount() + " x " + prize.getDisplayName().getString());
                Util.give(menu.player, prize);
                menu.sound(SoundEvents.ENTITY_PLAYER_LEVELUP);
            }, "Цена: " + price + "$", "Случайный приз");
        }
    }
}
