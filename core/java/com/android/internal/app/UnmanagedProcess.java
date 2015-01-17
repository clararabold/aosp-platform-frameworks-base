/*
 * Copyright (C) 2012 The Android Open Source Project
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

package com.android.internal.app;

public class UnmanagedProcess {

    public static void main(String[] args)  {
        try {
            android.app.ActivityManagerNative.getDefault().attachUnmanagedProcess(
                    new android.os.Binder());
        } catch (android.os.RemoteException e) {
        }
        if (args.length < 1 || args[0] == null) {
            android.util.Log.e("UnmanagedProcess", "No target class");
            return;
        }
        try {
            UnmanagedProcess app = (UnmanagedProcess)
                    ClassLoader.getSystemClassLoader().loadClass(args[0]).newInstance();
            String[] realArgs = new String[args.length - 1];
            System.arraycopy(args, 1, realArgs, 0, realArgs.length);
            app.mainImpl(realArgs);
        } catch (Exception e) {
            throw new RuntimeException(
                    "Unable to instantiate UnmanagedProcess with args="
                    + java.util.Arrays.toString(args) + " ex=" + e, e);
        }
    }

    public void mainImpl(String[] args) {
    }
}
