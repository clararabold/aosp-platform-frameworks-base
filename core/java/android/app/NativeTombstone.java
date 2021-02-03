/*
 * Copyright (C) 2021 The Android Open Source Project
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

package android.app;

import android.annotation.NonNull;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.Parcelable;

/**
 * A protobuf-encoded tombstone for a native process crash.
 */
public final class NativeTombstone implements Parcelable {
    private ParcelFileDescriptor mPfd;

    /** @hide */
    public NativeTombstone(@NonNull ParcelFileDescriptor pfd) {
        mPfd = pfd;
    }

    private NativeTombstone(@NonNull Parcel in) {
        mPfd = ParcelFileDescriptor.CREATOR.createFromParcel(in);
    }

    /**
     * ParcelFileDescriptor pointing to the tombstone.
     */
    public @NonNull ParcelFileDescriptor getParcelFileDescriptor() {
        return mPfd;
    }

    /**
     * @hide
     */
    public void setParcelFileDescriptor(final ParcelFileDescriptor pfd) {
        mPfd = pfd;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public String toString() {
        return "NativeTombstone(fd=" + mPfd.getFd() + ")";
    }

    @Override
    public boolean equals(Object other) {
        // ParcelFileDescriptors cannot point to the same file descriptor, and statting both fds to
        // check if they point to the same underlying file seems like overkill.
        return this == other;
    }

    @Override
    public int hashCode() {
        return mPfd.hashCode();
    }

    @Override
    public void writeToParcel(@NonNull Parcel dest, int flags) {
        mPfd.writeToParcel(dest, flags);
    }

    public @NonNull static final Creator<NativeTombstone> CREATOR =
            new Creator<NativeTombstone>() {
        @Override
        public NativeTombstone createFromParcel(Parcel in) {
            return new NativeTombstone(in);
        }

        @Override
        public NativeTombstone[] newArray(int size) {
            return new NativeTombstone[size];
        }
    };
}
