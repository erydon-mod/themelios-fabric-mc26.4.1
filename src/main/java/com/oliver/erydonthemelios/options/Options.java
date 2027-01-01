package com.oliver.erydonthemelios.options;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import java.util.List;

/** Each mod owns its own channel and validates its own edits, including standalone installs. */
public final class Options implements ModInitializer {
    static final String ID = "themelios";
    static final CustomPacketPayload.Type<Edit> CHANNEL =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ID, "block_options_v1"));
    static final int MAX_STEPS = 64;

    public static boolean primary(BlockState state, ItemStack stack) {
        return stack.isEmpty() || (!stack.is(state.getBlock().asItem()) && !stack.is(Items.DEBUG_STICK)
                && !(stack.getItem() instanceof BucketItem));
    }

    public static <T extends Comparable<T>> List<BlockState> values(BlockState state, Property<T> property) {
        return property.getPossibleValues().stream().map(v -> state.setValue(property, v)).toList();
    }

    static boolean owns(BlockState state) {
        return ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
    }

    record Edit(BlockPos hit, BlockPos anchor, int expected, int[] path) implements CustomPacketPayload {
        static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.ofMember(Edit::write, Edit::read);

        @Override public Type<Edit> type() { return CHANNEL; }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(hit).writeBlockPos(anchor).writeVarInt(expected).writeVarIntArray(path);
        }

        private static Edit read(FriendlyByteBuf buf) {
            var edit = new Edit(buf.readBlockPos(), buf.readBlockPos(), buf.readVarInt(), buf.readVarIntArray(MAX_STEPS));
            if (buf.isReadable()) throw new IllegalArgumentException("Unexpected block options data");
            return edit;
        }
    }

    @Override public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(CHANNEL, Edit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CHANNEL, (edit, context) -> {
            var player = context.player();
            if (!apply(player, player.level(), edit.hit, edit.anchor, edit.expected, edit.path)) {
                player.sendOverlayMessage(Component.literal("Can't edit this block. Aim at it again in Creative.")
                        .withStyle(style -> style.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(ID, "cinzel")))));
            }
        });
    }

    private static boolean editable(ServerLevel world, ServerPlayer player, BlockPos pos) {
        return !world.isOutsideBuildHeight(pos) && world.hasChunkAt(pos)
                && world.getWorldBorder().isWithinBounds(pos) && world.mayInteract(player, pos);
    }

    static boolean apply(ServerPlayer player, ServerLevel world, BlockPos hit, BlockPos anchor,
                         int expected, int[] path) {
        if (path.length < 1 || path.length > MAX_STEPS || player.level() != world || !player.isAlive() || !player.isCreative()
                || !player.getAbilities().mayBuild || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(hit)) > 36
                || !editable(world, player, hit) || !editable(world, player, anchor)
                || !owns(world.getBlockState(hit)) || !anchor.equals(OptionPolicy.anchor(world, hit))) return false;
        BlockState start = world.getBlockState(anchor);
        if (!owns(start) || Block.getId(start) != expected) return false;
        // Replay allowed transitions on a draft. Only the final state reaches the world.
        BlockState current = start;
        for (int raw : path) {
            BlockState next = Block.stateById(raw);
            if (!next.is(start.getBlock()) || Block.getId(next) != raw || next == current) return false;
            boolean allowed = false;
            for (Property<?> p : OptionPolicy.controls(world, anchor, current)) {
                if (OptionPolicy.choices(world, anchor, current, p).contains(next)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) return false;
            current = next;
        }
        return current != start && OptionPolicy.apply(player, anchor, start, current);
    }
}
