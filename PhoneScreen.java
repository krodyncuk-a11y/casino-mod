package com.example.casino;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.ITextComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Экран смартфона. Только рисует и передаёт нажатия: всё решает сервер. */
public class PhoneScreen extends ContainerScreen<PhoneMenu> {
    private static final int W = 184, H = 238;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFF9AA0B4, GREEN = 0xFF2ECC71, RED = 0xFFE74C3C;
    private static final int GOLD = 0xFFF1C40F, BLUE = 0xFF3498DB, CARD = 0xFF252A40, DARK = 0xFF151828;

    private final List<int[]> hits = new ArrayList<>();
    private final Map<Integer, Long> dealt = new HashMap<>();
    private final Map<Integer, String> cardNames = new HashMap<>();

    private String app = "";
    private int round = 0;
    private long openedAt = System.currentTimeMillis();
    private long animStart = 0, animLength = 0;
    private boolean revealed = true;
    private double shownMoney = -1;
    private long frozenMoney = 0;
    private String toast = "";
    private long toastAt = 0;
    private int toastColor = GREEN;
    private int mx, my;
    private ItemStack hovered = ItemStack.EMPTY;

    public PhoneScreen(PhoneMenu menu, PlayerInventory inv, ITextComponent title) {
        super(menu, inv, title);
        xSize = W;
        ySize = H;
    }

    // ---------- состояние ----------

    private ItemStack stack(int slot) {
        return container.inventorySlots.get(slot).getStack();
    }

    private CompoundNBT state() {
        CompoundNBT tag = stack(0).getTag();
        return tag == null ? new CompoundNBT() : tag;
    }

    private static String name(ItemStack s) {
        return s.isEmpty() ? "" : s.getDisplayName().getString();
    }

    private static List<String> lore(ItemStack s) {
        List<String> out = new ArrayList<>();
        CompoundNBT display = s.getChildTag("display");
        if (display == null) return out;
        ListNBT list = display.getList("Lore", 8);
        for (int i = 0; i < list.size(); i++) {
            out.add(new JsonParser().parse(list.getString(i)).getAsJsonObject().get("text").getAsString());
        }
        return out;
    }

    private void sound(SoundEvent event, float pitch) {
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(event, 0.7F, pitch);
    }

    private float progress() {
        if (animLength == 0) return 1F;
        return Math.min(1F, (System.currentTimeMillis() - animStart) / (float) animLength);
    }

    private static float ease(float t) {
        return 1F - (1F - t) * (1F - t) * (1F - t);
    }

    private boolean busy() {
        return progress() < 1F;
    }

    private void update() {
        CompoundNBT s = state();
        if (!s.contains("app")) return;
        if (!s.getString("app").equals(app)) {
            app = s.getString("app");
            round = s.getInt("round");
            openedAt = System.currentTimeMillis();
            animLength = 0;
            revealed = true;
            dealt.clear();
            cardNames.clear();
        }
        if (shownMoney < 0) {
            shownMoney = s.getLong("money");
            frozenMoney = s.getLong("money");
        }
        if (s.getInt("round") != round) {
            round = s.getInt("round");
            animStart = System.currentTimeMillis();
            animLength = app.equals("Parcels") ? 2200 : app.equals("Race") ? 4000 : 3000;
            revealed = false;
        }
        if (!revealed && !busy()) {
            revealed = true;
            boolean good = app.equals("Parcels") || s.getBoolean("win");
            sound(good ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, 1F);
        }
        if (!busy()) frozenMoney = s.getLong("money");
        shownMoney += (frozenMoney - shownMoney) * 0.12;
        if (Math.abs(frozenMoney - shownMoney) < 1) shownMoney = frozenMoney;
    }

    @Override
    public void tick() {
        super.tick();
        if (busy() && !app.equals("Parcels")) sound(SoundEvents.UI_BUTTON_CLICK, 1.8F - progress());
        else if (busy()) sound(SoundEvents.ENTITY_ITEM_PICKUP, 0.6F + progress());
    }

    // ---------- рисование ----------

    private void round(MatrixStack ms, int x, int y, int w, int h, int color) {
        fill(ms, x + 2, y, x + w - 2, y + h, color);
        fill(ms, x + 1, y + 1, x + 2, y + h - 1, color);
        fill(ms, x + w - 2, y + 1, x + w - 1, y + h - 1, color);
        fill(ms, x, y + 2, x + 1, y + h - 2, color);
        fill(ms, x + w - 1, y + 2, x + w, y + h - 2, color);
    }

    private void text(MatrixStack ms, String s, int x, int y, int color) {
        font.drawString(ms, s, x, y, color);
    }

    private void center(MatrixStack ms, String s, int cx, int y, int color) {
        while (s.length() > 1 && font.getStringWidth(s) > W - 16) s = s.substring(0, s.length() - 1);
        font.drawString(ms, s, cx - font.getStringWidth(s) / 2F, y, color);
    }

    private void item(ItemStack s, int x, int y, float scale) {
        RenderSystem.pushMatrix();
        RenderSystem.translatef(x, y, 0);
        RenderSystem.scalef(scale, scale, 1);
        itemRenderer.renderItemAndEffectIntoGUI(s, 0, 0);
        itemRenderer.renderItemOverlays(font, s, 0, 0);
        RenderSystem.popMatrix();
    }

    private boolean over(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Кнопка с подсветкой; нажатие уходит в указанный слот. */
    private void button(MatrixStack ms, int slot, String label, int x, int y, int w, int h, int color) {
        boolean hot = over(x, y, w, h) && !busy();
        if (hot) round(ms, x - 1, y - 1, w + 2, h + 2, WHITE);
        round(ms, x, y, w, h, busy() ? 0xFF555A6E : color);
        center(ms, label, x + w / 2, y + (h - 8) / 2, WHITE);
        hits.add(new int[]{x, y, w, h, slot});
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float partial) {
        update();
        mx = mouseX;
        my = mouseY;
        hits.clear();
        hovered = ItemStack.EMPTY;
        renderBackground(ms);

        int l = guiLeft, t = guiTop;
        round(ms, l - 3, t - 3, W + 6, H + 6, 0xFF3A3F4B);
        round(ms, l, t, W, H, 0xFF05060A);
        fillGradient(ms, l + 4, t + 4, l + W - 4, t + H - 4, 0xFF232A4D, 0xFF0E1020);

        // строка состояния
        long time = minecraft.world == null ? 0 : (minecraft.world.getDayTime() + 6000) % 24000;
        text(ms, String.format("%02d:%02d", time / 1000, time % 1000 * 60 / 1000), l + 10, t + 8, WHITE);
        round(ms, l + W / 2 - 22, t + 6, 44, 10, 0xFF000000);
        for (int i = 0; i < 4; i++) fill(ms, l + W - 40 + i * 4, t + 14 - i * 2, l + W - 37 + i * 4, t + 15, WHITE);
        fill(ms, l + W - 20, t + 8, l + W - 10, t + 15, GREEN);

        round(ms, l + 8, t + 20, W - 16, 18, DARK);
        text(ms, "Баланс", l + 14, t + 25, GRAY);
        String money = Math.round(Math.max(0, shownMoney)) + "$";
        text(ms, money, l + W - 14 - font.getStringWidth(money), t + 25, GREEN);

        // плавный выезд нового раздела
        int slide = Math.round((1F - ease(Math.min(1F, (System.currentTimeMillis() - openedAt) / 250F))) * 50);
        int x = l + slide, y = t + 42;
        switch (app) {
            case "Home": home(ms, x, y); break;
            case "Sell": sell(ms, x, y); break;
            case "Shop": shop(ms, x, y); break;
            case "Parcels": parcels(ms, x, y); break;
            case "Slots": slots(ms, x, y); break;
            case "Blackjack": blackjack(ms, x, y); break;
            case "Upgrader": upgrader(ms, x, y); break;
            case "Race": race(ms, x, y); break;
            case "Roulette": roulette(ms, x, y); break;
            default: break;
        }

        // нижняя панель: домой
        if (!app.equals("Home")) {
            button(ms, 45, "< Домой", l + W / 2 - 30, t + H - 20, 60, 13, 0xFF3D4466);
        } else {
            round(ms, l + W / 2 - 28, t + H - 10, 56, 3, WHITE);
        }

        long since = System.currentTimeMillis() - toastAt;
        if (since < 1200) center(ms, toast, l + W / 2, t + H - 34 - (int) (since / 80), toastColor);
        if (!hovered.isEmpty()) renderTooltip(ms, hovered, mouseX, mouseY);
    }

    private void home(MatrixStack ms, int x, int y) {
        int[] slots = {10, 12, 14, 28, 30, 32, 34, 40};
        String[] labels = {"Продажа", "Магазин", "Посылки", "Слоты", "21 очко", "Апгрейд", "Скачки", "Рулетка"};
        int[] colors = {0xFF27AE60, 0xFF2980B9, 0xFF8E5B3A, 0xFFD4A017, 0xFF16A085, 0xFF7F8C8D, 0xFFC0392B, 0xFF8E44AD};
        for (int i = 0; i < slots.length; i++) {
            int bx = x + 18 + (i % 3) * 56, by = y + 6 + (i / 3) * 52;
            // значки появляются по очереди
            float pop = ease(Math.max(0, Math.min(1F, (System.currentTimeMillis() - openedAt - i * 40) / 250F)));
            if (pop <= 0) continue;
            int size = Math.round(36 * pop) + (over(bx, by, 36, 36) ? 4 : 0);
            int off = (36 - size) / 2;
            round(ms, bx + off, by + off, size, size, colors[i]);
            item(stack(slots[i]), bx + 6, by + 6, 1.5F);
            center(ms, labels[i], bx + 18, by + 40, WHITE);
            hits.add(new int[]{bx, by, 36, 36, slots[i]});
        }
    }

    private void inventory(MatrixStack ms, int x, int y) {
        round(ms, x + 8, y - 3, 168, 80, DARK);
        for (int i = 0; i < 36; i++) {
            int bx = x + 11 + (i % 9) * 18, by = y + (i / 9) * 18 + (i >= 27 ? 3 : 0);
            boolean hot = over(bx, by, 17, 17);
            fill(ms, bx, by, bx + 17, by + 17, hot ? 0xFF4A5380 : CARD);
            ItemStack s = stack(54 + i);
            if (!s.isEmpty()) item(s, bx, by, 1F);
            if (hot) hovered = s;
            hits.add(new int[]{bx, by, 17, 17, 54 + i});
        }
    }

    private void sell(MatrixStack ms, int x, int y) {
        center(ms, "Продажа вещей", x + W / 2, y + 4, WHITE);
        center(ms, "Нажми на предмет, чтобы продать", x + W / 2, y + 18, GRAY);
        inventory(ms, x, y + 76);
        if (!hovered.isEmpty()) {
            boolean ok = Prices.canSell(hovered);
            round(ms, x + 24, y + 36, 136, 28, CARD);
            item(hovered, x + 30, y + 42, 1F);
            text(ms, ok ? "+" + Prices.sell(hovered) + "$" : "Не продаётся", x + 54, y + 46, ok ? GREEN : RED);
        }
    }

    private void shop(MatrixStack ms, int x, int y) {
        center(ms, "Магазин", x + W / 2, y + 2, WHITE);
        String price = "Выбери товар";
        for (int i = 0; i < 36; i++) {
            ItemStack s = stack(9 + i);
            if (s.isEmpty()) continue;
            int bx = x + 11 + (i % 6) * 27, by = y + 16 + (i / 6) * 27;
            boolean hot = over(bx, by, 25, 25);
            round(ms, bx, by, 25, 25, hot ? BLUE : CARD);
            item(s, bx + 4, by + 4, 1F);
            if (hot && !lore(s).isEmpty()) {
                price = lore(s).get(0);
                hovered = s;
            }
            hits.add(new int[]{bx, by, 25, 25, 9 + i});
        }
        center(ms, price, x + W / 2, y + 156, GOLD);
    }

    private void parcels(MatrixStack ms, int x, int y) {
        if (busy()) {
            float p = progress();
            int shake = (int) (Math.sin(System.currentTimeMillis() / 30.0) * 8 * p);
            item(new ItemStack(Items.CHEST), x + W / 2 - 32 + shake, y + 40, 4F);
            center(ms, "Открываем посылку...", x + W / 2, y + 122, WHITE);
            round(ms, x + 32, y + 140, 120, 6, DARK);
            round(ms, x + 32, y + 140, Math.max(4, (int) (120 * p)), 6, GOLD);
            return;
        }
        if (state().contains("prize")) {
            ItemStack prize = ItemStack.read(state().getCompound("prize"));
            round(ms, x + 20, y + 2, 144, 40, 0xFF4A3F12);
            item(prize, x + 28, y + 6, 2F);
            text(ms, "Выпало: x" + prize.getCount(), x + 68, y + 10, GOLD);
            String n = name(prize);
            text(ms, n.length() > 16 ? n.substring(0, 16) : n, x + 68, y + 24, WHITE);
        } else {
            center(ms, "Выбери посылку", x + W / 2, y + 18, WHITE);
        }
        int[] slots = {20, 22, 24};
        int[] colors = {0xFF5D6D7E, 0xFF2471A3, 0xFF7D3C98};
        for (int i = 0; i < 3; i++) {
            ItemStack s = stack(slots[i]);
            int by = y + 48 + i * 40;
            round(ms, x + 14, by, 156, 36, over(x + 14, by, 156, 36) ? 0xFF3D4466 : CARD);
            round(ms, x + 18, by + 4, 28, 28, colors[i]);
            item(s, x + 24, by + 10, 1F);
            text(ms, name(s), x + 52, by + 8, WHITE);
            if (!lore(s).isEmpty()) text(ms, lore(s).get(0), x + 52, by + 21, GOLD);
            hits.add(new int[]{x + 14, by, 156, 36, slots[i]});
        }
    }

    private void result(MatrixStack ms, int x, int y) {
        boolean wait = busy();
        String s = wait ? "..." : name(stack(13));
        round(ms, x + 8, y, 168, 16, DARK);
        center(ms, s, x + W / 2, y + 4, wait ? GRAY : GOLD);
    }

    private void bet(MatrixStack ms, int x, int y) {
        button(ms, 49, name(stack(49)), x + 30, y, 124, 14, 0xFF7D6608);
    }

    private void slots(MatrixStack ms, int x, int y) {
        result(ms, x, y);
        round(ms, x + 12, y + 24, 160, 72, 0xFFB7950B);
        ItemStack[] symbols = {new ItemStack(Items.COAL), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT),
            new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD)};
        long elapsed = System.currentTimeMillis() - animStart;
        for (int i = 0; i < 3; i++) {
            int rx = x + 20 + i * 50;
            round(ms, rx, y + 32, 44, 56, 0xFFF4F6F7);
            // барабаны останавливаются по очереди
            boolean spinning = busy() && elapsed < 1400 + i * 700;
            if (spinning) {
                int frame = (int) (elapsed / 80) + i;
                int shift = (int) (elapsed % 80) / 6 - 6;
                item(symbols[frame % 5], rx + 6, y + 44 + shift, 2F);
            } else {
                item(stack(21 + i), rx + 6, y + 44, 2F);
            }
        }
        center(ms, "x4  x7  x15  x50  x200", x + W / 2, y + 102, GRAY);
        button(ms, 31, "КРУТИТЬ", x + 40, y + 118, 104, 22, RED);
        bet(ms, x, y + 148);
    }

    private void card(MatrixStack ms, int slot, int tx, int ty) {
        String n = name(stack(slot));
        if (n.isEmpty()) {
            dealt.remove(slot);
            cardNames.remove(slot);
            return;
        }
        if (!n.equals(cardNames.get(slot))) {
            cardNames.put(slot, n);
            dealt.put(slot, System.currentTimeMillis() + dealt.size() % 4 * 120L);
            sound(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.3F);
        }
        float p = ease(Math.max(0, Math.min(1F, (System.currentTimeMillis() - dealt.get(slot)) / 300F)));
        if (p <= 0) return;
        int cx = (int) (guiLeft + W - 30 + (tx - (guiLeft + W - 30)) * p);
        int cy = (int) (guiTop + 50 + (ty - (guiTop + 50)) * p);
        boolean hidden = n.startsWith("Закрытая");
        round(ms, cx, cy, 24, 34, hidden ? 0xFF922B21 : WHITE);
        String label = hidden ? "?" : n.equals("10") ? "10" : n.substring(0, 1);
        center(ms, label, cx + 12, cy + 13, hidden ? WHITE : 0xFF111111);
    }

    private void blackjack(MatrixStack ms, int x, int y) {
        result(ms, x, y);
        round(ms, x + 8, y + 19, 168, 110, 0xFF145A32);
        text(ms, "Дилер", x + 14, y + 23, GRAY);
        for (int i = 0; i < 9; i++) card(ms, 18 + i, x + 14 + i * 16, y + 34);
        text(ms, name(stack(31)).isEmpty() ? "Ты" : name(stack(31)), x + 14, y + 74, GRAY);
        for (int i = 0; i < 9; i++) card(ms, 36 + i, x + 14 + i * 16, y + 86);
        if (name(stack(50)).isEmpty()) {
            button(ms, 52, "РАЗДАТЬ", x + 40, y + 134, 104, 16, GREEN);
            bet(ms, x, y + 156);
        } else {
            button(ms, 50, "Ещё", x + 8, y + 134, 52, 18, GREEN);
            button(ms, 52, "Хватит", x + 66, y + 134, 52, 18, RED);
            if (!name(stack(53)).isEmpty()) button(ms, 53, "x2", x + 124, y + 134, 52, 18, GOLD);
            center(ms, name(stack(49)), x + W / 2, y + 160, GOLD);
        }
    }

    private void upgrader(MatrixStack ms, int x, int y) {
        result(ms, x, y - 2);
        double chance = busy() || !revealed ? state().getDouble("odds") : state().getDouble("chance");
        int cx = x + W / 2, cy = y + 48;
        for (int i = 0; i < 60; i++) {
            double a = i / 60.0 * Math.PI * 2 - Math.PI / 2;
            int px = cx + (int) Math.round(Math.cos(a) * 28), py = cy + (int) Math.round(Math.sin(a) * 28);
            fill(ms, px - 1, py - 1, px + 2, py + 2, i / 60.0 < chance ? GREEN : 0xFF4A4F63);
        }
        if (state().getInt("round") > 0) {
            // стрелка останавливается в зелёной зоне только при успехе
            double c = state().getDouble("odds");
            double stop = state().getBoolean("win") ? c * 0.5 : c + (1 - c) * 0.5;
            double a = (ease(progress()) * (4 + stop)) * Math.PI * 2 - Math.PI / 2;
            for (int r = 16; r <= 24; r += 2) {
                int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
                fill(ms, px - 1, py - 1, px + 1, py + 1, WHITE);
            }
        }
        center(ms, String.format("%.0f%%", chance * 100), cx, cy - 4, WHITE);
        round(ms, x + 14, y + 34, 30, 30, CARD);
        if (!stack(20).isEmpty()) item(stack(20), x + 21, y + 41, 1F);
        round(ms, x + 140, y + 34, 30, 30, over(x + 140, y + 34, 30, 30) ? BLUE : CARD);
        item(stack(24), x + 147, y + 41, 1F);
        if (over(x + 140, y + 34, 30, 30)) hovered = stack(24);
        hits.add(new int[]{x + 140, y + 34, 30, 30, 24});
        text(ms, "Ставка", x + 12, y + 68, GRAY);
        text(ms, "Цель", x + 144, y + 68, GRAY);
        button(ms, 31, "УЛУЧШИТЬ", x + 52, y + 82, 80, 13, 0xFF6C3483);
        inventory(ms, x, y + 100);
    }

    private void race(MatrixStack ms, int x, int y) {
        result(ms, x, y);
        int[] slots = {28, 30, 32, 34};
        int winner = state().getInt("winner");
        boolean raced = state().getInt("round") > 0;
        for (int i = 0; i < 4; i++) {
            int ly = y + 20 + i * 32;
            boolean hot = over(x + 8, ly, 168, 29) && !busy();
            round(ms, x + 8, ly, 168, 29, hot ? 0xFF6E5A3C : 0xFF4E3B24);
            for (int k = 0; k < 6; k++) fill(ms, x + 160, ly + 2 + k * 4, x + 164, ly + 4 + k * 4, WHITE);
            float run = 0;
            if (raced) {
                float p = progress();
                float speed = i == winner ? 1F : 0.82F + i * 0.03F;
                run = Math.min(1F, p * speed + (float) Math.sin(p * 14 + i * 2) * 0.05F * (1 - p));
            }
            int bob = busy() ? (int) (Math.abs(Math.sin(System.currentTimeMillis() / 90.0 + i)) * 3) : 0;
            text(ms, name(stack(slots[i])), x + 30, ly + 3, WHITE);
            item(stack(slots[i]), x + 10 + (int) (Math.max(0, run) * 134), ly + 12 - bob, 1F);
            hits.add(new int[]{x + 8, ly, 168, 29, slots[i]});
        }
        bet(ms, x, y + 156);
    }

    private void roulette(MatrixStack ms, int x, int y) {
        result(ms, x, y);
        int number = state().getInt("number");
        float turns = state().getInt("round") > 0 ? ease(progress()) : 1F;
        double position = number + 37 * 3 * turns;
        int base = (int) Math.floor(position);
        float part = (float) (position - base);
        for (int i = -3; i <= 3; i++) {
            int n = Math.floorMod(base + i, 37);
            int cx = x + W / 2 - 11 + Math.round((i - part) * 24);
            if (cx < x + 6 || cx > x + W - 28) continue;
            round(ms, cx, y + 36, 22, 40, n == 0 ? 0xFF1E8449 : n % 2 == 1 ? 0xFFC0392B : 0xFF17202A);
            center(ms, String.valueOf(n), cx + 11, y + 52, WHITE);
        }
        fill(ms, x + W / 2 - 1, y + 28, x + W / 2 + 1, y + 36, GOLD);
        fill(ms, x + W / 2 - 1, y + 76, x + W / 2 + 1, y + 84, GOLD);
        button(ms, 29, "Красное x2", x + 8, y + 100, 80, 24, 0xFFC0392B);
        button(ms, 33, "Чёрное x2", x + 96, y + 100, 80, 24, 0xFF17202A);
        button(ms, 31, "Зеро x36", x + 52, y + 128, 80, 18, 0xFF1E8449);
        bet(ms, x, y + 154);
    }

    // ---------- ввод ----------

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack ms, float partial, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int buttonId) {
        if (buttonId != 0) return true;
        for (int[] h : hits) {
            if (mouseX >= h[0] && mouseX < h[0] + h[2] && mouseY >= h[1] && mouseY < h[1] + h[3]) {
                // пока идёт анимация, можно только выйти домой
                if (busy() && h[4] != 45) return true;
                if (app.equals("Sell") && h[4] >= 54 && Prices.canSell(stack(h[4]))) {
                    showToast("+" + Prices.sell(stack(h[4])) + "$", GREEN);
                } else if (app.equals("Shop") && h[4] >= 9 && h[4] < 45 && !lore(stack(h[4])).isEmpty()) {
                    long price = Long.parseLong(lore(stack(h[4])).get(0).replaceAll("\\D", ""));
                    if (price <= state().getLong("money")) showToast("-" + price + "$", GOLD);
                    else showToast("Не хватает денег", RED);
                }
                sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
                minecraft.playerController.windowClick(container.windowId, h[4], 0, ClickType.PICKUP, minecraft.player);
                return true;
            }
        }
        return true;
    }

    private void showToast(String s, int color) {
        toast = s;
        toastColor = color;
        toastAt = System.currentTimeMillis();
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int buttonId) {
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int buttonId, double dx, double dy) {
        return true;
    }
}
