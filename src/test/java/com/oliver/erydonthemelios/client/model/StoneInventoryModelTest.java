package com.oliver.erydonthemelios.client.model;

import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class StoneInventoryModelTest {
    @Test
    void stockViewsFitTheGuiAndPreserveTheOtherEightViews() {
        check("block", 30, 225, 0, 0, 0, .625f, 225, .565f);
        check("slab", 30, 225, 0, 0, 0, .625f, 225, .625f);
        check("aged_tiled_layer", 30, 225, 0, 0, 0, .625f, 225, .625f);
        check("herringbone_grout_layer", 30, 225, 0, 0, 1, .625f, 225, .625f);
        check("layer_vertical", 30, 135, 0, 3.25f, 0, .625f, 225, .7f);
        check("slice_vertical", 20, 10, 0, 1.25f, -1.5f, .6f, 225, .93f);
        check("slice_horizontal", 20, -20, 0, -1.25f, 0, .6f, 225, 1.12f);
        check("post", 103, 0, 60, 0, 0, .6f, 225, 1.12f);
        check("wall", 30, 135, 0, 0, 0, .625f, 225, .69f);
        check("tiled_cylinder_small", 20, 20, 0, 0, 0, .6f, 225, .795f);
        check("cylinder_large", 20, 0, 0, 0, 0, .6f, 225, .65f);
        check("stairs", 30, 135, 0, 0, 0, .625f, 135, .565f);
        check("cornice_small", 20, 50, 0, 4, -4, .7f, 45, .8f);
        check("cornice_large", 20, 45, 0, 2, -1.5f, .6f, 45, .5f);
    }

    private static void check(String shape, float pitch, float yaw, float roll, float x, float y,
                              float scale, int fittedYaw, float fittedScale) {
        String path = "glacium_" + shape;
        var stock = new ItemTransform(new Vector3f(pitch, yaw, roll), new Vector3f(x/16, y/16, 0), new Vector3f(scale));
        var display = new ItemTransforms(stock, stock, stock, stock, stock, stock, stock, stock, stock);
        var source = new ModelRenderProperties(false, null, display);
        var result = StoneInventoryModel.fit(path, source);
        var fitted = result.transforms();
        assertTrue(result.usesBlockLight(), path);
        assertEquals(new Vector3f(30, fittedYaw, 0), fitted.gui().rotation(), path);
        assertEquals(new Vector3f(fittedScale), fitted.gui().scale(), path);
        assertSame(stock, fitted.firstPersonLeftHand());
        assertSame(stock, fitted.firstPersonRightHand());
        assertSame(stock, fitted.thirdPersonLeftHand());
        assertSame(stock, fitted.thirdPersonRightHand());
        assertSame(stock, fitted.head());
        assertSame(stock, fitted.ground());
        assertSame(stock, fitted.fixed());
        assertSame(stock, fitted.fixedFromBottom());
        assertSame(source, StoneInventoryModel.fit("emblem", source));
        assertSame(result, StoneInventoryModel.fit(path, result));
        var custom = new ModelRenderProperties(false, null, ItemTransforms.NO_TRANSFORMS);
        assertSame(custom, StoneInventoryModel.fit(path, custom));
    }
}
