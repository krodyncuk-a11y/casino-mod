package com.example.casino;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.command.Commands;
import net.minecraft.command.arguments.EntityArgument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.ContainerType;
import net.minecraftforge.common.extensions.IForgeContainerType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(CasinoMod.ID)
public class CasinoMod {
    public static final String ID = "casino";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> PHONE = ITEMS.register("phone", PhoneItem::new);

    private static final DeferredRegister<ContainerType<?>> CONTAINERS = DeferredRegister.create(ForgeRegistries.CONTAINERS, ID);
    public static final RegistryObject<ContainerType<PhoneMenu>> PHONE_MENU = CONTAINERS.register("phone",
        () -> IForgeContainerType.create((id, inv, data) -> new PhoneMenu(id, inv)));

    public CasinoMod() {
        CONTAINERS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** Телефон выдаётся один раз при первом входе. */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        PlayerEntity player = event.getPlayer();
        CompoundNBT data = Money.data(player);
        if (!data.getBoolean("casinoStarted")) {
            data.putBoolean("casinoStarted", true);
            Money.add(player, 100);
            Util.give(player, new ItemStack(PHONE.get()));
        }
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("phone").executes(ctx -> {
            ServerPlayerEntity p = ctx.getSource().asPlayer();
            if (!p.inventory.hasItemStack(new ItemStack(PHONE.get()))) Util.give(p, new ItemStack(PHONE.get()));
            return 1;
        }));

        event.getDispatcher().register(Commands.literal("balance").executes(ctx -> {
            ServerPlayerEntity p = ctx.getSource().asPlayer();
            Util.say(p, "Баланс: " + Money.get(p) + "$");
            return 1;
        }));

        event.getDispatcher().register(Commands.literal("pay")
            .then(Commands.argument("player", EntityArgument.player())
            .then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> {
                ServerPlayerEntity from = ctx.getSource().asPlayer();
                ServerPlayerEntity to = EntityArgument.getPlayer(ctx, "player");
                int amount = IntegerArgumentType.getInteger(ctx, "amount");
                if (!Money.take(from, amount)) {
                    Util.say(from, "Не хватает денег");
                    return 0;
                }
                Money.add(to, amount);
                Util.say(from, "Переведено " + amount + "$");
                to.sendStatusMessage(new StringTextComponent("Вам перевели " + amount + "$"), false);
                return 1;
            }))));

        event.getDispatcher().register(Commands.literal("givemoney").requires(s -> s.hasPermissionLevel(2))
            .then(Commands.argument("player", EntityArgument.player())
            .then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> {
                ServerPlayerEntity to = EntityArgument.getPlayer(ctx, "player");
                Money.add(to, IntegerArgumentType.getInteger(ctx, "amount"));
                Util.say(to, "Баланс: " + Money.get(to) + "$");
                return 1;
            }))));
    }
}
