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
package org.spongepowered.common.test.gametest.world;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.common.config.SpongeGameConfigs;
import org.spongepowered.common.config.inheritable.SpawnerCategory;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests that a world's Sponge spawn limits decide whether a category may spawn at all. Since 26.x the natural spawner
 * first filters the categories world-wide, before the per-chunk check Sponge replaces, and that filter kept vanilla's
 * caps: limits above vanilla's had no effect, as with Almura's raised aquatic limit on Orilla.
 *
 * <p>Ambients (bats) stand in for every category Sponge has a limit for. The spawn state counts only the test's own
 * chunk and treats the world as one vanilla mob cap's worth of chunks, so its world-wide cap is the per-chunk limit.</p>
 */
@GameTestGroup("spawn_limit")
public final class SpawnLimitGameTests {

    private static final String STRUCTURE = "sponge:empty_3x3x3";
    private static final BlockPos BATS = new BlockPos(1, 1, 1);
    // NaturalSpawner.MAGIC_NUMBER: this many spawnable chunks make the world-wide cap equal the per-chunk limit
    private static final int ONE_CAP_OF_CHUNKS = 17 * 17;

    // 20 bats are over vanilla's 15 but under the world's limit, so ambients may still spawn
    @GameTest(structure = SpawnLimitGameTests.STRUCTURE)
    void higherLimitLetsCategorySpawn(final GameTestHelper helper) {
        final boolean spawns = SpawnLimitGameTests.ambientsSpawn(helper, 20, MobCategory.AMBIENT.getMaxInstancesPerChunk() + 30);
        GameTestAssertions.assertTrue(helper, spawns, "Ambients may not spawn though the world's limit is above their count");
        helper.succeed();
    }

    // 10 bats are under vanilla's 15 but over the world's limit, so ambients may not spawn
    @GameTest(structure = SpawnLimitGameTests.STRUCTURE)
    void lowerLimitStopsCategorySpawning(final GameTestHelper helper) {
        final boolean spawns = SpawnLimitGameTests.ambientsSpawn(helper, 10, 5);
        GameTestAssertions.assertFalse(helper, spawns, "Ambients may spawn though the world's limit is below their count");
        helper.succeed();
    }

    /** Whether ambients may spawn world-wide with {@code bats} bats in the test's chunk and the world's limit at {@code limit} */
    private static boolean ambientsSpawn(final GameTestHelper helper, final int bats, final int limit) {
        final ServerLevel level = helper.getLevel();
        final SpawnerCategory.SpawnLimitsSubCategory limits = SpongeGameConfigs.getForWorld(level).get().spawner.spawnLimits;
        final int previous = limits.ambient;
        final List<Entity> spawned = new ArrayList<>();
        try {
            for (int i = 0; i < bats; i++) {
                // Not persistent, as the helper makes its mobs, since the spawner leaves persistent mobs out of its count
                spawned.add(helper.spawnEntity(EntityTypes.BAT, Vec3.atBottomCenterOf(SpawnLimitGameTests.BATS)).requirePersistence(false).spawn());
            }
            limits.ambient = limit;
            final long chunk = ChunkPos.pack(helper.absolutePos(SpawnLimitGameTests.BATS));
            final NaturalSpawner.SpawnState state = NaturalSpawner.createState(
                SpawnLimitGameTests.ONE_CAP_OF_CHUNKS,
                level,
                (key, output) -> {
                    if (key == chunk) {
                        output.accept(level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key)));
                    }
                },
                new LocalMobCapCalculator(level.getChunkSource().chunkMap)
            );
            return NaturalSpawner.getFilteredSpawningCategories(state, true, true).contains(MobCategory.AMBIENT);
        } finally {
            // The tests share the world, so give it back its limit and leave no bats behind
            limits.ambient = previous;
            spawned.forEach(Entity::discard);
        }
    }
}
