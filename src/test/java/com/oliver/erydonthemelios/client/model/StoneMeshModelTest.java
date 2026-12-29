package com.oliver.erydonthemelios.client.model;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.model.geom.builders.UVPair;
import com.mojang.math.Quadrant;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class StoneMeshModelTest {
    private static Identifier id(String suffix) {
        return Identifier.fromNamespaceAndPath("themelios", "aganite_" + suffix);
    }

    private static SpriteContents stock(int size) {
        return new SpriteContents(id("block"), new FrameSize(size, size),
                new NativeImage(size, size, false));
    }

    @Test
    void nativeBakesMatchTemplatesForEveryRotationAndWallCombination() throws IOException {
        try (var image = stock(16)) {
            var sprite = new TextureAtlasSprite(id("block"), image, 64, 64, 16, 16, 0) { };
            for (int y = 0; y < 360; y += 90) {
                for (int x : new int[]{0, 180}) {
                    for (String stair : List.of("stairs", "inner_stairs", "outer_stairs")) {
                        new Source(sprite).add(stair, x, y).verify("stairs", false);
                    }
                }
                for (String name : List.of("cornice_small", "cornice_large")) {
                    var run = new Source(sprite).add("cornice/" + name, 0, y);
                    run.verify(name, false);
                    run.add("cornice/" + name, 0, (y + 90) % 360).verify(name, false);
                }
            }
            new Source(sprite).add("wall_inventory", 0, 0).verify("wall", true);
            for (int mask = 1; mask < 81; mask++) {
                var wall = new Source(sprite);
                for (int bits = mask, yaw = 0; bits > 0; bits /= 3, yaw += 90) {
                    if (bits % 3 == 1) wall.add("template_wall_side", 0, yaw);
                    if (bits % 3 == 2) wall.add("template_wall_side_tall", 0, yaw);
                }
                wall.verify("wall", false);
                wall.add("template_wall_post", 0, 0).verify("wall", false);
            }
        }
    }

    @Test
    void replacementGeometryAndAlternateMaterialsKeepTheirBakedModel() throws IOException {
        try (var image = stock(16)) {
            var sprite = new TextureAtlasSprite(id("block"), image, 64, 64, 16, 16, 0) { };
            var source = new Source(sprite).add("stairs", 0, 0);
            var loader = new StoneMeshModel.Loader();
            BlockStateModel original = source.build();
            assertSame(original, loader.apply(id("wall"), null, original, false));
            var displaced = source.free.getFirst();
            source.free.set(0, new BakedQuad(new Vector3f(displaced.position0()).add(0.005F, 0, 0),
                    displaced.position1(), displaced.position2(), displaced.position3(), displaced.packedUV0(),
                    displaced.packedUV1(), displaced.packedUV2(), displaced.packedUV3(),
                    displaced.direction(), displaced.materialInfo()));
            var replacement = source.build();
            assertSame(replacement, loader.apply(id("stairs"), null, replacement, false));
            var custom = new Source(sprite).add("cornice/cornice_small", 0, 0);
            var face = custom.free.get(0);
            custom.free.set(0, retexture(face, 3, sprite));
            var tinted = custom.build();
            assertSame(tinted, loader.apply(id("cornice_small"), null, tinted, false));
            var replacementSprite = new TextureAtlasSprite(id("block"), image, 64, 64, 32, 16, 0) { };
            custom.free.set(0, retexture(face, -1, replacementSprite));
            var mixed = custom.build();
            assertSame(mixed, loader.apply(id("cornice_small"), null, mixed, false));
        }
    }

    @Test
    void cylindersShareVerticesAcrossCapsAndSidesAndKeepTheOutsideUvs() throws IOException {
        for (int width : new int[]{16, 32, 64}) try (var image = stock(width)) {
            var sprite = new TextureAtlasSprite(id("block"), image, 256, 256, width, width, 0) { };
            for (String name : List.of("cylinder_large", "cylinder_small")) {
                var source = new Source(sprite).add("cylinder/" + name, 0, 0);
                var original = source.build();
                var model = CylinderCapGeometry.repair(id(name), original);
                assertNotSame(original, model);
                assertSame(model, CylinderCapGeometry.repair(id(name), model));
                var random = RandomSource.create(0);
                var sides = quads(model, null);
                assertEquals(16, sides.size());
                assertEquals(32, quads(original, null).size());
                var ring = new HashSet<CylinderCapGeometry.Point>();
                for (var quad : sides) {
                    int[] data = vertices(quad);
                    assertTrue(source.free.stream().anyMatch(q -> sameUV(vertices(q), data)));
                    for (int i = 0; i < 32; i += 8) ring.add(point(data, i));
                }
                assertEquals(16, ring.size());
                for (var face : List.of(Direction.UP, Direction.DOWN)) {
                    var cap = quads(model, face);
                    assertEquals(8, cap.size());
                    var corners = new HashSet<CylinderCapGeometry.Point>();
                    for (var quad : cap) {
                        int[] data = vertices(quad);
                        for (int i = 0; i < 32; i += 8) {
                            var p = point(data, i);
                            if (i != 0) corners.add(p);
                            assertEquals(face == Direction.UP ? 1 : 0, Float.intBitsToFloat(data[i + 1]));
                            assertEquals(p.x(), (Float.intBitsToFloat(data[i + 4]) - sprite.getU0())
                                    / (sprite.getU1() - sprite.getU0()), 1.0e-6);
                            assertEquals(face == Direction.UP ? p.z() : 1 - p.z(),
                                    (Float.intBitsToFloat(data[i + 5]) - sprite.getV0())
                                            / (sprite.getV1() - sprite.getV0()), 1.0e-6);
                        }
                    }
                    assertEquals(ring, corners);
                }
                source.free.remove(0);
                var override = source.build();
                assertSame(override, CylinderCapGeometry.repair(id(name), override));
            }
        }
    }

    private static boolean sameUV(int[] a, int[] b) {
        for (int i = 0; i < 32; i += 8) if (a[i + 4] != b[i + 4] || a[i + 5] != b[i + 5]) return false;
        return true;
    }

    private static CylinderCapGeometry.Point point(int[] data, int i) {
        return new CylinderCapGeometry.Point(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 2]));
    }

    static BlockModelRotation rotation(int x, int y) {
        return BlockModelRotation.get(Quadrant.fromXYAngles(Quadrant.values()[x / 90], Quadrant.values()[y / 90]));
    }

    static BakedQuad bake(CuboidModelElement element, CuboidFace face, TextureAtlasSprite sprite,
                          Direction direction, BlockModelRotation rotation) {
        var info = new BakedQuad.MaterialInfo(sprite, null, null, null, null, face.tintIndex(), null, 0);
        return FaceBakery.bakeQuad(new ModelBaker.Interner() {
            @Override public Vector3fc vector(Vector3fc value) { return value; }
            @Override public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo value) { return value; }
        }, element.from(), element.to(),
                face.uvs() == null ? new CuboidFace.UVs(0, 0, 16, 16) : face.uvs(),
                face.rotation(), info, direction, rotation, element.rotation());
    }

    static int[] vertices(BakedQuad quad) {
        int[] data = new int[32];
        for (int i = 0; i < 4; i++) {
            for (int axis = 0; axis < 3; axis++) {
                data[i * 8 + axis] = Float.floatToIntBits(quad.position(i).get(axis));
            }
            data[i * 8 + 4] = Float.floatToIntBits(UVPair.unpackU(quad.packedUV(i)));
            data[i * 8 + 5] = Float.floatToIntBits(UVPair.unpackV(quad.packedUV(i)));
        }
        return data;
    }

    private static BakedQuad retexture(BakedQuad face, int tint, TextureAtlasSprite sprite) {
        var info = new BakedQuad.MaterialInfo(sprite, null, null, null, null, tint, null, 0);
        return new BakedQuad(face.position0(), face.position1(), face.position2(), face.position3(),
                face.packedUV0(), face.packedUV1(), face.packedUV2(), face.packedUV3(), face.direction(), info);
    }

    private static List<BakedQuad> quads(BlockStateModel model, Direction face) {
        var parts = new ArrayList<BlockStateModelPart>();
        model.collectParts(RandomSource.create(0), parts);
        return parts.getFirst().getQuads(face);
    }

    private static final class Source {
        final TextureAtlasSprite sprite;
        final EnumMap<Direction, List<BakedQuad>> faces = new EnumMap<>(Direction.class);
        final List<BakedQuad> free = new ArrayList<>();
        final List<String> parts = new ArrayList<>();

        Source(TextureAtlasSprite sprite) {
            this.sprite = sprite;
            for (Direction d : Direction.values()) faces.put(d, new ArrayList<>());
        }

        Source add(String name, int x, int y) throws IOException {
            parts.add(name + "/" + x + "/" + y);
            var rotation = rotation(x, y);
            try (var reader = name.contains("/")
                    ? Files.newBufferedReader(Path.of("src/main/resources/assets/erydon/models/block/" + name + ".json"))
                    : new InputStreamReader(getClass().getResourceAsStream("/assets/minecraft/models/block/" + name + ".json"),
                            StandardCharsets.UTF_8)) {
                for (var e : ((UnbakedCuboidGeometry) CuboidModel.fromStream(reader).geometry()).elements()) {
                    for (var entry : e.faces().entrySet()) {
                        var face = entry.getValue();
                        var quad = bake(e, face, sprite, entry.getKey(), rotation);
                        Direction cull = face.cullForDirection();
                        if (cull == null) free.add(quad);
                        else faces.get(Direction.rotate(rotation.transformation().getMatrix(), cull)).add(quad);
                    }
                }
            }
            return this;
        }

        BlockStateModel build() {
            var builder = new QuadCollection.Builder();
            free.forEach(builder::addUnculledFace);
            faces.forEach((side, quads) -> quads.forEach(q -> builder.addCulledFace(side, q)));
            return new SingleVariant(new SimpleModelWrapper(builder.build(), true, new Material.Baked(sprite, false)));
        }

        void verify(String name, boolean inventory) {
            var loader = new StoneMeshModel.Loader();
            var original = build();
            var result = loader.apply(id(name), null, original, inventory);
            assertNotSame(original, result, parts.toString());
            assertSame(result, loader.apply(id(name), null, original, inventory));
            var random = RandomSource.create(0);
            var quads = new ArrayList<>(quads(result, null));
            for (Direction d : Direction.values()) quads.addAll(quads(result, d));
            assertFalse(quads.isEmpty());
            if (inventory || !name.equals("wall")) {
                var flattened = new ArrayList<>(free);
                faces.values().forEach(flattened::addAll);
                var fitted = StoneMeshModel.fitItem(id(name), flattened);
                assertNotSame(flattened, fitted);
                assertEquals(quads.size(), fitted.size());
            }
            for (var q : quads) {
                assertSame(sprite, q.materialInfo().sprite());
                int[] data = vertices(q);
                var normal = new Vector3f(q.position1()).sub(q.position0()).cross(new Vector3f(q.position2()).sub(q.position0()));
                assertEquals(q.direction(), Direction.getApproximateNearest(normal.x, normal.y, normal.z));
                for (int i = 0; i < 32; i += 8) {
                    float u = Float.intBitsToFloat(data[i + 4]), v = Float.intBitsToFloat(data[i + 5]);
                    assertTrue(sprite.getU0() <= u && u <= sprite.getU1());
                    assertTrue(sprite.getV0() <= v && v <= sprite.getV1());
                }
            }
        }
    }
}
