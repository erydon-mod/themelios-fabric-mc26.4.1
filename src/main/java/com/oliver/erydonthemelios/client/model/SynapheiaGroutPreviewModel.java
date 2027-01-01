package com.oliver.erydonthemelios.client.model;

import com.oliver.erydonthemelios.client.model.SpiralStairCtmGeometry.Vertex;
import com.oliver.erydonthemelios.mixin.client.CuboidModelAccessor;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Pre-bakes the grout once per item model, using the pending atlas for this reload. */
final class SynapheiaGroutPreviewModel {
    static ItemModel apply(ItemModel model, Identifier id, SynapheiaManifest.Rule rule, MaterialBaker baker) {
        if (!(model instanceof CuboidItemModelWrapper) || !(model instanceof CuboidModelAccessor source)) return model;
        var original = source.themelios$quads().all();
        var fitted = StoneMeshModel.fitItem(id, original);
        var properties = StoneInventoryModel.fit(id.getPath(), source.themelios$properties());
        if (rule == null && fitted == original && properties == source.themelios$properties()) return model;

        var builder = new QuadCollection.Builder();
        if (rule == null) {
            fitted.forEach(builder::addUnculledFace);
        } else {
            var result = new ArrayList<BakedQuad>(fitted.size() * 3);
            int previousWidth = -1;
            TextureAtlasSprite mask = null;
            for (var quad : fitted) {
                int width = quad.materialInfo().sprite().contents().width();
                if (width != previousWidth) {
                    mask = baker.get(new Material(rule.grout().maskId(width)), id::toString).sprite();
                    previousWidth = width;
                }
                appendGrout(quad, mask, result);
            }
            result.forEach(builder::addUnculledFace);
        }
        return CuboidModelAccessor.themelios$create(source.themelios$tints(), builder.build(),
                properties, source.themelios$transformation());
    }

    static void appendGrout(BakedQuad quad, TextureAtlasSprite grout, List<BakedQuad> output) {
        if (!forEachPiece(vertices(quad), quad.direction(), quad.materialInfo().sprite(), grout,
                (vertices, sprite) -> output.add(bake(quad, vertices, sprite)))) {
            output.add(quad);
        }
    }

    private static boolean forEachPiece(List<Vertex> vertices, Direction face, TextureAtlasSprite stock, TextureAtlasSprite grout,
                                        BiConsumer<List<Vertex>, TextureAtlasSprite> output) {
        var pieces = previewPieces(vertices, face, stock.contents().width());
        for (var piece : pieces) {
            TextureAtlasSprite sprite = piece.grout() ? grout : stock;
            var corners = piece.vertices();
            if (corners.size() == 4) {
                output.accept(corners, sprite);
            } else {
                for (int index = 1; index + 1 < corners.size(); index++) {
                    output.accept(SynapheiaRepeatBakedModel.padTriangle(
                            corners.get(0), corners.get(index), corners.get(index + 1)), sprite);
                }
            }
        }
        return !pieces.isEmpty();
    }

    private static List<SynapheiaGrout.Piece> previewPieces(List<Vertex> vertices, Direction face, int width) {
        // Reuse the placed model's projection on curved walls and cornice overhangs.
        var fragments = SynapheiaCellGeometry.split(face, vertices);
        if (fragments.isEmpty()) return SynapheiaGrout.split(vertices, width, face);
        var pieces = new ArrayList<SynapheiaGrout.Piece>(fragments.size() * 3);
        for (var fragment : fragments) {
            pieces.addAll(SynapheiaGrout.split(fragment.spriteVertices(face), width, face));
        }
        return pieces;
    }

    private static List<Vertex> vertices(BakedQuad quad) {
        var sprite = quad.materialInfo().sprite();
        List<Vertex> vertices = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            var position = quad.position(i);
            long uv = quad.packedUV(i);
            vertices.add(new Vertex(position.x(), position.y(), position.z(), -1, 0, false, 0, 0, 0,
                    normalized(UVPair.unpackU(uv), sprite.getU0(), sprite.getU1()),
                    normalized(UVPair.unpackV(uv), sprite.getV0(), sprite.getV1())));
        }
        return vertices;
    }

    private static float normalized(float uv, float min, float max) {
        return SpiralStairCtmGeometry.clamp01((uv - min) / (max - min));
    }

    private static BakedQuad bake(BakedQuad source, List<Vertex> vertices, TextureAtlasSprite sprite) {
        var positions = new Vector3f[4];
        var uv = new long[4];
        for (int i = 0; i < 4; i++) {
            var v = vertices.get(i);
            positions[i] = new Vector3f(v.x(), v.y(), v.z());
            uv[i] = UVPair.pack(sprite.getU(v.sourceU()), sprite.getV(v.sourceV()));
        }
        var info = source.materialInfo();
        if (sprite != info.sprite()) {
            info = new BakedQuad.MaterialInfo(sprite, info.layer(), info.itemRenderType(), info.itemGlintRenderType(),
                    info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), info.lightEmission());
        }
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                uv[0], uv[1], uv[2], uv[3], source.direction(), info);
    }
}
