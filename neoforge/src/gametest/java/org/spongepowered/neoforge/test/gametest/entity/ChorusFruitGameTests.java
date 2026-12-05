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
package org.spongepowered.neoforge.test.gametest.entity;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.event.EventContextKeys;
import org.spongepowered.api.event.EventListener;
import org.spongepowered.api.event.cause.entity.MovementType;
import org.spongepowered.api.event.cause.entity.MovementTypes;
import org.spongepowered.api.event.entity.MoveEntityEvent;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.common.test.gametest.SpongeGameTests;
import org.spongepowered.common.util.VecHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests eating a chorus fruit while another mod redirects its teleport, as GriefDefender does to protect its claims
 * (see {@code TeleportRandomlyConsumeEffectMixin_Neo_GameTest}). Sponge wraps the call rather than redirecting it, since
 * two redirects of one call cannot both apply: with GriefDefender installed the server did not start. The teleport
 * must still go through the other mod's redirect, throw a {@link MoveEntityEvent} with the chorus fruit movement type,
 * and stay put when that event is cancelled.
 */
@GameTestGroup("chorus_fruit")
public final class ChorusFruitGameTests {

    /** How many chorus fruit teleports went through the redirect of {@code TeleportRandomlyConsumeEffectMixin_Neo_GameTest} */
    public static final AtomicInteger REDIRECTED = new AtomicInteger();

    private static final Vec3 PLAYER = new Vec3(0.5, 1, 0.5);

    @GameTest(skyAccess = true)
    void teleportKeepsChorusFruitMovementType(final GameTestHelper helper) {
        final ServerPlayer player = ChorusFruitGameTests.player(helper);
        final int redirected = ChorusFruitGameTests.REDIRECTED.get();
        final List<Optional<MovementType>> moves = ChorusFruitGameTests.eat(helper, player, null);

        GameTestAssertions.assertTrue(helper, ChorusFruitGameTests.REDIRECTED.get() > redirected, "The teleport did not go through the other mod's redirect");
        GameTestAssertions.assertTrue(helper, !moves.isEmpty(), "Eating the chorus fruit threw no move event");
        GameTestAssertions.assertTrue(helper, moves.get(0).equals(Optional.of(MovementTypes.CHORUS_FRUIT.get())),
            "The teleport's movement type was " + ChorusFruitGameTests.names(moves) + " rather than chorus fruit");
        helper.succeed();
    }

    @GameTest(skyAccess = true)
    void cancelledTeleportKeepsPlayerInPlace(final GameTestHelper helper) {
        final ServerPlayer player = ChorusFruitGameTests.player(helper);
        final Vec3 before = player.position();
        final List<Optional<MovementType>> moves = ChorusFruitGameTests.eat(helper, player, before);

        // Vanilla tries again when a teleport fails, so a cancelled teleport throws an event for each try
        GameTestAssertions.assertTrue(helper, !moves.isEmpty(), "Eating the chorus fruit threw no move event");
        GameTestAssertions.assertTrue(helper, moves.stream().allMatch(type -> type.equals(Optional.of(MovementTypes.CHORUS_FRUIT.get()))),
            "The tries had movement types " + ChorusFruitGameTests.names(moves));
        GameTestAssertions.assertValueEqual(helper, player.position(), before, "position after a cancelled teleport");
        helper.succeed();
    }

    /**
     * Eats a chorus fruit, and gives the movement type of each move of the player that it threw. With {@code home}, each
     * move away from it is cancelled; a failed try moves the player back home, which is left alone.
     */
    private static List<Optional<MovementType>> eat(final GameTestHelper helper, final ServerPlayer player, final @Nullable Vec3 home) {
        final List<Optional<MovementType>> moves = new ArrayList<>();
        final EventListener<MoveEntityEvent> listener = event -> {
            if (event.entity() == player) {
                moves.add(event.context().get(EventContextKeys.MOVEMENT_TYPE));
                if (home != null && !event.destinationPosition().equals(VecHelper.toVector3d(home))) {
                    event.setCancelled(true);
                }
            }
        };
        SpongeGameTests.listen(MoveEntityEvent.class, listener);
        try {
            final ItemStack fruit = player.getMainHandItem();
            fruit.finishUsingItem(helper.getLevel(), player);
        } finally {
            Sponge.eventManager().unregisterListeners(listener);
        }
        return moves;
    }

    private static List<String> names(final List<Optional<MovementType>> moves) {
        return moves.stream()
            .map(type -> type.map(t -> t.key(org.spongepowered.api.registry.RegistryTypes.MOVEMENT_TYPE).asString()).orElse("none"))
            .toList();
    }

    private static ServerPlayer player(final GameTestHelper helper) {
        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        final Vec3 pos = helper.absoluteVec(ChorusFruitGameTests.PLAYER);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHORUS_FRUIT));
        return player;
    }
}
