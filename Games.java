package com.example.casino;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.SoundEvents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Игры. Только игровые деньги. */
final class Games {
    private static final Random RANDOM = new Random();
    private static final int[] BETS = {10, 50, 100, 500, 1000, 5000};

    /** Общая часть: выбор ставки и строка с результатом. */
    abstract static class Game extends App {
        protected int bet = 0;
        protected String result = "Сделай ставку";

        Game(PhoneMenu menu) {
            super(menu);
        }

        protected void drawBet() {
            menu.button(49, Items.GOLD_NUGGET, "Ставка: " + BETS[bet] + "$",
                () -> bet = (bet + 1) % BETS.length, "Нажми, чтобы изменить");
            menu.set(13, Util.icon(Items.BOOK, result));
        }

        protected boolean pay() {
            if (Money.take(menu.player, BETS[bet])) return true;
            menu.fail("Не хватает денег");
            return false;
        }

        protected void win(long amount) {
            Money.add(menu.player, amount);
        }
    }

    static class Slots extends Game {
        private final Item[] symbols = {Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD};
        private final int[] weights = {35, 30, 20, 10, 5};
        private final int[] triple = {4, 7, 15, 50, 200};
        private final int[] reels = {0, 1, 2};

        Slots(PhoneMenu menu) {
            super(menu);
        }

        private int roll() {
            int r = RANDOM.nextInt(100);
            int i = 0;
            while (r >= weights[i]) r -= weights[i++];
            return i;
        }

        @Override
        void draw() {
            drawBet();
            for (int i = 0; i < 3; i++) menu.set(21 + i, new ItemStack(symbols[reels[i]]));
            menu.button(31, Items.LEVER, "Крутить", () -> {
                if (!pay()) return;
                for (int i = 0; i < 3; i++) reels[i] = roll();
                long prize = 0;
                if (reels[0] == reels[1] && reels[1] == reels[2]) prize = (long) BETS[bet] * triple[reels[0]];
                else if (reels[0] == reels[1] || reels[1] == reels[2] || reels[0] == reels[2]) prize = BETS[bet] / 2;
                if (prize > 0) win(prize);
                extra.putBoolean("win", prize > 0);
                round++;
                result = prize > 0 ? "Выплата " + prize + "$" : "Мимо";
            }, "Три угля x4, железа x7, золота x15", "алмаза x50, изумруда x200", "Пара возвращает половину");
        }
    }

    static class Blackjack extends Game {
        private final List<Integer> deck = new ArrayList<>();
        private final List<Integer> mine = new ArrayList<>();
        private final List<Integer> dealer = new ArrayList<>();
        private boolean playing = false;
        private long stake;

        Blackjack(PhoneMenu menu) {
            super(menu);
        }

        private static int score(List<Integer> hand) {
            int sum = 0, aces = 0;
            for (int card : hand) {
                int rank = card % 13;
                if (rank == 0) {
                    aces++;
                    sum += 11;
                } else sum += Math.min(10, rank + 1);
            }
            while (sum > 21 && aces-- > 0) sum -= 10;
            return sum;
        }

        private static ItemStack card(int card) {
            String[] names = {"Туз", "2", "3", "4", "5", "6", "7", "8", "9", "10", "Валет", "Дама", "Король"};
            return Util.icon(Items.PAPER, names[card % 13]);
        }

        private void hit(List<Integer> hand) {
            hand.add(deck.remove(deck.size() - 1));
        }

        @Override
        void draw() {
            drawBet();
            for (int i = 0; i < dealer.size() && i < 9; i++) {
                menu.set(18 + i, playing && i == 1 ? Util.icon(Items.MAP, "Закрытая карта") : card(dealer.get(i)));
            }
            for (int i = 0; i < mine.size() && i < 9; i++) menu.set(36 + i, card(mine.get(i)));
            if (!mine.isEmpty()) menu.set(31, Util.icon(Items.NAME_TAG, "У тебя: " + score(mine)));
            if (!playing) {
                menu.button(52, Items.LIME_WOOL, "Раздать", this::deal);
                return;
            }
            // во время партии ставку менять нельзя
            menu.button(49, Items.GOLD_NUGGET, "В игре: " + stake + "$", () -> { });
            menu.button(50, Items.LIME_WOOL, "Ещё", () -> {
                hit(mine);
                if (score(mine) >= 21) stand();
            });
            menu.button(52, Items.RED_WOOL, "Хватит", this::stand);
            if (mine.size() == 2) {
                menu.button(53, Items.GOLD_BLOCK, "Удвоить", () -> {
                    if (!Money.take(menu.player, stake)) {
                        menu.fail("Не хватает денег");
                        return;
                    }
                    stake *= 2;
                    hit(mine);
                    stand();
                });
            }
        }

        private void deal() {
            if (!pay()) return;
            stake = BETS[bet];
            deck.clear();
            mine.clear();
            dealer.clear();
            for (int i = 0; i < 52; i++) deck.add(i);
            Collections.shuffle(deck, RANDOM);
            for (int i = 0; i < 2; i++) {
                hit(mine);
                hit(dealer);
            }
            playing = true;
            result = "Твой ход";
            if (score(mine) == 21 || score(dealer) == 21) stand();
        }

        private void stand() {
            if (!playing) return;
            playing = false;
            int me = score(mine);
            boolean myNatural = me == 21 && mine.size() == 2;
            boolean dealerNatural = score(dealer) == 21 && dealer.size() == 2;
            if (me <= 21 && !myNatural && !dealerNatural) {
                while (score(dealer) < 17) hit(dealer);
            }
            int other = score(dealer);
            if (myNatural && !dealerNatural) {
                win(stake * 5 / 2);
                result = "Блэкджек! " + (stake * 5 / 2) + "$";
            } else if (me > 21 || (dealerNatural && !myNatural)) {
                result = "Проигрыш";
            } else if (other > 21 || me > other) {
                win(stake * 2);
                result = "Победа! " + (stake * 2) + "$";
            } else if (me == other) {
                Money.add(menu.player, stake);
                result = "Ничья, ставка возвращена";
            } else {
                result = "Проигрыш";
            }
        }

        /** Если закрыть телефон посреди партии, засчитывается «Хватит». */
        @Override
        void close() {
            stand();
        }
    }

    static class Upgrader extends App {
        private int slot = -1;
        private int target = 0;
        private String result = "Нажми на предмет в инвентаре";

        Upgrader(PhoneMenu menu) {
            super(menu);
        }

        private ItemStack chosen() {
            return slot < 0 ? ItemStack.EMPTY : menu.player.inventory.mainInventory.get(slot);
        }

        @Override
        void inventoryClick(ItemStack stack) {
            if (!Prices.canSell(stack)) return;
            for (int i = 0; i < menu.player.inventory.mainInventory.size(); i++) {
                if (menu.player.inventory.mainInventory.get(i) == stack) slot = i;
            }
            result = "Выбери цель и жми наковальню";
        }

        @Override
        void draw() {
            ItemStack stake = chosen();
            Item[] shop = Prices.shop();
            Item goal = shop[target];
            double chance = stake.isEmpty() ? 0 : Math.min(0.75, 0.9 * Prices.sell(stake) / (Prices.buy(goal) / 3.0));
            menu.set(13, Util.icon(Items.BOOK, result));
            if (!stake.isEmpty()) menu.set(20, stake.copy());
            menu.button(24, new ItemStack(goal), () -> target = (target + 1) % shop.length);
            menu.set(33, Util.icon(Items.PAPER, "Цель выше. Нажми на неё, чтобы сменить"));
            extra.putDouble("chance", chance);
            menu.button(31, Items.ANVIL, "Апгрейд: шанс " + String.format("%.1f", chance * 100) + "%", () -> {
                ItemStack now = chosen();
                if (now.isEmpty() || !Prices.canSell(now)) return;
                if (Prices.sell(now) >= Prices.buy(goal) / 3) {
                    menu.fail("Цель должна быть дороже ставки");
                    return;
                }
                double odds = Math.min(0.75, 0.9 * Prices.sell(now) / (Prices.buy(goal) / 3.0));
                now.setCount(0);
                slot = -1;
                boolean success = RANDOM.nextDouble() < odds;
                extra.putBoolean("win", success);
                extra.putDouble("odds", odds);
                round++;
                if (success) {
                    Util.give(menu.player, new ItemStack(goal));
                    result = "Успех!";
                } else {
                    result = "Предмет сгорел";
                }
            }, "При неудаче предмет пропадает");
        }
    }

    static class Race extends Game {
        private final String[] horses = {"Буран", "Гром", "Молния", "Тыква"};
        private final Item[] icons = {Items.WHITE_WOOL, Items.GRAY_WOOL, Items.YELLOW_WOOL, Items.ORANGE_WOOL};
        private final int[] weights = {42, 30, 19, 9};
        private final double[] odds = {2.1, 3.0, 4.7, 10.0};

        Race(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            drawBet();
            for (int i = 0; i < horses.length; i++) {
                int pick = i;
                menu.button(28 + i * 2, icons[i], horses[i] + " x" + odds[i], () -> {
                    if (!pay()) return;
                    int r = RANDOM.nextInt(100);
                    int winner = 0;
                    while (r >= weights[winner]) r -= weights[winner++];
                    extra.putInt("winner", winner);
                    extra.putBoolean("win", winner == pick);
                    round++;
                    if (winner == pick) {
                        long prize = Math.round(BETS[bet] * odds[pick]);
                        win(prize);
                        result = "Победил " + horses[winner] + "! +" + prize + "$";
                    } else {
                        result = "Победил " + horses[winner] + ", ставка сгорела";
                    }
                }, "Нажми, чтобы поставить");
            }
        }
    }

    static class Roulette extends Game {
        Roulette(PhoneMenu menu) {
            super(menu);
        }

        @Override
        void draw() {
            drawBet();
            color(29, Items.RED_WOOL, "Красное x2", 1, 2);
            color(31, Items.GREEN_WOOL, "Зеро x36", 0, 36);
            color(33, Items.BLACK_WOOL, "Чёрное x2", 2, 2);
        }

        private void color(int slot, Item icon, String name, int color, int multiplier) {
            menu.button(slot, icon, name, () -> {
                if (!pay()) return;
                int n = RANDOM.nextInt(37);
                // упрощённо: нечётные красные, чётные чёрные
                int rolled = n == 0 ? 0 : (n % 2 == 1 ? 1 : 2);
                String label = n + (rolled == 0 ? " зеро" : rolled == 1 ? " красное" : " чёрное");
                extra.putInt("number", n);
                extra.putBoolean("win", rolled == color);
                round++;
                if (rolled == color) {
                    win((long) BETS[bet] * multiplier);
                    result = "Выпало " + label + ". Победа!";
                } else {
                    result = "Выпало " + label + ". Мимо";
                }
            });
        }
    }
}
