/*
 * Copyright (C) 2018 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.test.mock;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.Context;
import android.content.IContentProvider;

/**
 * Adapter class that implements all abstract methods of ContentResolver
 * @hide
 */
class ContentResolverAdapter extends ContentResolver {
    /** @hide */
    public ContentResolverAdapter() {
        this(null);
    }

    /** @hide */
    public ContentResolverAdapter(Context context) {
        super(context);
    }

    /** @hide */
    @Override
    protected IContentProvider acquireProvider(Context context, String name) {
        throw new RuntimeException("Stub implementation. Shouldn't be called.");
    }

    /** @hide */
    @Override
    public boolean releaseProvider(IContentProvider provider) {
        throw new RuntimeException("Stub implementation. Shouldn't be called.");
    }

    /** @hide */
    @Override
    protected IContentProvider acquireUnstableProvider(Context c, String name) {
        throw new RuntimeException("Stub implementation. Shouldn't be called.");
    }

    /** @hide */
    @Override
    public boolean releaseUnstableProvider(IContentProvider icp) {
        throw new RuntimeException("Stub implementation. Shouldn't be called.");
    }

    /** @hide */
    @Override
    public void unstableProviderDied(IContentProvider icp) {
        throw new RuntimeException("Stub implementation. Shouldn't be called.");
    }
}
