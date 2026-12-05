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
package org.spongepowered.common.test.gametest.advancement;

import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.gametest.framework.GameTestHelper;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.util.List;

/**
 * Tests advancement progress that Sponge did not set up, as a SpongeNeo client builds it from a server's packets. The
 * client has no server, so Sponge's hooks took it for server progress and asked for its advancement, which it does not
 * know: joining a server crashed with "The advancement is not yet initialized". Such progress keeps vanilla behaviour.
 */
@GameTestGroup("advancement_progress")
public final class ClientAdvancementProgressGameTests {

    private static final String CRITERION = "gametest";

    @GameTest(maxTicks = 1)
    void progressWithoutAdvancementKeepsVanillaBehaviour(final GameTestHelper helper) {
        final AdvancementProgress progress = new AdvancementProgress();
        try {
            progress.update(AdvancementRequirements.allOf(List.of(ClientAdvancementProgressGameTests.CRITERION)));
            GameTestAssertions.assertFalse(helper, progress.isDone(), "The progress was done before its criterion was granted");
            GameTestAssertions.assertTrue(helper, progress.grantProgress(ClientAdvancementProgressGameTests.CRITERION), "The criterion was not granted");
            GameTestAssertions.assertTrue(helper, progress.isDone(), "The progress was not done once its only criterion was granted");
            GameTestAssertions.assertTrue(helper, progress.revokeProgress(ClientAdvancementProgressGameTests.CRITERION), "The criterion was not revoked");
            GameTestAssertions.assertFalse(helper, progress.isDone(), "The progress was still done once its criterion was revoked");
        } catch (final RuntimeException e) {
            GameTestAssertions.assertTrue(helper, false, "Progress without a Sponge advancement threw " + e);
        }
        helper.succeed();
    }
}
