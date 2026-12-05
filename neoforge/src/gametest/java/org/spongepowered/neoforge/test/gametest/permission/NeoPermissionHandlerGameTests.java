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
package org.spongepowered.neoforge.test.gametest.permission;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.handler.IPermissionHandler;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.spongepowered.api.service.permission.Subject;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tests that Sponge permission and option checks are answered by NeoForge's active permission handler, as a NeoForge
 * permission mod (LuckPerms) is the server's permission system. Without that, Sponge plugins' permissions could not be
 * managed there at all. The handler's answer wins over Sponge's operator fallback, and what it leaves unset still gets
 * Sponge's own answer.
 */
@GameTestGroup("neo_permissions")
public final class NeoPermissionHandlerGameTests {

    private static final Map<String, Object> VALUES = Map.of(
        "gametest.granted", Boolean.TRUE,
        "gametest.denied", Boolean.FALSE,
        "gametest.homes", "5");

    @GameTest(maxTicks = 1)
    void handlerGrantsAndDeniesPermissions(final GameTestHelper helper) throws ReflectiveOperationException {
        final Subject player = (Subject) helper.makeMockServerPlayerInLevel();
        // The game test server makes its players operators, so Sponge's own answer for an unset permission is a grant
        final boolean spongeAnswer = player.hasPermission("gametest.unset");
        NeoPermissionHandlerGameTests.withHandler(() -> {
            GameTestAssertions.assertTrue(helper, player.hasPermission("gametest.granted"), "The handler's granted permission was not granted");
            GameTestAssertions.assertFalse(helper, player.hasPermission("gametest.denied"), "The handler's denied permission was granted");
            GameTestAssertions.assertValueEqual(helper, player.hasPermission("gametest.unset"), spongeAnswer, "permission the handler left unset");
        });
        helper.succeed();
    }

    @GameTest(maxTicks = 1)
    void handlerAnswersOptions(final GameTestHelper helper) throws ReflectiveOperationException {
        final Subject player = (Subject) helper.makeMockServerPlayerInLevel();
        NeoPermissionHandlerGameTests.withHandler(() -> {
            GameTestAssertions.assertValueEqual(helper, player.option("gametest.homes"), Optional.of("5"), "option from the handler");
            GameTestAssertions.assertValueEqual(helper, player.option("gametest.unset"), Optional.empty(), "option the handler left unset");
        });
        helper.succeed();
    }

    /** Runs the checks with a permission handler that answers from {@link #VALUES}, then puts the server's handler back */
    private static void withHandler(final Runnable checks) throws ReflectiveOperationException {
        final IPermissionHandler handler = (IPermissionHandler) Proxy.newProxyInstance(IPermissionHandler.class.getClassLoader(),
            new Class<?>[] {IPermissionHandler.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getIdentifier" -> Identifier.fromNamespaceAndPath("sponge", "gametest");
                case "getRegisteredNodes" -> Set.of();
                case "getPermission", "getOfflinePermission" -> NeoPermissionHandlerGameTests.VALUES.get(((PermissionNode<?>) args[1]).getNodeName());
                case "toString" -> "gametest permission handler";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> null;
            });
        final Field active = PermissionAPI.class.getDeclaredField("activeHandler");
        active.setAccessible(true);
        final Object previous = active.get(null);
        active.set(null, handler);
        try {
            checks.run();
        } finally {
            active.set(null, previous);
        }
    }

}
