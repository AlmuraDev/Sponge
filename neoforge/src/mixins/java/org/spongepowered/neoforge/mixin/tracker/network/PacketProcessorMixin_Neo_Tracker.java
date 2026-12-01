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
package org.spongepowered.neoforge.mixin.tracker.network;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.PacketProcessor;
import net.neoforged.neoforge.network.handling.QueuedPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.common.event.tracking.PhaseTracker;
import org.spongepowered.common.event.tracking.phase.plugin.BasicPluginContext;
import org.spongepowered.common.event.tracking.phase.plugin.PluginPhase;
import org.spongepowered.common.launch.Launch;

@Mixin(PacketProcessor.class)
public abstract class PacketProcessorMixin_Neo_Tracker {

    /**
     * NeoForge queues the main thread work of mod payloads (IPayloadContext#enqueueWork) as a CustomPayload entry next to
     * the packets. Packets get their packet phase when they are handled, but these entries ran outside any phase, so a mod
     * handler that changed blocks or updated neighbors failed with "Should be within a PhaseState to record a transaction".
     * They now run in the same phase as other scheduled main thread tasks.
     */
    @WrapOperation(method = "processQueuedPackets", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/network/handling/QueuedPacket;handle()V"))
    private void neoTracker$runPayloadTaskInPhase(final QueuedPacket entry, final Operation<Void> original) {
        final PhaseTracker tracker = PhaseTracker.getInstance();
        if (!(entry instanceof QueuedPacket.CustomPayload) || !tracker.onSidedThread()) {
            original.call(entry);
            return;
        }
        try (final BasicPluginContext context = PluginPhase.State.SCHEDULED_TASK.createPhaseContext(tracker)
                .source(entry)
                .container(Launch.instance().minecraftPlugin())) {
            context.buildAndSwitch();
            original.call(entry);
        }
    }
}
