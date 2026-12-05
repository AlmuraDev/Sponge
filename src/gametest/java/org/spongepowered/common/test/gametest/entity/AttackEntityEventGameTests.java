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
package org.spongepowered.common.test.gametest.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.event.EventListener;
import org.spongepowered.api.event.entity.AttackEntityEvent;
import org.spongepowered.common.mixin.gametest.LivingEntityAccessor_GameTest;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.common.test.gametest.SpongeGameTests;

import java.util.Set;

/**
 * Tests cancelling {@link AttackEntityEvent.Pre} for a player's attack. A cancelled attack must leave its target unhurt
 * and the attack tracker stack as it was, so the next attack still works. Cancelling one sweep target must leave the
 * main attack and the other sweep targets alone: those must still be hurt, which they were not while the sweep took
 * its attack strength from a tracker that never had it set.
 */
@GameTestGroup("attack")
public final class AttackEntityEventGameTests {

    private static final String STRUCTURE = "sponge:empty_3x3x3";
    private static final Vec3 PLAYER = new Vec3(1.5, 1, 0.2);
    private static final Vec3 TARGET = new Vec3(1.5, 1, 1.6);
    private static final Vec3 SWEPT_LEFT = new Vec3(0.55, 1, 1.6);
    private static final Vec3 SWEPT_RIGHT = new Vec3(2.45, 1, 1.6);

    @GameTest(structure = AttackEntityEventGameTests.STRUCTURE)
    void cancelledAttackLeavesTargetUnhurt(final GameTestHelper helper) {
        AttackEntityEventGameTests.floor(helper);
        final ServerPlayer player = AttackEntityEventGameTests.player(helper, Items.STICK);
        final Pig pig = AttackEntityEventGameTests.pig(helper, AttackEntityEventGameTests.TARGET);

        AttackEntityEventGameTests.attack(helper, player, pig, Set.of(pig));
        GameTestAssertions.assertValueEqual(helper, pig.getHealth(), pig.getMaxHealth(), "health after a cancelled attack");

        // The next attack must find the tracker stack as it was
        AttackEntityEventGameTests.attack(helper, player, pig, Set.of());
        GameTestAssertions.assertTrue(helper, pig.getHealth() < pig.getMaxHealth(), "The attack after a cancelled one did not hurt the pig");
        helper.succeed();
    }

    @GameTest(structure = AttackEntityEventGameTests.STRUCTURE)
    void cancelledSweepTargetKeepsMainAttack(final GameTestHelper helper) {
        AttackEntityEventGameTests.floor(helper);
        final ServerPlayer player = AttackEntityEventGameTests.player(helper, Items.IRON_SWORD);
        final Pig target = AttackEntityEventGameTests.pig(helper, AttackEntityEventGameTests.TARGET);
        final Pig spared = AttackEntityEventGameTests.pig(helper, AttackEntityEventGameTests.SWEPT_LEFT);
        final Pig swept = AttackEntityEventGameTests.pig(helper, AttackEntityEventGameTests.SWEPT_RIGHT);

        AttackEntityEventGameTests.attack(helper, player, target, Set.of(spared));
        GameTestAssertions.assertTrue(helper, target.getHealth() < target.getMaxHealth(), "The sword did not hurt its target");
        GameTestAssertions.assertValueEqual(helper, spared.getHealth(), spared.getMaxHealth(), "health of the sweep target whose attack was cancelled");
        GameTestAssertions.assertTrue(helper, swept.getHealth() < swept.getMaxHealth(), "The sweep did not hurt the other pig beside the target");
        helper.succeed();
    }

    /** A full-strength attack on {@code target}, with the attack on each of {@code cancelled} cancelled */
    private static void attack(final GameTestHelper helper, final ServerPlayer player, final Pig target, final Set<Pig> cancelled) {
        final EventListener<AttackEntityEvent.Pre> listener = event -> {
            if (cancelled.contains(event.entity())) {
                event.setCancelled(true);
            }
        };
        SpongeGameTests.listen(AttackEntityEvent.Pre.class, listener);
        try {
            ((LivingEntityAccessor_GameTest) player).gametest$attackStrengthTicker(100);
            player.setOnGround(true);
            player.attack(target);
        } catch (final RuntimeException e) {
            GameTestAssertions.assertTrue(helper, false, "The attack threw " + e);
        } finally {
            Sponge.eventManager().unregisterListeners(listener);
        }
    }

    private static void floor(final GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    private static ServerPlayer player(final GameTestHelper helper, final Item weapon) {
        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        final Vec3 pos = helper.absoluteVec(AttackEntityEventGameTests.PLAYER);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
        return player;
    }

    private static Pig pig(final GameTestHelper helper, final Vec3 relative) {
        final Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, relative);
        pig.setOnGround(true);
        return pig;
    }
}
