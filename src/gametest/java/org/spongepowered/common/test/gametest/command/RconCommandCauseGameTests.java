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
package org.spongepowered.common.test.gametest.command;

import io.leangen.geantyref.TypeToken;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.ServerInterface;
import net.minecraft.server.rcon.thread.RconClient;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.spongepowered.api.command.Command;
import org.spongepowered.api.command.CommandResult;
import org.spongepowered.api.event.Order;
import org.spongepowered.api.event.lifecycle.RegisterCommandEvent;
import org.spongepowered.api.network.RconConnection;
import org.spongepowered.common.launch.Launch;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.common.test.gametest.SpongeGameTests;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tests a command sent over RCON. Only the RCON client was in the command's cause, not the RCON source, so the
 * command's audience fell back to the server console and a plugin command's output went to the server log instead of
 * back to the RCON client.
 */
@GameTestGroup("rcon")
public final class RconCommandCauseGameTests {

    private static final String COMMAND = "spongefix-rcon";
    private static final String PASSWORD = "gametest";
    private static final String OUTPUT = "answered over rcon";
    private static final int AUTH = 3;
    private static final int EXEC_COMMAND = 2;
    private static final AtomicReference<@Nullable Audience> AUDIENCE = new AtomicReference<>();

    public RconCommandCauseGameTests() {
        // Gametest classes are created before the server starts, which fires the event
        SpongeGameTests.listen(new TypeToken<RegisterCommandEvent<Command.Parameterized>>() {}, Order.DEFAULT, event ->
            event.register(Launch.instance().commonPlugin(), Command.builder()
                .executor(context -> {
                    final Audience audience = context.cause().audience();
                    RconCommandCauseGameTests.AUDIENCE.set(audience);
                    audience.sendMessage(Component.text(RconCommandCauseGameTests.OUTPUT));
                    return CommandResult.success();
                })
                .build(), RconCommandCauseGameTests.COMMAND));
    }

    @GameTest(maxTicks = 200)
    void commandOutputGoesBackToRconClient(final GameTestHelper helper) throws IOException {
        RconCommandCauseGameTests.AUDIENCE.set(null);
        final Socket client;
        final Socket accepted;
        try (final ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort());
            accepted = listener.accept();
        }
        // Sponge's RconClient#run does not use the ServerInterface, only the running server
        final ServerInterface server = (ServerInterface) Proxy.newProxyInstance(ServerInterface.class.getClassLoader(),
            new Class<?>[] {ServerInterface.class}, (proxy, method, args) -> null);
        new RconClient(server, RconCommandCauseGameTests.PASSWORD, accepted).start();

        // The RCON client waits on the server thread, so the remote end talks from its own thread
        final AtomicReference<@Nullable String> response = new AtomicReference<>();
        final AtomicReference<@Nullable Exception> failure = new AtomicReference<>();
        final Thread remote = new Thread(() -> {
            try (client) {
                final OutputStream out = client.getOutputStream();
                final DataInputStream in = new DataInputStream(client.getInputStream());
                RconCommandCauseGameTests.send(out, 1, RconCommandCauseGameTests.AUTH, RconCommandCauseGameTests.PASSWORD);
                RconCommandCauseGameTests.receive(in);
                RconCommandCauseGameTests.send(out, 2, RconCommandCauseGameTests.EXEC_COMMAND, RconCommandCauseGameTests.COMMAND);
                response.set(RconCommandCauseGameTests.receive(in));
            } catch (final IOException e) {
                failure.set(e);
            }
        }, "RCON gametest client");
        remote.setDaemon(true);
        remote.start();

        helper.succeedWhen(() -> {
            helper.assertTrue(failure.get() == null, "The RCON client failed: " + failure.get());
            helper.assertTrue(response.get() != null, "The RCON client has had no answer yet");
            helper.assertTrue(RconCommandCauseGameTests.AUDIENCE.get() instanceof RconConnection,
                "The command's audience was " + RconCommandCauseGameTests.AUDIENCE.get() + " rather than the RCON connection");
            helper.assertTrue(response.get().contains(RconCommandCauseGameTests.OUTPUT),
                "The RCON client was answered '" + response.get() + "' rather than the command's output");
        });
    }

    /** Sends an RCON packet: little-endian length, request id and type, then the payload and two zero bytes */
    private static void send(final OutputStream out, final int id, final int type, final String payload) throws IOException {
        final byte[] body = payload.getBytes(StandardCharsets.UTF_8);
        final ByteBuffer packet = ByteBuffer.allocate(4 + 4 + 4 + body.length + 2).order(ByteOrder.LITTLE_ENDIAN);
        packet.putInt(4 + 4 + body.length + 2).putInt(id).putInt(type).put(body).put((byte) 0).put((byte) 0);
        out.write(packet.array());
        out.flush();
    }

    /** Reads one RCON packet and gives its payload */
    private static String receive(final DataInputStream in) throws IOException {
        final int length = Integer.reverseBytes(in.readInt());
        final byte[] rest = new byte[length];
        in.readFully(rest);
        // Request id and type, then the payload ending in two zero bytes
        return new String(rest, 8, Math.max(0, length - 10), StandardCharsets.UTF_8);
    }

}
