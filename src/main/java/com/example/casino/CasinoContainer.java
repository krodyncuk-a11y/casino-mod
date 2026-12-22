package com.example.casino;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.ChestContainer;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;

public class CasinoContainer extends ChestContainer {
    private enum Screen { MENU, SLOTS, BLACKJACK, ROULETTE, UPGRADER }

    private static final Random RANDOM = new Random();
    private static final int[] BETS = {2, 10, 20};

    // \u0421\u043b\u043e\u0442\u044b: \u0441\u0438\u043c\u0432\u043e\u043b\u044b \u0438 \u0432\u044b\u043f\u043b\u0430\u0442\u0430 \u0437\u0430 \u0442\u0440\u0438 \u043e\u0434\u0438\u043d\u0430\u043a\u043e\u0432\u044b\u0445
    private static final Item[] SYMBOLS = {Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.NETHER_STAR};
    private static final int[] TRIPLE = {5, 8, 10, 15, 25};

    // \u0410\u043f\u0433\u0440\u0435\u0439\u0434\u0435\u0440: \u0446\u0435\u043f\u043e\u0447\u043a\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432 \u0438 \u0438\u0445 \u0443\u0441\u043b\u043e\u0432\u043d\u0430\u044f \u0446\u0435\u043d\u043d\u043e\u0441\u0442\u044c
    private static final Item[] TIERS = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.NETHERITE_INGOT};
    private static final int[] VALUES = {1, 2, 8, 32};

    private final Inventory menu;
    private final ServerPlayerEntity player;
    private Screen screen = Screen.MENU;
    private int betIndex = 0;

    private final List<Integer> mine = new ArrayList<>();
    private final List<Integer> dealer = new ArrayList<>();
    private int activeBet = 0; // 0 = \u0440\u0430\u0437\u0434\u0430\u0447\u0430 \u043d\u0435 \u0438\u0434\u0451\u0442

    public CasinoContainer(int id, PlayerInventory inv, ServerPlayerEntity player) {
        this(id, inv, new Inventory(27), player);
    }

    private CasinoContainer(int id, PlayerInventory inv, Inventory menu, ServerPlayerEntity player) {
        super(ContainerType.GENERIC_9x3, id, inv, menu, 3);
        this.menu = menu;
        this.player = player;
        draw();
    }

    // \u0412\u0441\u0435 \u043a\u043b\u0438\u043a\u0438 \u043e\u0431\u0440\u0430\u0431\u0430\u0442\u044b\u0432\u0430\u044e\u0442\u0441\u044f \u0437\u0434\u0435\u0441\u044c, \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u0438\u0437 \u043e\u043a\u043d\u0430 \u0437\u0430\u0431\u0440\u0430\u0442\u044c \u043d\u0435\u043b\u044c\u0437\u044f
    @Override
    public ItemStack clicked(int slot, int button, ClickType type, PlayerEntity who) {
        if (type == ClickType.PICKUP && slot >= 0 && slot < 27) {
            press(slot);
            broadcastChanges();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack quickMoveStack(PlayerEntity who, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(PlayerEntity who) {
        if (activeBet > 0) stand(); // \u0437\u0430\u043a\u0440\u044b\u043b\u0438 \u043e\u043a\u043d\u043e \u0432\u043e \u0432\u0440\u0435\u043c\u044f \u0440\u0430\u0437\u0434\u0430\u0447\u0438
        super.removed(who);
    }

    private void press(int slot) {
        if (screen == Screen.MENU) {
            if (slot == 10) screen = Screen.SLOTS;
            else if (slot == 12) screen = Screen.BLACKJACK;
            else if (slot == 14) screen = Screen.ROULETTE;
            else if (slot == 16) screen = Screen.UPGRADER;
            else return;
            mine.clear();
            dealer.clear();
            draw();
            return;
        }
        if (slot == 18 && activeBet == 0) {
            screen = Screen.MENU;
            draw();
            return;
        }
        if (slot == 26 && activeBet == 0 && screen != Screen.UPGRADER) {
            betIndex = (betIndex + 1) % BETS.length;
            draw();
            return;
        }
        if (screen == Screen.SLOTS && slot == 22) spin();
        if (screen == Screen.BLACKJACK) {
            if (slot == 22 && activeBet == 0) deal();
            else if (slot == 21 && activeBet > 0) hit();
            else if (slot == 23 && activeBet > 0) stand();
        }
        if (screen == Screen.ROULETTE) {
            if (slot == 11) roulette(1);
            else if (slot == 13) roulette(0);
            else if (slot == 15) roulette(2);
        }
        if (screen == Screen.UPGRADER && slot == 13) upgrade();
    }

    private void draw() {
        for (int i = 0; i < 27; i++) menu.setItem(i, icon(Items.GRAY_STAINED_GLASS_PANE, " "));
        if (screen == Screen.MENU) {
            menu.setItem(10, icon(Items.GOLD_INGOT, "\u0421\u043b\u043e\u0442\u044b"));
            menu.setItem(12, icon(Items.PAPER, "\u0411\u043b\u044d\u043a\u0434\u0436\u0435\u043a"));
            menu.setItem(14, icon(Items.COMPASS, "\u0420\u0443\u043b\u0435\u0442\u043a\u0430"));
            menu.setItem(16, icon(Items.ANVIL, "\u0410\u043f\u0433\u0440\u0435\u0439\u0434\u0435\u0440"));
            return;
        }
        menu.setItem(18, icon(Items.ARROW, "\u041d\u0430\u0437\u0430\u0434"));
        if (screen != Screen.UPGRADER) {
            menu.setItem(26, icon(Items.EMERALD, "\u0421\u0442\u0430\u0432\u043a\u0430: " + BETS[betIndex] + " (\u043d\u0430\u0436\u043c\u0438, \u0447\u0442\u043e\u0431\u044b \u0441\u043c\u0435\u043d\u0438\u0442\u044c)"));
        }
        if (screen == Screen.SLOTS) {
            menu.setItem(22, icon(Items.LEVER, "\u041a\u0440\u0443\u0442\u0438\u0442\u044c! \u041f\u0430\u0440\u0430 \u0432\u043e\u0437\u0432\u0440\u0430\u0449\u0430\u0435\u0442 \u0441\u0442\u0430\u0432\u043a\u0443, \u0442\u0440\u0438 \u0434\u0430\u044e\u0442 x5-x25"));
        } else if (screen == Screen.ROULETTE) {
            menu.setItem(11, icon(Items.RED_WOOL, "\u041a\u0440\u0430\u0441\u043d\u043e\u0435 x2"));
            menu.setItem(13, icon(Items.GREEN_WOOL, "\u0417\u0435\u0440\u043e x36"));
            menu.setItem(15, icon(Items.BLACK_WOOL, "\u0427\u0451\u0440\u043d\u043e\u0435 x2"));
        } else if (screen == Screen.UPGRADER) {
            menu.setItem(13, icon(Items.ANVIL, "\u0423\u043b\u0443\u0447\u0448\u0438\u0442\u044c 1 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u0437 \u0440\u0443\u043a\u0438 (\u0436\u0435\u043b\u0435\u0437\u043e, \u0437\u043e\u043b\u043e\u0442\u043e, \u0430\u043b\u043c\u0430\u0437)"));
        } else if (screen == Screen.BLACKJACK) {
            drawBlackjack();
        }
    }

    private void spin() {
        int bet = BETS[betIndex];
        if (!pay(bet)) return;
        int a = RANDOM.nextInt(SYMBOLS.length);
        int b = RANDOM.nextInt(SYMBOLS.length);
        int c = RANDOM.nextInt(SYMBOLS.length);
        menu.setItem(12, new ItemStack(SYMBOLS[a]));
        menu.setItem(13, new ItemStack(SYMBOLS[b]));
        menu.setItem(14, new ItemStack(SYMBOLS[c]));
        if (a == b && b == c) win(bet * TRIPLE[a]);
        else if (a == b || b == c || a == c) win(bet);
        else lose();
    }

    private void roulette(int choice) { // 0 \u0437\u0435\u0440\u043e, 1 \u043a\u0440\u0430\u0441\u043d\u043e\u0435, 2 \u0447\u0451\u0440\u043d\u043e\u0435
        int bet = BETS[betIndex];
        if (!pay(bet)) return;
        int number = RANDOM.nextInt(37);
        // \u0443\u043f\u0440\u043e\u0449\u0451\u043d\u043d\u043e: \u043d\u0435\u0447\u0451\u0442\u043d\u044b\u0435 \u043a\u0440\u0430\u0441\u043d\u044b\u0435, \u0447\u0451\u0442\u043d\u044b\u0435 \u0447\u0451\u0440\u043d\u044b\u0435
        int color = number == 0 ? 0 : (number % 2 == 1 ? 1 : 2);
        Item wool = color == 0 ? Items.GREEN_WOOL : (color == 1 ? Items.RED_WOOL : Items.BLACK_WOOL);
        menu.setItem(4, icon(wool, "\u0412\u044b\u043f\u0430\u043b\u043e: " + number));
        say("\u0412\u044b\u043f\u0430\u043b\u043e " + number);
        if (color == choice) win(bet * (choice == 0 ? 36 : 2));
        else lose();
    }

    private void deal() {
        int bet = BETS[betIndex];
        if (!pay(bet)) return;
        activeBet = bet;
        mine.clear();
        dealer.clear();
        mine.add(card());
        mine.add(card());
        dealer.add(card());
        dealer.add(card());
        if (score(mine) == 21) stand();
        else draw();
    }

    private void hit() {
        mine.add(card());
        if (score(mine) > 21) {
            activeBet = 0;
            draw();
            say("\u041f\u0435\u0440\u0435\u0431\u043e\u0440: " + score(mine));
            lose();
        } else if (score(mine) == 21) {
            stand();
        } else {
            draw();
        }
    }

    private void stand() {
        int bet = activeBet;
        activeBet = 0;
        boolean natural = mine.size() == 2 && score(mine) == 21;
        boolean dealerNatural = dealer.size() == 2 && score(dealer) == 21;
        if (!natural) {
            while (score(dealer) < 17) dealer.add(card());
        }
        draw();
        int p = score(mine);
        int d = score(dealer);
        say("\u0423 \u0432\u0430\u0441 " + p + ", \u0443 \u0434\u0438\u043b\u0435\u0440\u0430 " + d);
        if (natural && !dealerNatural) win(bet * 5 / 2);
        else if (dealerNatural && !natural) lose();
        else if (d > 21 || p > d) win(bet * 2);
        else if (p == d) win(bet);
        else lose();
    }

    private void drawBlackjack() {
        for (int i = 0; i < dealer.size() && i < 9; i++) {
            boolean hidden = activeBet > 0 && i > 0;
            menu.setItem(i, hidden ? icon(Items.MAP, "\u0417\u0430\u043a\u0440\u044b\u0442\u0430\u044f \u043a\u0430\u0440\u0442\u0430") : cardIcon(dealer.get(i)));
        }
        for (int i = 0; i < mine.size() && i < 9; i++) menu.setItem(9 + i, cardIcon(mine.get(i)));
        if (activeBet > 0) {
            menu.setItem(21, icon(Items.LIME_WOOL, "\u0415\u0449\u0451 \u043a\u0430\u0440\u0442\u0443 (\u0443 \u0432\u0430\u0441 " + score(mine) + ")"));
            menu.setItem(23, icon(Items.RED_WOOL, "\u0425\u0432\u0430\u0442\u0438\u0442"));
        } else {
            menu.setItem(22, icon(Items.PAPER, "\u0420\u0430\u0437\u0434\u0430\u0442\u044c"));
        }
    }

    private static int card() {
        return 1 + RANDOM.nextInt(13);
    }

    private static int score(List<Integer> hand) {
        int sum = 0;
        boolean ace = false;
        for (int c : hand) {
            sum += Math.min(c, 10);
            if (c == 1) ace = true;
        }
        return ace && sum + 10 <= 21 ? sum + 10 : sum;
    }

    private static ItemStack cardIcon(int c) {
        String name = c == 1 ? "\u0422\u0443\u0437" : c == 11 ? "\u0412\u0430\u043b\u0435\u0442" : c == 12 ? "\u0414\u0430\u043c\u0430" : c == 13 ? "\u041a\u043e\u0440\u043e\u043b\u044c" : String.valueOf(c);
        ItemStack stack = icon(Items.PAPER, name);
        stack.setCount(c);
        return stack;
    }

    private void upgrade() {
        ItemStack hand = player.getMainHandItem();
        for (int i = 0; i < TIERS.length - 1; i++) {
            if (hand.getItem() != TIERS[i]) continue;
            double chance = 0.9 * VALUES[i] / VALUES[i + 1];
            hand.shrink(1);
            if (RANDOM.nextDouble() < chance) {
                give(new ItemStack(TIERS[i + 1]));
                say("\u0410\u043f\u0433\u0440\u0435\u0439\u0434 \u0443\u0434\u0430\u043b\u0441\u044f! \u0428\u0430\u043d\u0441 \u0431\u044b\u043b " + Math.round(chance * 100) + "%");
                sound(true);
            } else {
                say("\u041f\u0440\u0435\u0434\u043c\u0435\u0442 \u0441\u0433\u043e\u0440\u0435\u043b. \u0428\u0430\u043d\u0441 \u0431\u044b\u043b " + Math.round(chance * 100) + "%");
                sound(false);
            }
            player.inventoryMenu.broadcastChanges();
            return;
        }
        say("\u0412\u043e\u0437\u044c\u043c\u0438\u0442\u0435 \u0432 \u0440\u0443\u043a\u0443 \u0436\u0435\u043b\u0435\u0437\u043d\u044b\u0439 \u0441\u043b\u0438\u0442\u043e\u043a, \u0437\u043e\u043b\u043e\u0442\u043e\u0439 \u0441\u043b\u0438\u0442\u043e\u043a \u0438\u043b\u0438 \u0430\u043b\u043c\u0430\u0437");
    }

    private boolean pay(int amount) {
        PlayerInventory inv = player.inventory;
        int have = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() == Items.EMERALD) have += inv.getItem(i).getCount();
        }
        if (have < amount) {
            say("\u041d\u0435 \u0445\u0432\u0430\u0442\u0430\u0435\u0442 \u0438\u0437\u0443\u043c\u0440\u0443\u0434\u043e\u0432: \u043d\u0443\u0436\u043d\u043e " + amount);
            return false;
        }
        int left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.getItem() != Items.EMERALD) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        return true;
    }

    private void win(int amount) {
        int left = amount;
        while (left > 0) {
            int n = Math.min(left, 64);
            give(new ItemStack(Items.EMERALD, n));
            left -= n;
        }
        say("\u0412\u044b \u043f\u043e\u043b\u0443\u0447\u0438\u043b\u0438 \u0438\u0437\u0443\u043c\u0440\u0443\u0434\u043e\u0432: " + amount);
        sound(true);
    }

    private void lose() {
        say("\u0421\u0442\u0430\u0432\u043a\u0430 \u043f\u0440\u043e\u0438\u0433\u0440\u0430\u043d\u0430");
        sound(false);
    }

    private void give(ItemStack stack) {
        if (!player.inventory.add(stack)) player.drop(stack, false);
    }

    private void say(String text) {
        player.displayClientMessage(new StringTextComponent(text), false);
    }

    private void sound(boolean good) {
        player.playNotifySound(good ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO,
                SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    private static ItemStack icon(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(new StringTextComponent(name));
        return stack;
    }
}
