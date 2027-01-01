package com.oliver.erydonthemelios.client.model;

import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import org.joml.Vector3f;

import java.util.List;

/** Fit only the stock inventory camera. Leave pack overrides and all other views intact. */
final class StoneInventoryModel {


    // Match the original GUI view so a pack's own display settings take precedence.
    // Each fitted view centres the projected outline in a 16px slot with about 1px of margin.
    private record View(String suffix, ItemTransform stock, ItemTransform fitted) { }

    private static final ItemTransform CUBE = camera(30, 225, 0, 0, 0, 0.625F);
    private static final ItemTransform STAIR = camera(30, 135, 0, 0, 0, 0.625F);
    private static final ItemTransform LAYER = fitted(225, 0, 3.79F, 0.625F);
    private static final List<View> VIEWS = List.of(
            new View("_block", CUBE, fitted(225, 0, 0, 0.565F)),
            new View("_slab", CUBE, fitted(225, 0, 2.17F, 0.625F)),
            new View("_layer", CUBE, LAYER),
            new View("_herringbone_grout_layer", camera(30, 225, 0, 0, 1, 0.625F), LAYER),
            new View("_layer_vertical", camera(30, 135, 0, 3.25F, 0, 0.625F), fitted(225, -3.46F, 1.73F, 0.7F)),
            new View("_slice_vertical", camera(20, 10, 0, 1.25F, -1.5F, 0.6F), fitted(225, -9.21F, 0, 0.93F)),
            new View("_slice_horizontal", camera(20, -20, 0, -1.25F, 0, 0.6F), fitted(225, -5.54F, 9.56F, 1.12F)),
            new View("_post", camera(103, 0, 60, 0, 0, 0.6F), fitted(225, 0, 0, 1.12F)),
            new View("_wall", STAIR, fitted(225, 0, 0.37F, 0.69F)),
            new View("_cylinder_small", camera(20, 20, 0, 0, 0, 0.6F), fitted(225, 0, 0, 0.795F)),
            new View("_cylinder_large", camera(20, 0, 0, 0, 0, 0.6F), fitted(225, 0, 0, 0.65F)),
            // These two fronts face different axes. Keep the treads and mouldings visible.
            new View("_stairs", STAIR, fitted(135, 0, 0, 0.565F)),
            new View("_cornice_small", camera(20, 50, 0, 4, -4, 0.7F), fitted(45, 3.68F, -5.87F, 0.8F)),
            new View("_cornice_large", camera(20, 45, 0, 2, -1.5F, 0.6F), fitted(45, 1.41F, -1.41F, 0.5F))
    );

    private static ItemTransform fitted(float yaw, float x, float y, float scale) {
        return camera(30, yaw, 0, x, y, scale);
    }

    private static ItemTransform camera(float pitch, float yaw, float roll, float x, float y, float scale) {
        return new ItemTransform(new Vector3f(pitch, yaw, roll), new Vector3f(x / 16, y / 16, 0), new Vector3f(scale));
    }

    static ModelRenderProperties fit(String path, ModelRenderProperties source) {
        var original = source.transforms();
        for (var view : VIEWS) {
            if (path.endsWith(view.suffix) && view.stock.equals(original.gui())) {
                var display = new ItemTransforms(original.thirdPersonLeftHand(), original.thirdPersonRightHand(),
                        original.firstPersonLeftHand(), original.firstPersonRightHand(), original.head(), view.fitted,
                        original.ground(), original.fixed(), original.fixedFromBottom());
                return new ModelRenderProperties(true, source.particleMaterial(), display);
            }
        }
        return source;
    }
}
