package io.github.hectorcruz7629beep.imperio.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * Server-owned menu context for the vanilla enchanting table.
 * The client receives only a bounded, compressed snapshot of enabled datapack trees.
 */
public final class MasteryMenu extends AbstractContainerMenu {
    private static final int MAX_COMPRESSED_BYTES = 30_000;
    private static final int MAX_DECOMPRESSED_BYTES = 1_000_000;

    private final BlockPos tablePosition;
    private final String treeJson;

    /** Client factory invoked by Forge through IForgeMenuType. */
    public MasteryMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(
                containerId,
                inventory,
                data.readBlockPos(),
                decodePayload(data.readByteArray(MAX_COMPRESSED_BYTES))
        );
    }

    /** Server-side menu instance. */
    public MasteryMenu(int containerId, Inventory inventory, BlockPos tablePosition) {
        this(containerId, inventory, tablePosition, "{\"trees\":[]}");
    }

    private MasteryMenu(int containerId, Inventory inventory, BlockPos tablePosition, String treeJson) {
        super(ImperioMenus.MASTERY.get(), containerId);
        this.tablePosition = tablePosition;
        this.treeJson = treeJson;
    }

    public BlockPos tablePosition() {
        return tablePosition;
    }

    public String treeJson() {
        return treeJson;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(tablePosition).is(Blocks.ENCHANTING_TABLE)
                && player.distanceToSqr(
                        tablePosition.getX() + 0.5D,
                        tablePosition.getY() + 0.5D,
                        tablePosition.getZ() + 0.5D
                ) <= 64.0D;
    }

    private static String decodePayload(byte[] compressed) {
        if (compressed.length == 0) {
            return "{\"trees\":[]}";
        }

        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            byte[] decoded = gzip.readNBytes(MAX_DECOMPRESSED_BYTES + 1);
            if (decoded.length > MAX_DECOMPRESSED_BYTES) {
                return "{\"trees\":[]}";
            }
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return "{\"trees\":[]}";
        }
    }
}
