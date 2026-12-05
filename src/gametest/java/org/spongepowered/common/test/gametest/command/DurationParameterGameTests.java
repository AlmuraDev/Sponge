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
import net.minecraft.gametest.framework.GameTestHelper;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.spongepowered.api.Sponge;
import org.spongepowered.api.command.Command;
import org.spongepowered.api.command.CommandResult;
import org.spongepowered.api.command.exception.CommandException;
import org.spongepowered.api.command.parameter.Parameter;
import org.spongepowered.api.event.Order;
import org.spongepowered.api.event.lifecycle.RegisterCommandEvent;
import org.spongepowered.common.launch.Launch;
import org.spongepowered.common.test.gametest.GameTest;
import org.spongepowered.common.test.gametest.GameTestAssertions;
import org.spongepowered.common.test.gametest.GameTestGroup;
import org.spongepowered.common.test.gametest.SpongeGameTests;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tests that the duration parameter takes a bare number as seconds. {@code "9999"} became {@code "PT9999"}, which
 * {@link Duration#parse} rejects, so commands such as {@code /weather sun 9999} failed with "Invalid duration!".
 * The ISO-like forms it took before must still parse the same way.
 */
@GameTestGroup("duration_parameter")
public final class DurationParameterGameTests {

    private static final String COMMAND = "spongefix-duration";
    private static final AtomicReference<@Nullable Duration> PARSED = new AtomicReference<>();

    public DurationParameterGameTests() {
        // Gametest classes are created before the server starts, which fires the event.
        SpongeGameTests.listen(new TypeToken<RegisterCommandEvent<Command.Parameterized>>() {}, Order.DEFAULT, event -> {
            // Built here, since the parameter registry only exists once the game has started
            final Parameter.Value<Duration> duration = Parameter.duration().key("duration").build();
            event.register(Launch.instance().commonPlugin(), Command.builder()
                .addParameter(duration)
                .executor(context -> {
                    DurationParameterGameTests.PARSED.set(context.requireOne(duration));
                    return CommandResult.success();
                })
                .build(), DurationParameterGameTests.COMMAND);
        });
    }

    @GameTest(maxTicks = 1)
    void bareNumberIsSeconds(final GameTestHelper helper) {
        DurationParameterGameTests.assertParsed(helper, "9999", Duration.ofSeconds(9999));
        helper.succeed();
    }

    @GameTest(maxTicks = 1)
    void zeroIsZeroSeconds(final GameTestHelper helper) {
        DurationParameterGameTests.assertParsed(helper, "0", Duration.ZERO);
        helper.succeed();
    }

    @GameTest(maxTicks = 1)
    void unitsStillParse(final GameTestHelper helper) {
        DurationParameterGameTests.assertParsed(helper, "90s", Duration.ofSeconds(90));
        DurationParameterGameTests.assertParsed(helper, "5m", Duration.ofMinutes(5));
        DurationParameterGameTests.assertParsed(helper, "2h30m", Duration.ofHours(2).plusMinutes(30));
        DurationParameterGameTests.assertParsed(helper, "1d", Duration.ofDays(1));
        helper.succeed();
    }

    @GameTest(maxTicks = 1)
    void textIsNotADuration(final GameTestHelper helper) {
        DurationParameterGameTests.PARSED.set(null);
        try {
            final CommandResult result = Sponge.server().commandManager().process(DurationParameterGameTests.COMMAND + " soon");
            GameTestAssertions.assertFalse(helper, result.isSuccess(), "'soon' was taken as a duration");
        } catch (final CommandException expected) {
            // Rejected, as it should be
        }
        GameTestAssertions.assertTrue(helper, DurationParameterGameTests.PARSED.get() == null, "'soon' was parsed as " + DurationParameterGameTests.PARSED.get());
        helper.succeed();
    }

    private static void assertParsed(final GameTestHelper helper, final String input, final Duration expected) {
        DurationParameterGameTests.PARSED.set(null);
        try {
            final CommandResult result = Sponge.server().commandManager().process(DurationParameterGameTests.COMMAND + " " + input);
            GameTestAssertions.assertTrue(helper, result.isSuccess(), "'" + input + "' was not accepted");
        } catch (final CommandException e) {
            GameTestAssertions.assertTrue(helper, false, "'" + input + "' was rejected: " + e.getMessage());
        }
        GameTestAssertions.assertValueEqual(helper, DurationParameterGameTests.PARSED.get(), expected, "duration parsed from '" + input + "'");
    }
}
