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
package org.spongepowered.common.test.gametest.network;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.ServerStatusPacketListenerImpl;
import org.spongepowered.common.mixin.gametest.ConnectionAccessor_GameTest;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;

import java.io.IOException;

/**
 * Tests a server list ping whose connection fails, as when a client closes its multiplayer screen mid-ping. Vanilla
 * answered the failure with a disconnect packet, which the server list stage does not have, so each one logged
 * "Sending unknown packet 'clientbound/minecraft:disconnect'" with a stack trace. The connection must close without
 * sending anything.
 */
@GameTestGroup("server_list_ping")
public final class ServerListPingDisconnectGameTests {

    @GameTest(maxTicks = 1)
    void failedPingClosesWithoutDisconnectPacket(final GameTestHelper helper) throws Exception {
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        ((ConnectionAccessor_GameTest) connection).gametest$packetListener(
            new ServerStatusPacketListenerImpl(helper.getLevel().getServer().getStatus(), connection));

        final ChannelHandlerContext context = channel.pipeline().context(connection);
        connection.exceptionCaught(context, new IOException("Connection reset by peer"));

        final Object sent = channel.readOutbound();
        GameTestAssertions.assertTrue(helper, sent == null, "The failed ping was sent " + sent);
        GameTestAssertions.assertFalse(helper, channel.isOpen(), "The failed ping's connection was left open");
        helper.succeed();
    }
}
