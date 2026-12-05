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
package org.spongepowered.neoforge.test.gametest.resource;

import net.minecraft.gametest.framework.GameTestHelper;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.resource.pack.Pack;
import org.spongepowered.common.launch.Launch;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.plugin.PluginContainer;

/**
 * Tests {@code PackRepository#pack(PluginContainer)} on SpongeNeo, which had no implementation, so calling it threw
 * {@link AbstractMethodError}. It must give a plugin's pack under the id SpongeVanilla uses.
 */
@GameTestGroup("plugin_pack")
public final class PluginPackGameTests {

    @GameTest(maxTicks = 1)
    void pluginHasItsPack(final GameTestHelper helper) {
        final PluginContainer plugin = Launch.instance().platformPlugin();
        final Pack pack;
        try {
            pack = Sponge.server().packRepository().pack(plugin);
        } catch (final AbstractMethodError e) {
            GameTestAssertions.assertTrue(helper, false, "PackRepository#pack(PluginContainer) is not implemented");
            return;
        }
        GameTestAssertions.assertValueEqual(helper, pack.id(), "plugin-" + plugin.metadata().id(), "id of the plugin's pack");
        GameTestAssertions.assertTrue(helper, Sponge.server().packRepository().pack(plugin) == pack, "Asking again built another pack");
        helper.succeed();
    }
}
