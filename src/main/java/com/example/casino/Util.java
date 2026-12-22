package com.example.casino;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.ListNBT;
import net.minecraft.nbt.StringNBT;
import net.minecraft.util.IItemProvider;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

public final class Util {
    /** Значок-кнопка с названием и подписями. */
    public static ItemStack icon(IItemProvider item, String name, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.setDisplayName(new StringTextComponent(name));
        if (lore.length > 0) {
            ListNBT list = new ListNBT();
            for (String line : lore) {
                list.add(StringNBT.valueOf(ITextComponent.Serializer.toJson(new StringTextComponent(line))));
            }
            stack.getOrCreateChildTag("display").put("Lore", list);
        }
        return stack;
    }

    /** Выдаёт предмет, а если нет места, бросает под ноги. */
    public static void give(PlayerEntity player, ItemStack stack) {
        player.inventory.addItemStackToInventory(stack);
        if (!stack.isEmpty()) player.dropItem(stack, false);
    }

    public static void say(PlayerEntity player, String text) {
        player.sendStatusMessage(new StringTextComponent(text), false);
    }
}
