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
package org.spongepowered.neoforge.mixin.core.core;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.HolderSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import org.spongepowered.neoforge.util.SynchronizedCallbackList;

import java.util.ArrayList;

@Mixin(HolderSet.Named.class)
public abstract class HolderSet_NamedMixin_Neo<T> {

    /**
     * NeoForge keeps a named holder set's invalidation callbacks in a plain ArrayList. 26.3 decodes registry elements in parallel, and
     * every composite holder set (e.g. a biome modifier's biomes) adds a callback to the shared tag sets it uses, so two elements using
     * the same tag at once corrupted the list (ArrayIndexOutOfBoundsException in addInvalidationListener, failing the registry load at
     * random). The list is created as a synchronized ArrayList (the expression's type) whose iteration, as in bind, runs over a snapshot.
     */
    @ModifyExpressionValue(method = "<init>", at = @At(value = "NEW", target = "java/util/ArrayList"))
    private ArrayList<Runnable> neo$threadSafeInvalidationCallbacks(final ArrayList<Runnable> original) {
        return new SynchronizedCallbackList<>();
    }
}
