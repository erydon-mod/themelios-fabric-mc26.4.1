package com.oliver.erydonthemelios;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;

public final class ModItems {
    private static final ResourceKey<Item> EMBLEM_KEY = ResourceKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(ErydonThemelios.MOD_ID, "emblem"));
    public static final Item EMBLEM = Registry.register(
            BuiltInRegistries.ITEM,
            EMBLEM_KEY,
            new Item(new Item.Properties().setId(EMBLEM_KEY)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag type) {
                    if (!type.isCreative()) {
                        tooltip.accept(Component.translatable("tooltip.themelios.emblem").withStyle(ChatFormatting.GRAY));
                    }
                }
            }
    );

    private ModItems() {
    }

    public static void register() {
        ErydonThemelios.LOGGER.info("[{}] Items registered", ErydonThemelios.MOD_ID);
    }
}
