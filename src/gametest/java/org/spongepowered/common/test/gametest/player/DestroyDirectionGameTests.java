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
package org.spongepowered.common.test.gametest.player;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.event.EventListener;
import org.spongepowered.api.event.block.InteractBlockEvent;
import org.spongepowered.common.mixin.gametest.ServerPlayerGameModeAccessor_GameTest;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.common.test.gametest.SpongeGameTests;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests the {@code CHANGE_DESTROY_DIRECTION} player action, which 26.x clients send when they turn to another face of
 * the block they are destroying. It reached the primary {@link InteractBlockEvent}, which only knows starting and
 * aborting, threw "unreachable code" and the packet was dropped. It must reach vanilla without an event of its own.
 */
@GameTestGroup("destroy_direction")
public final class DestroyDirectionGameTests {

    private static final String STRUCTURE = "sponge:empty_3x3x3";
    private static final BlockPos BLOCK = new BlockPos(1, 1, 1);
    private static final Vec3 PLAYER = new Vec3(1.5, 1, 0.2);

    @GameTest(structure = DestroyDirectionGameTests.STRUCTURE)
    void changedDirectionReachesVanilla(final GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        helper.setBlock(DestroyDirectionGameTests.BLOCK, Blocks.STONE);
        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        final Vec3 pos = helper.absoluteVec(DestroyDirectionGameTests.PLAYER);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        final BlockPos block = helper.absolutePos(DestroyDirectionGameTests.BLOCK);

        final AtomicInteger events = new AtomicInteger();
        final EventListener<InteractBlockEvent.Primary> listener = event -> events.incrementAndGet();
        SpongeGameTests.listen(InteractBlockEvent.Primary.class, listener);
        try {
            player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, block, Direction.NORTH, 1));
            GameTestAssertions.assertTrue(helper, ((ServerPlayerGameModeAccessor_GameTest) player.gameMode).gametest$isDestroyingBlock(), "The player did not start destroying the block");
            GameTestAssertions.assertValueEqual(helper, events.get(), 1, "interact block events for starting to destroy the block");

            try {
                player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.CHANGE_DESTROY_DIRECTION, block, Direction.UP, 2));
            } catch (final RuntimeException e) {
                GameTestAssertions.assertTrue(helper, false, "Changing the destroy direction threw " + e);
            }
            GameTestAssertions.assertValueEqual(helper, ((ServerPlayerGameModeAccessor_GameTest) player.gameMode).gametest$destroyDirection(), Direction.UP,
                "direction of the block being destroyed");
            GameTestAssertions.assertValueEqual(helper, events.get(), 1, "interact block events after changing the destroy direction");
        } finally {
            Sponge.eventManager().unregisterListeners(listener);
        }
        helper.succeed();
    }
}
