/*
 * Copyright (C) 2019 The Android Open Source Project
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

package android.net;

import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.util.Log;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.Executor;

/** @hide */
class TcpSocketKeepalive extends SocketKeepalive {

    private final Socket mSocket;

    TcpSocketKeepalive(IConnectivityManager service, Network network, Socket socket,
            Executor executor, Callback callback) {
        super(service, network, executor, callback);
        mSocket = socket;
    }

    /**
     * Starts keepalives. If this is a TCP socket, then:
     *
     * - The application must not write to or read from the socket after calling this method, until
     *   onDataReceived, onStopped, or onError are called.
     * - If the socket has data in the send or receive buffer, then this call will fail with
     *   ERROR_SOCKET_NOT_IDLE and must be retried.
     */
    @Override
    public void start(int intervalSec) {
        try {
            // dup() the FileDescriptor here otherwise the ParcelFileDescriptor() constructor
            // takes control and closes the user's FD when exiting the method.
            ParcelFileDescriptor pfd = ParcelFileDescriptor.dup(mSocket.getFileDescriptor$());
            mService.startTcpKeepalive(mNetwork, pfd, intervalSec, mMessenger,
                    new Binder());
        } catch (RemoteException e) {
            Log.e(TAG, "Error starting packet keepalive: ", e);
            stopLooper();
        } catch (IOException e) {
            Log.e(TAG, "Error starting packet keepalive: ", e);
            stopLooper();
        }
    }
}
