package com.oliver.erydonthemelios;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class ModItemGroups {
    private static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(ErydonThemelios.MOD_ID, "themelios"));
    public static final CreativeModeTab ERYDON_THEMELIOS = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            TAB,
            FabricCreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.EMBLEM))
                    .title(Component.translatable("itemGroup.themelios"))
                    .build()
    );

    private ModItemGroups() {
    }

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(TAB).register(output -> ModBlocks.orderedBlocks().forEach(output::accept));
        ErydonThemelios.LOGGER.info("[{}] Creative tab registered", ErydonThemelios.MOD_ID);
    }
}
