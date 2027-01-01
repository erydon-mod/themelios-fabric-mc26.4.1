package com.oliver.erydonthemelios.client.model;

import com.oliver.erydonthemelios.ErydonThemelios;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.FabricTextureAtlas;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.Material;

/** Applies all active ERYDON repeat and connected-overlay rules to emitted world quads. */
final class SynapheiaRepeatBakedModel extends WrapperBlockStateModel {
    private static final float UNIT_EPSILON = 0.0001F;
    private static volatile SpriteFinder spriteFinder;
    private final Identifier blockId;
    private final SynapheiaService.Snapshot snapshot;
    private final boolean hasOverlays;
    private final boolean hasGrout;

    SynapheiaRepeatBakedModel(BlockStateModel wrapped, Identifier blockId, SynapheiaService.Snapshot snapshot) {
        super(wrapped);
        this.blockId = blockId;
        this.snapshot = snapshot;
        var rules = snapshot.rulesFor(blockId);
        hasOverlays = rules.stream().anyMatch(r -> r.method() == SynapheiaManifest.Method.OVERLAY_CTM);
        hasGrout = snapshot.groutRuleFor(blockId) != null;
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter view, BlockPos pos, BlockState state, RandomSource random) {
        // CTM depends on position and adjacent blocks, even when the wrapped model is constant.
        return null;
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter view, BlockPos pos,
                          BlockState state, RandomSource random, Predicate<Direction> cullTest) {
        if (snapshot != SynapheiaService.current() || pos == null || view == null
                || !blockId.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
            super.emitQuads(emitter, view, pos, state, random, cullTest);
            return;
        }

        Renderer renderer;
        try {
            renderer = Renderer.get();
        } catch (UnsupportedOperationException missingRenderer) {
            super.emitQuads(emitter, view, pos, state, random, cullTest);
            return;
        }
        long startedNanos = SynapheiaMetrics.enabled() ? System.nanoTime() : 0;
        Map<OverlayKey, SynapheiaManifest.Rule> overlays = hasOverlays ? new LinkedHashMap<>() : Map.of();
        boolean transportGrout = hasGrout && ErydonTiledRelief.supportsContext(emitter);
        // Process each quad while it is live. The output emitter is separate so we
        // can split a face without recursively feeding those fragments back in.
        class Transform implements java.util.function.Consumer<MutableQuadView> {
            int seen, emitted;
            @Override public void accept(MutableQuadView input) {
                seen++;
                Identifier sprite = spriteFinder().find(input).contents().name();
                var repeat = snapshot.repeatRuleFor(blockId, input.lightFace(), sprite);
                if (repeat == null) {
                    emitter.copyFrom(input);
                    emitter.emit();
                    emitted++;
                } else {
                    emitted += emitRepeat(emitter, capture(input), repeat, state, pos, transportGrout);
                }
                if (hasOverlays && isUnitSquare(input)) {
                    for (var rule : snapshot.overlayRulesFor(blockId, input.lightFace(), sprite)) {
                        overlays.putIfAbsent(new OverlayKey(snapshot.ruleId(rule), input.lightFace()), rule);
                    }
                }
            }
        }
        Transform transform = new Transform();
        super.emitQuads(renderer.quadEmitter(transform), view, pos, state, random, cullTest);
        overlays.forEach((key, rule) -> emitOverlay(emitter, view, state, pos, key.face(), rule));
        if (SynapheiaMetrics.enabled()) SynapheiaMetrics.event("chunk_rebuild_phase", SynapheiaMode.SYNAPHEIA,
                snapshot.generation(), fields("phase", "synapheia_ctm", "state", "sample",
                        "duration_ns", System.nanoTime() - startedNanos,
                        "input_surface_count", transform.seen, "emitted_surface_count", transform.emitted + overlays.size(),
                        "overlay_surface_count", overlays.size(), "block_id", blockId.toString()));
    }

    static void clearCaches() {
        spriteFinder = null;
    }

    static Direction cullFaceForOffset(Direction sourceCullFace,
                                       int offsetX,
                                       int offsetY,
                                       int offsetZ) {
        return offsetX == 0 && offsetY == 0 && offsetZ == 0 ? sourceCullFace : null;
    }

    static int connectedTileIndex(int mask) {
        return switch (mask) {
            case 0 -> 0;
            case 1 -> 3;
            case 4 -> 12;
            case 5 -> 5;
            case 7 -> 15;
            case 16 -> 1;
            case 17 -> 2;
            case 20 -> 4;
            case 21 -> 7;
            case 23 -> 29;
            case 28 -> 13;
            case 29 -> 31;
            case 31 -> 14;
            case 64 -> 36;
            case 65 -> 17;
            case 68 -> 24;
            case 69 -> 19;
            case 71 -> 43;
            case 80 -> 16;
            case 81 -> 18;
            case 84 -> 6;
            case 85 -> 46;
            case 87 -> 21;
            case 92 -> 28;
            case 93 -> 9;
            case 95 -> 22;
            case 112 -> 37;
            case 113 -> 40;
            case 116 -> 30;
            case 117 -> 8;
            case 119 -> 34;
            case 124 -> 25;
            case 125 -> 23;
            case 127 -> 45;
            case 193 -> 39;
            case 197 -> 41;
            case 199 -> 27;
            case 209 -> 42;
            case 213 -> 20;
            case 215 -> 10;
            case 221 -> 35;
            case 223 -> 44;
            case 241 -> 38;
            case 245 -> 11;
            case 247 -> 32;
            case 253 -> 33;
            case 255 -> 26;
            default -> throw new IllegalArgumentException("Invalid connected-texture mask " + mask + ".");
        };
    }

    private static CapturedQuad capture(MutableQuadView quad) {
        List<SpiralStairCtmGeometry.Vertex> vertices = new ArrayList<>(4);
        for (int vertexIndex = 0; vertexIndex < 4; vertexIndex++) {
            boolean hasNormal = quad.hasNormal(vertexIndex);
            vertices.add(new SpiralStairCtmGeometry.Vertex(
                    quad.x(vertexIndex), quad.y(vertexIndex), quad.z(vertexIndex),
                    quad.color(vertexIndex), quad.lightmap(vertexIndex), hasNormal,
                    hasNormal ? quad.normalX(vertexIndex) : 0.0F,
                    hasNormal ? quad.normalY(vertexIndex) : 0.0F,
                    hasNormal ? quad.normalZ(vertexIndex) : 0.0F,
                    quad.u(vertexIndex), quad.v(vertexIndex)
            ));
        }
        return new CapturedQuad(quad, quad.lightFace(), quad.cullFace(), vertices);
    }

    private int emitRepeat(QuadEmitter emitter,
                           CapturedQuad quad,
                           SynapheiaManifest.Rule rule,
                           BlockState state,
                           BlockPos pos,
                           boolean transportGrout) {
        List<SpiralStairCtmGeometry.Fragment> fragments =
                SynapheiaCellGeometry.split(quad.lightFace(), quad.vertices());
        if (fragments.isEmpty()) {
            throw new IllegalStateException("Synapheia could not split " + blockId
                    + " face " + quad.lightFace() + ".");
        }
        List<TextureAtlasSprite> sprites = SynapheiaService.sprites(snapshot, rule);
        if (sprites == null || sprites.size() != 36) {
            throw new IllegalStateException("Synapheia repeat sprites are unavailable for " + rule.resourceId() + ".");
        }

        int emitted = 0;
        for (SpiralStairCtmGeometry.Fragment fragment : fragments) {
            List<SpiralStairCtmGeometry.CellVertex> vertices = fragment.vertices();
            int offsetX = SpiralStairCtmGeometry.offsetX(quad.lightFace(), fragment);
            int offsetY = SpiralStairCtmGeometry.offsetY(quad.lightFace(), fragment);
            int offsetZ = SpiralStairCtmGeometry.offsetZ(quad.lightFace(), fragment);
            int tileIndex = rule.selection().tileIndex(
                    pos.getX() + offsetX, pos.getY() + offsetY, pos.getZ() + offsetZ,
                    quad.lightFace());
            Direction cullFace = cullFaceForOffset(quad.cullFace(), offsetX, offsetY, offsetZ);
            TextureAtlasSprite stock = sprites.get(tileIndex);
            if (rule.grout() != null) {
                emitted += emitGrout(emitter, quad, fragment.spriteVertices(quad.lightFace()),
                        cullFace, stock, rule.grout(), transportGrout);
                continue;
            }

            if (vertices.size() == 3) {
                emitRepeatPrimitive(emitter, quad, cullFace,
                        padTriangle(vertices.get(0), vertices.get(1), vertices.get(2)),
                        stock);
                emitted++;
            } else if (vertices.size() == 4) {
                emitRepeatPrimitive(emitter, quad, cullFace, vertices, stock);
                emitted++;
            } else {
                SpiralStairCtmGeometry.CellVertex first = vertices.get(0);
                for (int index = 1; index < vertices.size() - 1; index++) {
                    emitRepeatPrimitive(emitter, quad, cullFace,
                            padTriangle(first, vertices.get(index), vertices.get(index + 1)),
                            stock);
                    emitted++;
                }
            }
        }
        if (SynapheiaMetrics.enabled()) SynapheiaMetrics.event("stage_invoked", SynapheiaMode.SYNAPHEIA, snapshot.generation(), fields(
                "stage", "repeat", "model_identifier", blockId.toString(),
                "block_id", blockId.toString(), "rule_id", rule.id(),
                "block_pos", List.of(pos.getX(), pos.getY(), pos.getZ()),
                "emitted_surface_count", emitted, "blockstate", state.toString()
        ));
        return emitted;
    }

    private static int emitGrout(QuadEmitter emitter, CapturedQuad source, List<SpiralStairCtmGeometry.Vertex> vertices,
                                 Direction cullFace, TextureAtlasSprite stock, SynapheiaGrout grout, boolean transportGrout) {
        int width = stock.contents().width();
        var partition = SynapheiaGrout.partition(vertices, width, source.lightFace(), transportGrout);
        short renderType = transportGrout
                ? ErydonTiledRelief.renderType(stock.contents().name(), grout, partition.orientation()) : 0;
        TextureAtlasSprite mask = null;
        int emitted = 0;
        for (var piece : partition.pieces()) {
            if (piece.grout() && mask == null) mask = grout.sprite(width);
            TextureAtlasSprite sprite = piece.grout() ? mask : stock;
            var corners = piece.vertices();
            if (corners.size() == 4) {
                emitGroutPrimitive(emitter, source, cullFace, corners, sprite, renderType);
                emitted++;
            } else {
                for (int i = 1; i + 1 < corners.size(); i++) {
                    emitGroutPrimitive(emitter, source, cullFace,
                            padTriangle(corners.get(0), corners.get(i), corners.get(i + 1)), sprite, renderType);
                    emitted++;
                }
            }
        }
        return emitted;
    }

    private static void emitGroutPrimitive(QuadEmitter emitter, CapturedQuad source, Direction cullFace,
                                           List<SpiralStairCtmGeometry.Vertex> vertices, TextureAtlasSprite sprite, short renderType) {
        emitter.copyFrom(source.quad());
        emitter.cullFace(cullFace);
        emitter.nominalFace(source.quad().nominalFace());
        for (int i = 0; i < 4; i++) {
            var vertex = vertices.get(i);
            emitter.pos(i, vertex.x(), vertex.y(), vertex.z());
            emitter.uv(i, vertex.sourceU(), vertex.sourceV());
            emitter.color(i, vertex.color());
            emitter.lightmap(i, vertex.lightmap());
            if (vertex.hasNormal()) emitter.normal(i, vertex.normalX(), vertex.normalY(), vertex.normalZ());
        }
        emitter.materialBake(new Material.Baked(sprite, false), MutableQuadView.BAKE_NORMALIZED);
        ErydonTiledRelief.emit(emitter, renderType);
    }

    static <T> List<T> padTriangle(T first, T second, T third) {
        // Indium may rotate a quad to use the opposite AO diagonal. Repeating the first
        // vertex keeps the first three vertices non-degenerate in either orientation,
        // which Iris requires when deriving the PBR tangent.
        return List.of(first, second, third, first);
    }

    private static void emitRepeatPrimitive(QuadEmitter emitter,
                                            CapturedQuad source,
                                            Direction cullFace,
                                            List<SpiralStairCtmGeometry.CellVertex> vertices,
                                            TextureAtlasSprite sprite) {
        emitter.copyFrom(source.quad());
        emitter.cullFace(cullFace);
        emitter.nominalFace(source.quad().nominalFace());
        for (int index = 0; index < 4; index++) {
            SpiralStairCtmGeometry.CellVertex cellVertex = vertices.get(index);
            SpiralStairCtmGeometry.Vertex vertex = cellVertex.vertex();
            emitter.pos(index, vertex.x(), vertex.y(), vertex.z());
            emitter.uv(index, SpiralStairCtmGeometry.u(source.lightFace(), cellVertex),
                    SpiralStairCtmGeometry.v(source.lightFace(), cellVertex));
            emitter.color(index, vertex.color());
            emitter.lightmap(index, vertex.lightmap());
            if (vertex.hasNormal()) {
                emitter.normal(index, vertex.normalX(), vertex.normalY(), vertex.normalZ());
            }
        }
        emitter.materialBake(new Material.Baked(sprite, false), MutableQuadView.BAKE_NORMALIZED);
        emitter.emit();
    }

    private void emitOverlay(QuadEmitter emitter,
                             BlockAndTintGetter view,
                             BlockState state,
                             BlockPos pos,
                             Direction face,
                             SynapheiaManifest.Rule rule) {
        List<TextureAtlasSprite> sprites = SynapheiaService.sprites(snapshot, rule);
        if (sprites == null || sprites.size() != 47) {
            throw new IllegalStateException("Synapheia overlay sprites are unavailable for " + rule.resourceId() + ".");
        }
        int mask = connectionMask(view, state, pos, face, rule.innerSeams());
        int tileIndex = connectedTileIndex(mask);

        emitter.square(face, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F);
        emitter.color(-1, -1, -1, -1);
        emitter.tintIndex(-1);
        emitter.uvUnitSquare();
        emitter.materialBake(new Material.Baked(sprites.get(tileIndex), false), MutableQuadView.BAKE_NORMALIZED);
        emitter.chunkLayer(rule.layer() == SynapheiaManifest.OverlayLayer.TRANSLUCENT
                ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.CUTOUT);
        emitter.ambientOcclusion(state.getLightEmission() == 0 ? TriState.TRUE : TriState.FALSE);
        emitter.emit();

        if (SynapheiaMetrics.enabled()) SynapheiaMetrics.event("tile_selected", SynapheiaMode.SYNAPHEIA, snapshot.generation(), fields(
                "stage", "overlay_ctm", "rule_id", rule.id(), "tile_index", tileIndex,
                "connection_mask", mask, "face_direction", face.getSerializedName(),
                "block_pos", List.of(pos.getX(), pos.getY(), pos.getZ())
        ));
    }

    private static int connectionMask(BlockAndTintGetter view,
                                      BlockState state,
                                      BlockPos pos,
                                      Direction face,
                                      boolean innerSeams) {
        Direction[] directions = faceDirections(face);
        int mask = 0;
        for (int index = 0; index < 4; index++) {
            if (connects(view, state, pos.relative(directions[index]), face, innerSeams)) {
                mask |= 1 << (index * 2);
            }
        }
        for (int index = 0; index < 4; index++) {
            int next = (index + 1) & 3;
            int firstBit = 1 << (index * 2);
            int nextBit = 1 << (next * 2);
            if ((mask & firstBit) != 0 && (mask & nextBit) != 0
                    && connects(view, state, pos.relative(directions[index]).relative(directions[next]),
                    face, innerSeams)) {
                mask |= 1 << (index * 2 + 1);
            }
        }
        return mask;
    }

    private static boolean connects(BlockAndTintGetter view,
                                    BlockState state,
                                    BlockPos target,
                                    Direction face,
                                    boolean innerSeams) {
        if (view.getBlockState(target).getBlock() != state.getBlock()) {
            return false;
        }
        return !innerSeams || view.getBlockState(target.relative(face)).getBlock() != state.getBlock();
    }

    private static Direction[] faceDirections(Direction face) {
        Direction vertical = face == Direction.UP ? Direction.NORTH
                : face == Direction.DOWN ? Direction.SOUTH : Direction.UP;
        Direction horizontal = face.getAxisDirection() == Direction.AxisDirection.NEGATIVE
                ? vertical.getClockWise(face.getAxis())
                : vertical.getCounterClockWise(face.getAxis());
        return new Direction[]{horizontal, vertical.getOpposite(), horizontal.getOpposite(), vertical};
    }

    private static boolean isUnitSquare(QuadView quad) {
        if (quad.lightFace() == null) {
            return false;
        }
        for (int i = 0; i < 4; i++) {
            float first;
            float second;
            switch (quad.lightFace().getAxis()) {
                case X -> { first = quad.y(i); second = quad.z(i); }
                case Y -> { first = quad.x(i); second = quad.z(i); }
                case Z -> { first = quad.y(i); second = quad.x(i); }
                default -> throw new IllegalStateException("Unexpected face axis.");
            }
            if (!unitBoundary(first) || !unitBoundary(second)) {
                return false;
            }
        }
        return true;
    }

    private static boolean unitBoundary(float value) {
        return Math.abs(value) < UNIT_EPSILON || Math.abs(value - 1.0F) < UNIT_EPSILON;
    }

    private static SpriteFinder spriteFinder() {
        SpriteFinder current = spriteFinder;
        if (current == null) {
            var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            spriteFinder = current = ((FabricTextureAtlas) atlas).spriteFinder();
        }
        return current;
    }

    private static Map<String, Object> fields(Object... entries) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            fields.put((String) entries[index], entries[index + 1]);
        }
        return fields;
    }

    private record CapturedQuad(QuadView quad, Direction lightFace, Direction cullFace,
                                List<SpiralStairCtmGeometry.Vertex> vertices) { }

    private record OverlayKey(String ruleId, Direction face) {
    }
}
