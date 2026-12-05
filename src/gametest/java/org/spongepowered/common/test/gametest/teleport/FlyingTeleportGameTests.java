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
package org.spongepowered.common.test.gametest.teleport;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.world.server.ServerLocation;
import org.spongepowered.api.world.server.ServerWorld;
import org.spongepowered.api.world.teleport.TeleportHelperFilters;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.util.Optional;

/**
 * Tests the flying filter of the teleport helper, which plugins use to find a safe spot for a flying player (e.g.
 * Nucleus' {@code /home}). Any floor but cactus is safe for it. When Material went away its check became
 * {@code is(CACTUS)} without the negation, so cactus was the only safe floor and flying players never found a spot.
 */
@GameTestGroup("flying_teleport")
public final class FlyingTeleportGameTests {

    private static final String STRUCTURE = "sponge:empty_3x3x3";
    private static final BlockPos FLOOR = new BlockPos(1, 0, 1);
    private static final BlockPos TARGET = FlyingTeleportGameTests.FLOOR.above();

    @GameTest(structure = FlyingTeleportGameTests.STRUCTURE, maxTicks = 1)
    void stoneIsASafeFloor(final GameTestHelper helper) {
        final Optional<ServerLocation> found = FlyingTeleportGameTests.findOver(helper, Blocks.STONE);
        GameTestAssertions.assertTrue(helper, found.isPresent(), "No safe spot was found for a flying player above stone");
        GameTestAssertions.assertValueEqual(
            helper,
            found.get().blockPosition(),
            FlyingTeleportGameTests.location(helper, FlyingTeleportGameTests.TARGET).blockPosition(),
            "safe spot"
        );
        helper.succeed();
    }

    @GameTest(structure = FlyingTeleportGameTests.STRUCTURE, maxTicks = 1)
    void cactusIsNotASafeFloor(final GameTestHelper helper) {
        final Optional<ServerLocation> found = FlyingTeleportGameTests.findOver(helper, Blocks.CACTUS);
        GameTestAssertions.assertFalse(helper, found.isPresent(), "A spot above cactus was taken as safe for a flying player: " + found);
        helper.succeed();
    }

    // Only the target itself is searched, with its floor straight below it
    private static Optional<ServerLocation> findOver(final GameTestHelper helper, final Block floor) {
        helper.setBlock(FlyingTeleportGameTests.FLOOR, floor);
        helper.setBlock(FlyingTeleportGameTests.TARGET, Blocks.AIR);
        helper.setBlock(FlyingTeleportGameTests.TARGET.above(), Blocks.AIR);
        final ServerLocation target = FlyingTeleportGameTests.location(helper, FlyingTeleportGameTests.TARGET);
        return Sponge.server().teleportHelper().findSafeLocation(target, 0, 0, 1, TeleportHelperFilters.FLYING.get());
    }

    private static ServerLocation location(final GameTestHelper helper, final BlockPos relative) {
        final BlockPos pos = helper.absolutePos(relative);
        return ((ServerWorld) helper.getLevel()).location(pos.getX(), pos.getY(), pos.getZ());
    }
}
