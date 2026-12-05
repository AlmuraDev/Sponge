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

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.api.ResourceKey;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.entity.living.player.gamemode.GameMode;
import org.spongepowered.api.entity.living.player.gamemode.GameModes;
import org.spongepowered.api.world.WorldTypes;
import org.spongepowered.api.world.difficulty.Difficulties;
import org.spongepowered.api.world.difficulty.Difficulty;
import org.spongepowered.api.world.gamerule.GameRule;
import org.spongepowered.api.world.generation.ChunkGenerator;
import org.spongepowered.api.world.generation.config.flat.FlatGeneratorConfigs;
import org.spongepowered.api.world.server.ServerWorld;
import org.spongepowered.api.world.server.WorldArchetype;
import org.spongepowered.api.world.server.WorldArchetypeType;
import org.spongepowered.api.world.server.WorldManager;
import org.spongepowered.api.world.server.storage.ServerWorldProperties;
import org.spongepowered.common.SpongeCommon;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Tests what a Sponge world keeps of its own properties: the game rules it lists, a difficulty set through the API
 * when the server forces its difficulty on every world, and its game mode when it is loaded again.
 */
@GameTestGroup("world_properties")
public final class WorldPropertiesGameTests {

    // Loading and unloading a world finish on Sponge's async scheduler, which keeps wall-clock time while the game test
    // server ticks as fast as it can: a budget for a slow machine, not how long it takes
    private static final int MAX_TICKS = 20 * 60 * 5;

    // A world's GameRuleMap only holds the rules that were changed, which is all a world loaded from disk reads back, so
    // listing its keys showed none of the others
    @GameTest(maxTicks = WorldPropertiesGameTests.MAX_TICKS)
    void loadedWorldListsEveryGameRule(final GameTestHelper helper) {
        final ResourceKey key = ResourceKey.sponge("gametest_listed_game_rules");
        final MinecraftServer server = helper.getLevel().getServer();
        final List<String> problems = new ArrayList<>();

        final CompletableFuture<Boolean> done = WorldPropertiesGameTests.load(key)
            .thenCompose($ -> WorldPropertiesGameTests.unload(key))
            .thenCompose($ -> WorldPropertiesGameTests.loadSaved(key))
            .thenApplyAsync(world -> {
                final GameRules rules = ((ServerLevel) world).getGameRules();
                final Map<GameRule<?>, ?> listed = world.properties().gameRules();
                final long available = rules.availableRules().count();
                if (listed.size() != available) {
                    problems.add("The world lists " + listed.size() + " game rules rather than " + available);
                }
                rules.availableRules().forEach(rule -> {
                    final Object value = listed.get((GameRule<?>) (Object) rule);
                    if (!Objects.equals(value, rules.get(rule))) {
                        problems.add(rule + " is listed as " + value + " rather than " + rules.get(rule));
                    }
                });
                return world;
            }, server)
            .thenCompose($ -> WorldPropertiesGameTests.unloadAndDelete(key));

        helper.succeedWhen(() -> {
            WorldPropertiesGameTests.finished(helper, done);
            GameTestAssertions.assertTrue(helper, problems.isEmpty(), String.join("; ", problems));
        });
    }

    /**
     * A dedicated server forces its difficulty on every world when one is loaded, through
     * {@link MinecraftServer#setDifficulty}. A difficulty set through the API must count as the world's own.
     */
    @GameTest(maxTicks = WorldPropertiesGameTests.MAX_TICKS)
    void difficultySurvivesForcedDifficulty(final GameTestHelper helper) {
        final ResourceKey key = ResourceKey.sponge("gametest_kept_difficulty");
        final MinecraftServer server = helper.getLevel().getServer();
        final Difficulty[] difficulties = new Difficulty[3];

        final CompletableFuture<Boolean> done = WorldPropertiesGameTests.load(key)
            .thenApplyAsync(world -> {
                final Difficulty defaultWorld = (Difficulty) (Object) server.getWorldData().getDifficulty();
                final Difficulty own = defaultWorld == Difficulties.PEACEFUL.get() ? Difficulties.HARD.get() : Difficulties.PEACEFUL.get();
                final Difficulty forced = own == Difficulties.HARD.get() ? Difficulties.EASY.get() : Difficulties.NORMAL.get();
                world.properties().setDifficulty(own);
                try {
                    server.setDifficulty((net.minecraft.world.Difficulty) (Object) forced, true);
                    difficulties[2] = world.properties().difficulty();
                } finally {
                    // The tests share the default world, so give it its difficulty back
                    server.setDifficulty((net.minecraft.world.Difficulty) (Object) defaultWorld, true);
                }
                difficulties[0] = own;
                difficulties[1] = forced;
                return world;
            }, server)
            .thenCompose($ -> WorldPropertiesGameTests.unloadAndDelete(key));

        helper.succeedWhen(() -> {
            WorldPropertiesGameTests.finished(helper, done);
            GameTestAssertions.assertTrue(
                helper,
                difficulties[2] == difficulties[0],
                "The world's difficulty became " + WorldPropertiesGameTests.name(difficulties[2]) + " when the server forced "
                    + WorldPropertiesGameTests.name(difficulties[1]) + ", rather than staying " + WorldPropertiesGameTests.name(difficulties[0])
            );
        });
    }

    /**
     * Outside single player the {@code ServerLevel} constructor sets its level data's game mode to the server's default.
     * Vanilla's levels share the server's level data, but a Sponge world has its own, which lost its game mode each time
     * the world was loaded.
     */
    @GameTest(maxTicks = WorldPropertiesGameTests.MAX_TICKS)
    void gameModeSurvivesReload(final GameTestHelper helper) {
        final ResourceKey key = ResourceKey.sponge("gametest_kept_game_mode");
        final MinecraftServer server = helper.getLevel().getServer();
        final GameMode[] gameModes = new GameMode[2];

        final CompletableFuture<Boolean> done = WorldPropertiesGameTests.load(key)
            .thenApplyAsync(world -> {
                final GameMode serverDefault = (GameMode) (Object) server.getDefaultGameType();
                gameModes[0] = serverDefault == GameModes.ADVENTURE.get() ? GameModes.SURVIVAL.get() : GameModes.ADVENTURE.get();
                world.properties().setGameMode(gameModes[0]);
                return world;
            }, server)
            .thenCompose($ -> WorldPropertiesGameTests.unload(key))
            // From what it saved, as a restart loads it
            .thenCompose($ -> WorldPropertiesGameTests.loadSaved(key))
            .thenApply(world -> {
                gameModes[1] = world.properties().gameMode();
                return world;
            })
            .thenCompose($ -> WorldPropertiesGameTests.unloadAndDelete(key));

        helper.succeedWhen(() -> {
            WorldPropertiesGameTests.finished(helper, done);
            GameTestAssertions.assertTrue(
                helper,
                gameModes[1] == gameModes[0],
                "The world's game mode was " + WorldPropertiesGameTests.name(gameModes[1]) + " once loaded again, rather than "
                    + WorldPropertiesGameTests.name(gameModes[0])
            );
        });
    }

    // A superflat, so creating the world generates next to nothing
    private static CompletableFuture<ServerWorld> load(final ResourceKey key) {
        final WorldArchetype archetype = WorldArchetype.of(
            WorldArchetypeType.of(WorldTypes.OVERWORLD.get(), ChunkGenerator.flat(FlatGeneratorConfigs.CLASSIC_FLAT.get())));
        return Sponge.server().worldManager().loadWorld(key, ServerWorldProperties.LoadOptions.create(archetype))
            .thenApply(world -> world.orElseThrow(() -> new IllegalStateException(key + " was not loaded")));
    }

    private static CompletableFuture<ServerWorld> loadSaved(final ResourceKey key) {
        return Sponge.server().worldManager().loadWorld(key, ServerWorldProperties.LoadOptions.load())
            .thenApply(world -> world.orElseThrow(() -> new IllegalStateException(key + " was not loaded again")));
    }

    private static CompletableFuture<Boolean> unload(final ResourceKey key) {
        return Sponge.server().worldManager().unloadWorld(key).thenApply(unloaded -> {
            if (!unloaded) {
                throw new IllegalStateException(key + " was not unloaded");
            }
            return true;
        });
    }

    private static CompletableFuture<Boolean> unloadAndDelete(final ResourceKey key) {
        final WorldManager manager = Sponge.server().worldManager();
        return WorldPropertiesGameTests.unload(key).thenCompose($ -> manager.deleteWorld(key));
    }

    private static void finished(final GameTestHelper helper, final CompletableFuture<?> done) {
        GameTestAssertions.assertTrue(helper, done.isDone(), "The world has not finished loading and unloading");
        if (done.isCompletedExceptionally()) {
            final Throwable error = done.handle(($, e) -> e).join();
            SpongeCommon.logger().error("Loading or unloading the world failed", error);
            GameTestAssertions.assertTrue(helper, false, "Loading or unloading the world failed: " + error);
        }
    }

    private static String name(final Object registered) {
        if (registered instanceof GameMode mode) {
            return mode.key(org.spongepowered.api.registry.RegistryTypes.GAME_MODE).asString();
        }
        if (registered instanceof Difficulty difficulty) {
            return difficulty.key(org.spongepowered.api.registry.RegistryTypes.DIFFICULTY).asString();
        }
        return String.valueOf(registered);
    }
}
