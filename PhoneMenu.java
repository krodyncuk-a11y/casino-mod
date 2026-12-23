package com.example.casino;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.IItemProvider;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;

import java.util.HashMap;
import java.util.Map;

/**
 * Экран телефона: обычный интерфейс сундука, где предметы служат кнопками.
 * Вся логика выполняется на сервере, поэтому деньги нельзя накрутить с клиента.
 */
public class PhoneMenu extends Container {
    private static final int SIZE = 54;
    private final Inventory screen;
    private final Map<Integer, Runnable> buttons = new HashMap<>();
    final ServerPlayerEntity player;
    private App app;

    /** Клиентская копия: только показывает то, что прислал сервер. */
    PhoneMenu(int id, PlayerInventory inv) {
        this(id, inv, new Inventory(SIZE), null);
    }

    private PhoneMenu(int id, PlayerInventory inv, Inventory screen, ServerPlayerEntity player) {
        super(CasinoMod.PHONE_MENU.get(), id);
        this.screen = screen;
        this.player = player;
        for (int i = 0; i < SIZE; i++) addSlot(new Slot(screen, i, 0, 0));
        // 27 ячеек инвентаря, затем 9 ячеек быстрого доступа
        for (int i = 9; i < 36; i++) addSlot(new Slot(inv, i, 0, 0));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 0, 0));
        if (player != null) show(new Apps.Home(this));
    }

    @Override
    public boolean canInteractWith(PlayerEntity who) {
        return true;
    }

    public static void open(PlayerEntity player) {
        player.openContainer(new SimpleNamedContainerProvider(
            (id, inv, p) -> new PhoneMenu(id, inv, new Inventory(SIZE), (ServerPlayerEntity) p),
            new StringTextComponent("Телефон")));
    }

    void show(App next) {
        app = next;
        redraw();
    }

    void redraw() {
        screen.clear();
        buttons.clear();
        app.draw();
        set(4, Util.icon(Items.EMERALD, "Баланс: " + Money.get(player) + "$"));
        if (!(app instanceof Apps.Home)) {
            button(45, Items.ARROW, "Главное меню", () -> {
                app.close();
                show(new Apps.Home(this));
            });
        }
        CompoundNBT state = app.extra.copy();
        state.putString("app", app.getClass().getSimpleName());
        state.putInt("round", app.round);
        state.putLong("money", Money.get(player));
        ItemStack marker = new ItemStack(Items.STONE);
        marker.setTag(state);
        set(0, marker);
        detectAndSendChanges();
    }

    void set(int slot, ItemStack stack) {
        screen.setInventorySlotContents(slot, stack);
    }

    void button(int slot, IItemProvider item, String name, Runnable action, String... lore) {
        button(slot, Util.icon(item, name, lore), action);
    }

    void button(int slot, ItemStack icon, Runnable action) {
        set(slot, icon);
        buttons.put(slot, action);
    }

    void sound(SoundEvent sound) {
        player.playSound(sound, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    void fail(String text) {
        Util.say(player, text);
        sound(SoundEvents.ENTITY_VILLAGER_NO);
    }

    @Override
    public ItemStack slotClick(int slot, int dragType, ClickType type, PlayerEntity who) {
        // super не вызывается: из меню нельзя забрать значки
        if (player == null) return ItemStack.EMPTY;
        if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
            if (slot >= 0 && slot < SIZE) {
                Runnable action = buttons.get(slot);
                if (action != null) {
                    action.run();
                    redraw();
                }
            } else if (slot >= SIZE && slot < inventorySlots.size()) {
                app.inventoryClick(getSlot(slot).getStack());
                redraw();
            }
        }
        // возвращаем клиенту настоящее состояние инвентаря
        player.sendContainerToPlayer(this);
        player.sendContainerToPlayer(player.container);
        player.updateHeldItem();
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity who, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void onContainerClosed(PlayerEntity who) {
        if (app != null) app.close();
        super.onContainerClosed(who);
    }
}
