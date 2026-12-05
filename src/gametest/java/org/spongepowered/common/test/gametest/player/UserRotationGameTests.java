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

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.common.entity.player.SpongeUserData;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.math.vector.Vector3d;

import java.io.IOException;
import java.util.UUID;

/**
 * Tests reading an offline player's facing. Players save their Rotation as [yaw, pitch], but Sponge's user data read it
 * as three floats (armor stand poses), so every saved player failed with "Input is not a list of 3 elements" and lost
 * their facing.
 */
@GameTestGroup("user_rotation")
public final class UserRotationGameTests {

    private static final float YAW = 90;
    private static final float PITCH = 30;

    @GameTest(maxTicks = 1)
    void savedPlayerRotationIsRead(final GameTestHelper helper) throws IOException {
        final SpongeUserData user = SpongeUserData.create(new GameProfile(UUID.randomUUID(), "rotation-test"));
        final CompoundTag saved = new CompoundTag();
        // As Entity saves it
        saved.store("Rotation", Vec2.CODEC, new Vec2(UserRotationGameTests.YAW, UserRotationGameTests.PITCH));
        user.readCompound(saved);

        GameTestAssertions.assertValueEqual(helper, user.rotation(), new Vector3d(UserRotationGameTests.PITCH, UserRotationGameTests.YAW, 0),
            "rotation read from a saved player");
        helper.succeed();
    }
}
