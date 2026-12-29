package com.oliver.erydonthemelios.client.model;

import com.oliver.erydonthemelios.ErydonThemelios;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class SynapheiaModelLoadingPlugin
        implements PreparableModelLoadingPlugin<SynapheiaManifest.Prepared> {
    private static final Identifier CTM_PHASE = Identifier.fromNamespaceAndPath(ErydonThemelios.MOD_ID, "synapheia_ctm");

    public static boolean ownsCtmModel(Identifier block) {
        return block != null && ErydonThemelios.MOD_ID.equals(block.getNamespace())
                && !SynapheiaService.current().rulesFor(block).isEmpty();
    }

    public static void register() {
        PreparableModelLoadingPlugin.register((state, executor) -> load(state.resourceManager(), executor),
                new SynapheiaModelLoadingPlugin());
    }

    public static CompletableFuture<SynapheiaManifest.Prepared> load(ResourceManager manager, Executor executor) {
        long startedNanos = System.nanoTime();
        SynapheiaMetrics.event("resource_reload_phase", SynapheiaMode.SYNAPHEIA, 0L, fields(
                "phase", "ctm_rule_prepare", "state", "start", "duration_ns", 0L
        ));
        return CompletableFuture.supplyAsync(() -> {
            try {
                SynapheiaManifest.Prepared prepared = SynapheiaManifest.load(manager);
                return prepared.withDuration(System.nanoTime() - startedNanos);
            } catch (RuntimeException exception) {
                String reason = exception.getMessage() == null || exception.getMessage().isBlank()
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
                SynapheiaMetrics.event("ctm_rule_parsed", SynapheiaMode.SYNAPHEIA, 0L, fields(
                        "rule_id", "<active-resource-stack>", "method", "unknown", "status", "rejected",
                        "reason", reason
                ));
                ErydonThemelios.LOGGER.error("[{}] Synapheia cannot load the active CTM rules: {}", ErydonThemelios.MOD_ID, reason);
                throw exception;
            }
        }, executor);
    }

    @Override
    public void initialize(SynapheiaManifest.Prepared prepared, ModelLoadingPlugin.Context context) {
        var snapshot = SynapheiaService.publish(prepared);
        var meshes = new StoneMeshModel.Loader();
        context.modifyBlockModelAfterBake().register(CTM_PHASE, (model, bake) -> {
            var state = bake.state();
            var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!ErydonThemelios.MOD_ID.equals(id.getNamespace())) return model;
            var geometry = meshes.apply(id, state, model);
            return snapshot.rulesFor(id).isEmpty() ? geometry
                    : new SynapheiaRepeatBakedModel(geometry, id, snapshot);
        });
        context.modifyItemModelAfterBake().register(CTM_PHASE, (model, bake) -> {
            var id = bake.itemId();
            if (!ErydonThemelios.MOD_ID.equals(id.getNamespace())) return model;
            return SynapheiaGroutPreviewModel.apply(model, id, snapshot.groutRuleFor(id),
                    bake.bakingContext().blockModelBaker().materials());
        });
    }

    private static Map<String, Object> fields(Object... entries) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            fields.put((String) entries[index], entries[index + 1]);
        }
        return fields;
    }
}
