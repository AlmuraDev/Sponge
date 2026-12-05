/*
 * This file is part of Sponge, licensed under the MIT License (MIT).
 *
 * Copyright (c) SpongePowered <https://www.spongepowered.org>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package org.spongepowered.common.test.gametest.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.common.event.tracking.TrackingUtil;
import org.spongepowered.common.mixin.gametest.AbstractContainerMenuAccessor_GameTest;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

/**
 * Tests that a block entity changing another container while it ticks synchronizes that container's viewers. A mod's
 * pipe (through NeoForge's item transfer) emptying an open chest changed the chest, not the ticking pipe, and only the
 * pipe's viewers were synchronized. The open menu noticed the change on the viewer's next packet and logged it as slot
 * transactions without an event. A furnace's tick stands in for the pipe's, since vanilla's own transfers (hoppers)
 * are synchronized by Sponge's transfer handling anyway.
 */
@GameTestGroup("container_sync")
public final class ContainerViewerSyncGameTests {

    private static final String STRUCTURE = "sponge:empty_3x3x3";
    private static final BlockPos PIPE = new BlockPos(2, 1, 1);
    private static final BlockPos CHEST = new BlockPos(1, 1, 1);
    private static final Vec3 PLAYER = new Vec3(0.5, 1, 0.5);

    @GameTest(structure = ContainerViewerSyncGameTests.STRUCTURE)
    void blockEntityEmptyingOpenChestSyncsItsViewer(final GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        helper.setBlock(ContainerViewerSyncGameTests.PIPE, Blocks.FURNACE);
        helper.setBlock(ContainerViewerSyncGameTests.CHEST, Blocks.CHEST);
        final BlockEntity pipe = helper.getBlockEntity(ContainerViewerSyncGameTests.PIPE, BlockEntity.class);
        final ChestBlockEntity chest = helper.getBlockEntity(ContainerViewerSyncGameTests.CHEST, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.DIAMOND));

        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        final Vec3 pos = helper.absoluteVec(ContainerViewerSyncGameTests.PLAYER);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        player.openMenu(chest);
        final AbstractContainerMenu menu = player.containerMenu;
        GameTestAssertions.assertTrue(helper, menu != player.inventoryMenu, "The chest did not open");
        GameTestAssertions.assertTrue(helper, ContainerViewerSyncGameTests.sentChestSlot(menu).matches(new ItemStack(Items.DIAMOND)),
            "The viewer was not sent the chest's diamond");

        // The viewer's own tick first records what it was sent, which a later change is compared against
        helper.runAfterDelay(1, () -> {
            // The pipe's tick takes the diamond out of the chest, as NeoForge's item handler does
            TrackingUtil.tickTileEntity(pipe, () -> chest.removeItem(0, 1));

            helper.assertTrue(chest.getItem(0).isEmpty(), "The pipe did not empty the chest");
            helper.assertTrue(player.containerMenu == menu, "The chest's menu was closed");
            helper.assertTrue(ContainerViewerSyncGameTests.sentChestSlot(menu).matches(ItemStack.EMPTY),
                "The chest's viewer was not synchronized when the ticking block entity emptied the chest");
            helper.succeed();
        });
    }

    /** What the viewer's client was last sent for the chest's first slot */
    private static RemoteSlot sentChestSlot(final AbstractContainerMenu menu) {
        return ((AbstractContainerMenuAccessor_GameTest) menu).gametest$remoteSlots().get(0);
    }
}
