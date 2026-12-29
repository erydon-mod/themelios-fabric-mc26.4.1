package com.oliver.erydonthemelios.client.model;

import com.oliver.erydonthemelios.client.model.StoneShell.Face;
import com.oliver.erydonthemelios.client.model.StoneShell.Family;
import com.oliver.erydonthemelios.client.model.StoneShell.Neighbour;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.model.geom.builders.UVPair;
import org.joml.Vector3f;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Select a native stone shell before repeat textures and grout consume its quads. */
final class StoneMeshModel extends WrapperBlockStateModel {
    private static final Direction[] DIRECTIONS = Direction.values();

    static final class Loader {
        private final Map<BlockState, Fit> cornices = new ConcurrentHashMap<>();
        private final Map<Family, Map<BlockStateModel, Fit>> shared = new EnumMap<>(Family.class);

        BlockStateModel apply(Identifier id, BlockState state, BlockStateModel source) {
            return apply(id, state, source, false);
        }

        BlockStateModel apply(Identifier id, BlockState state, BlockStateModel source, boolean inventory) {
            String path = id.getPath();
            Family family;
            if (path.endsWith("_stairs")) family = Family.STAIR;
            else if (path.endsWith("_wall")) family = inventory ? Family.WALL_ITEM : Family.WALL;
            else if (path.endsWith("_cornice_small") || path.endsWith("_cornice_large")) family = Family.CORNICE;
            else if (CylinderCapGeometry.isCylinder(id)) return CylinderCapGeometry.repair(id, source);
            else return source;
            if (!(source instanceof SingleVariant || source instanceof MultiPartModel)) return source;
            Fit fit;
            synchronized (shared) {
                var cache = shared.computeIfAbsent(family, ignored -> new IdentityHashMap<>());
                fit = cache.computeIfAbsent(source, model -> resolve(model, family));
            }
            if (state == null || family != Family.CORNICE || fit.shell == null) return fit.model;
            cornices.put(state, fit);
            return new StoneMeshModel(fit, cornices);
        }
    }

    private final Fit fit;
    private final Map<BlockState, Fit> cornices;

    private StoneMeshModel(Fit fit, Map<BlockState, Fit> cornices) {
        super(fit.model);
        this.fit = fit;
        this.cornices = cornices;
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter view, BlockPos pos, BlockState state, RandomSource random) {
        return null;
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter view, BlockPos pos, BlockState state,
                          RandomSource random, Predicate<Direction> cullTest) {
        BlockStateModel selected = fit.model;
        if (view != null && pos != null) {
            // The largest projection is half a block. Perpendicular runs can also
            // overlap at a diagonal. Never trim against an unmatched replacement.
            List<Neighbour> neighbours = null;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    BlockState other = view.getBlockState(pos.offset(x, 0, z));
                    if (!other.is(state.getBlock())) continue;
                    Fit adjacent = cornices.get(other);
                    if (adjacent == null || adjacent.shell == null || adjacent.sprite.sprite() != fit.sprite.sprite()) continue;
                    if (neighbours == null) neighbours = new ArrayList<>();
                    neighbours.add(new Neighbour(x, z, adjacent.shell));
                }
            }
            if (neighbours != null) selected = fit.join(neighbours);
        }
        ((FabricBlockStateModel) selected).emitQuads(emitter, view, pos, state, random, cullTest);
    }

    private static final class Fit {
        final BlockStateModel model;
        final StoneShell shell;
        final BakedQuad.MaterialInfo sprite;
        private Map<List<Neighbour>, BlockStateModel> joined;

        Fit(BlockStateModel model, StoneShell shell, BakedQuad.MaterialInfo sprite) {
            this.model = model;
            this.shell = shell;
            this.sprite = sprite;
        }

        synchronized BlockStateModel join(List<Neighbour> neighbours) {
            if (joined == null) joined = new LinkedHashMap<>(16, 0.75F, true);
            var found = joined.get(neighbours);
            if (found != null) return found;
            var faces = shell.mesh(neighbours);
            var result = faces.equals(shell.exposed) ? model : bake(model, sprite, faces);
            if (joined.size() == 16) joined.remove(joined.keySet().iterator().next());
            joined.put(List.copyOf(neighbours), result);
            return result;
        }
    }

    private static Fit resolve(BlockStateModel source, Family family) {
        var original = new Fit(source, null, null);
        var signature = new HashSet<Face>();
        var random = RandomSource.create(0);
        BakedQuad.MaterialInfo stone = null;
        var parts = new ArrayList<BlockStateModelPart>();
        source.collectParts(random, parts);
        if (parts.isEmpty() || parts.stream().anyMatch(part -> !(part instanceof SimpleModelWrapper))) return original;
        for (var part : parts) {
            for (int i = 0; i <= DIRECTIONS.length; i++) {
                Direction cull = i < DIRECTIONS.length ? DIRECTIONS[i] : null;
                for (var quad : part.getQuads(cull)) {
                    if (stone == null) stone = quad.materialInfo();
                    if (!quad.materialInfo().equals(stone) || stone.isTinted()
                            || stone.lightEmission() != 0 || stone.shadeDirectionOverride() != null) return original;
                    Face face = rectangle(quad);
                    if (face == null || !signature.add(face)) return original;
                    boolean culled = switch (family) {
                        case CORNICE -> face.normal() != StoneShell.DOWN && (face.atBoundary()
                                || face.plane() < 0 || face.plane() > 16);
                        case WALL_ITEM -> face.atBoundary() && face.normal() != StoneShell.UP;
                        default -> face.atBoundary();
                    };
                    if (cull != (culled ? quad.direction() : null)) return original;
                }
            }
        }
        var shell = StoneShell.match(signature);
        if (shell == null || shell.family != family) return original;
        return new Fit(bake(source, stone, shell.exposed), shell, stone);
    }

    /** ItemQuads keeps one flat list. Match the complete template before changing any inventory geometry. */
    static List<BakedQuad> fitItem(Identifier id, List<BakedQuad> quads) {
        if (quads.isEmpty()) return quads;
        String path = id.getPath();
        Family family;
        if (path.endsWith("_stairs")) family = Family.STAIR;
        else if (path.endsWith("_wall")) family = Family.WALL_ITEM;
        else if (path.endsWith("_cornice_small") || path.endsWith("_cornice_large")) family = Family.CORNICE;
        else if (CylinderCapGeometry.isCylinder(id)) {
            var builder = new QuadCollection.Builder();
            for (var quad : quads) {
                if (quad.direction().getAxis() == Direction.Axis.Y) builder.addCulledFace(quad.direction(), quad);
                else builder.addUnculledFace(quad);
            }
            var particle = new Material.Baked(quads.getFirst().materialInfo().sprite(), false);
            var source = new SingleVariant(new SimpleModelWrapper(builder.build(), true, particle));
            var repaired = CylinderCapGeometry.repair(id, source);
            if (source == repaired) return quads;
            var parts = new ArrayList<BlockStateModelPart>(1);
            repaired.collectParts(RandomSource.create(0), parts);
            return ((SimpleModelWrapper) parts.getFirst()).quads().getAll();
        } else return quads;

        var material = quads.getFirst().materialInfo();
        if (material.isTinted() || material.lightEmission() != 0 || material.shadeDirectionOverride() != null) return quads;
        var signature = new HashSet<Face>();
        for (var quad : quads) {
            if (!quad.materialInfo().equals(material)) return quads;
            Face face = rectangle(quad);
            if (face == null || !signature.add(face)) return quads;
        }
        var shell = StoneShell.match(signature);
        if (shell == null || shell.family != family) return quads;
        return shell.exposed.stream().map(face -> quad(face, material)).toList();
    }

    private static Face rectangle(BakedQuad quad) {
        int n = switch (quad.direction()) {
            case EAST -> StoneShell.EAST;
            case WEST -> StoneShell.WEST;
            case UP -> StoneShell.UP;
            case DOWN -> StoneShell.DOWN;
            case NORTH -> StoneShell.NORTH;
            case SOUTH -> StoneShell.SOUTH;
        };
        int a = Math.abs(n) - 1, b = (a + 1) % 3, c = (a + 2) % 3;
        int plane = pixel(quad.position(0).get(a));
        int u0 = pixel(quad.position(0).get(b)), v0 = pixel(quad.position(0).get(c));
        int u1 = pixel(quad.position(2).get(b)), v1 = pixel(quad.position(2).get(c));
        if (u0 == u1 || v0 == v1) return null;
        var result = new Face(n, plane, Math.min(u0, u1), Math.min(v0, v1), Math.max(u0, u1), Math.max(v0, v1));
        int first = u0 < u1 ? (v0 < v1 ? 0 : 3) : (v0 < v1 ? 1 : 2);
        if (n < 0) first = 4 - first;
        for (int i = 0; i < 4; i++) {
            for (int axis = 0; axis < 3; axis++) {
                float value = quad.position(i).get(axis) * 16;
                if (!Float.isFinite(value) || Math.abs(value - result.coordinate((first + i) % 4, axis + 1)) > 0.0001F) {
                    return null;
                }
            }
        }
        return result;
    }

    private static int pixel(float value) {
        return Math.round(value * 16);
    }

    private static BlockStateModel bake(BlockStateModel source, BakedQuad.MaterialInfo material, List<Face> faces) {
        var quads = new QuadCollection.Builder();
        for (Face face : faces) {
            var quad = quad(face, material);
            boolean cull = face.atBoundary() && face.u0() >= 0 && face.v0() >= 0 && face.u1() <= 16 && face.v1() <= 16;
            if (cull) quads.addCulledFace(quad.direction(), quad);
            else quads.addUnculledFace(quad);
        }
        return new SingleVariant(new SimpleModelWrapper(quads.build(), true, source.particleMaterial()));
    }

    private static BakedQuad quad(Face face, BakedQuad.MaterialInfo material) {
        var sprite = material.sprite();
        Direction side = switch (face.normal()) {
            case StoneShell.NORTH -> Direction.NORTH;
            case StoneShell.SOUTH -> Direction.SOUTH;
            case StoneShell.EAST -> Direction.EAST;
            case StoneShell.WEST -> Direction.WEST;
            case StoneShell.UP -> Direction.UP;
            case StoneShell.DOWN -> Direction.DOWN;
            default -> throw new IllegalArgumentException("Unknown face " + face);
        };
        var positions = new Vector3f[4];
        var uv = new long[4];
        int n = Math.abs(face.normal());
        for (int i = 0; i < 4; i++) {
            positions[i] = new Vector3f(face.coordinate(i, 1), face.coordinate(i, 2), face.coordinate(i, 3)).div(16F);
            // Use the same world projection as Synapheia, also for plain stone.
            float a = face.coordinate(i, n % 3 + 1) / 16F - Math.floorDiv(face.u0(), 16);
            float b = face.coordinate(i, (n + 1) % 3 + 1) / 16F - Math.floorDiv(face.v0(), 16);
            float u = n == 3 ? a : b, v = n == 3 ? b : a;
            if (side == Direction.NORTH || side == Direction.EAST) u = 1 - u;
            if (side != Direction.UP) v = 1 - v;
            uv[i] = UVPair.pack(sprite.getU(u), sprite.getV(v));
        }
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                uv[0], uv[1], uv[2], uv[3], side, material);
    }
}
