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
package org.spongepowered.neoforge.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * An ArrayList that can be added to from several threads at once: changes are synchronized and iteration runs over a snapshot, so a
 * callback added while the list is being run is neither lost nor a ConcurrentModificationException. Used for HolderSet.Named's
 * invalidation callbacks, which 26.3's parallel registry loading adds from several threads (it must stay an ArrayList, the field's
 * creation is what the mixin replaces).
 */
public final class SynchronizedCallbackList<E> extends ArrayList<E> {

    private static final long serialVersionUID = 1L;

    @Override
    public synchronized boolean add(final E element) {
        return super.add(element);
    }

    @Override
    public synchronized void add(final int index, final E element) {
        super.add(index, element);
    }

    @Override
    public synchronized boolean addAll(final Collection<? extends E> elements) {
        return super.addAll(elements);
    }

    @Override
    public synchronized boolean remove(final Object element) {
        return super.remove(element);
    }

    @Override
    public synchronized E remove(final int index) {
        return super.remove(index);
    }

    @Override
    public synchronized void clear() {
        super.clear();
    }

    @Override
    public synchronized int size() {
        return super.size();
    }

    @Override
    public synchronized E get(final int index) {
        return super.get(index);
    }

    private synchronized List<E> snapshot() {
        return new ArrayList<>(this);
    }

    @Override
    public Iterator<E> iterator() {
        return this.snapshot().iterator();
    }

    @Override
    public void forEach(final Consumer<? super E> action) {
        this.snapshot().forEach(action);
    }
}
