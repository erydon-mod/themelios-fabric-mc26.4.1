package com.oliver.erydonthemelios.mixin.client;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.List;

/** Preserve vanilla item transforms and tint handling when baking a grout preview. */
@Mixin(CuboidItemModelWrapper.class)
public interface CuboidModelAccessor {
    @Accessor("itemQuads") ItemQuads themelios$quads();
    @Accessor("properties") ModelRenderProperties themelios$properties();
    @Accessor("transformation") Matrix4fc themelios$transformation();
    @Accessor("tints") List<ItemTintSource> themelios$tints();

    @Invoker("<init>")
    static CuboidItemModelWrapper themelios$create(List<ItemTintSource> tints, QuadCollection quads,
                                                    ModelRenderProperties properties, Matrix4fc transform) {
        throw new AssertionError();
    }
}
