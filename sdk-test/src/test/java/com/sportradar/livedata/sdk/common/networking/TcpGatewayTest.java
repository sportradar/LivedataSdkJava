/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common.networking;

import org.apache.commons.net.DefaultSocketFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import javax.net.SocketFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the {@link TcpGateway} class.
 */
class TcpGatewayTest {

    private static final long TIMEOUT_MS = 5000;
    private static final InetSocketAddress ENDPOINT = new InetSocketAddress("localhost", 5055);

    private TcpGateway gateway;

    @BeforeEach
    public void setUp() {
        gateway = new TcpGateway(Executors.newCachedThreadPool(), new DefaultSocketFactory(), ENDPOINT, 1024);
    }

    @Test
    void throwsExceptionWhenConnectionFails() {
        assertThatThrownBy(() -> gateway.connect()).isInstanceOf(IOException.class);
    }

    @Test
    void doesNotThrowIfDisconnectCallWhenNotConnected() {
        assertThatCode(() -> gateway.disconnect(false)).doesNotThrowAnyException();
    }

    @Test
    void throwsIfSendingWhenDisconnected() {
        assertThatThrownBy(() -> gateway.sendData(new byte[]{0x00, 0x01}))
                .isInstanceOf(IllegalStateException.class);
    }

    @Nested
    class ReadLoop {

        private final ExecutorService executor = Executors.newCachedThreadPool();
        private final SocketFactory socketFactory = mock(SocketFactory.class);
        private final Socket socket = mock(Socket.class);
        private final GatewayListener listener = mock(GatewayListener.class);
        private final TcpGateway tcpGateway = new TcpGateway(executor, socketFactory, ENDPOINT, 1024);

        @BeforeEach
        void setUp() throws IOException {
            when(socketFactory.createSocket(anyString(), anyInt())).thenReturn(socket);
            when(socket.isConnected()).thenReturn(true);
            tcpGateway.setListener(listener);
        }

        @AfterEach
        void tearDown() {
            executor.shutdownNow();
        }

        @Test
        void shouldDeliverReceivedDataWhenServerSendsData() throws IOException {
            when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[]{0x01, 0x02}));

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));
            assertThat(tcpGateway.getLastReceivedMsgTimestamp()).isPositive();
        }

        @Test
        void shouldReportErrorWhenServerClosesStream() throws IOException {
            when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[0]));

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(any(IOException.class));
        }

        @Test
        void shouldReportErrorWhenSocketReturnsNoInputStream() throws IOException {
            when(socket.getInputStream()).thenReturn(null);

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(any(IOException.class));
        }

        @Test
        void shouldKeepReadingWhenListenerFailsToHandleData() throws IOException {
            when(socket.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[]{0x01}));
            doThrow(new IllegalStateException("listener failure"))
                    .when(listener).onDataReceived(any(InputStream.class));

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(any(IOException.class));
        }

        @Test
        void shouldReportReadErrorWhenInputStreamFails() throws IOException {
            final IOException failure = new IOException("read failure");
            final InputStream stream = failingStream(failure);
            when(socket.getInputStream()).thenReturn(stream);

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(failure);
        }

        @Test
        void shouldReportUnexpectedErrorWhenReadingFails() throws IOException {
            final IllegalStateException failure = new IllegalStateException("unexpected");
            final InputStream stream = failingStream(failure);
            when(socket.getInputStream()).thenReturn(stream);

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(failure);
        }

        @Test
        void shouldReportNoErrorWhenSocketWasAlreadyClosed() throws IOException {
            final InputStream stream = failingStream(new NullPointerException());
            when(socket.getInputStream()).thenReturn(stream);

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(isNull());
        }

        @Test
        void shouldNotifyDisconnectWhenClosingSocketFails() throws IOException {
            when(socket.getInputStream()).thenReturn(null);
            doThrow(new IOException("close failure")).when(socket).close();

            tcpGateway.connect();

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(any(IOException.class));
        }

        @Test
        void shouldReportNoErrorWhenUserDisconnectsWhileReading() throws Exception {
            final CountDownLatch closed = new CountDownLatch(1);
            final InputStream blockingStream = mock(InputStream.class);
            when(blockingStream.read(any(byte[].class), anyInt(), anyInt())).thenAnswer(invocation -> {
                closed.await();
                throw new IOException("socket closed");
            });
            when(socket.getInputStream()).thenReturn(blockingStream);
            doAnswer(invocation -> {
                closed.countDown();
                return null;
            }).when(socket).close();

            tcpGateway.connect();
            verify(listener, timeout(TIMEOUT_MS)).onConnected();
            tcpGateway.disconnect(false);

            verify(listener, timeout(TIMEOUT_MS)).onDisconnected(isNull());
        }

        private InputStream failingStream(final Exception failure) throws IOException {
            final InputStream stream = mock(InputStream.class);
            when(stream.read(any(byte[].class), anyInt(), anyInt())).thenThrow(failure);
            return stream;
        }
    }

    @Nested
    class WithoutReadLoop {

        private final ExecutorService executor = mock(ExecutorService.class);
        private final SocketFactory socketFactory = mock(SocketFactory.class);
        private final Socket socket = mock(Socket.class);
        private final Future<?> readLoop = mock(Future.class);
        private final TcpGateway tcpGateway = new TcpGateway(executor, socketFactory, ENDPOINT, 1024);

        @BeforeEach
        void setUp() throws IOException {
            when(socketFactory.createSocket(anyString(), anyInt())).thenReturn(socket);
            doReturn(readLoop).when(executor).submit(any(Runnable.class));
            tcpGateway.connect();
        }

        @Test
        void shouldWriteDataToSocketWhenConnected() throws IOException {
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            when(socket.isConnected()).thenReturn(true);
            when(socket.getOutputStream()).thenReturn(output);

            tcpGateway.sendData(new byte[]{0x01, 0x02});

            assertThat(output.toByteArray()).containsExactly(0x01, 0x02);
        }

        @Test
        void shouldReturnRemoteAddressAsIdWhenConnected() {
            when(socket.getPort()).thenReturn(5055);

            assertThat(tcpGateway.getId()).isEqualTo("null:5055");
        }

        @Test
        void shouldReturnNoIdWhenDisconnected() {
            tcpGateway.disconnect(true);

            assertThat(tcpGateway.getId()).isNull();
        }
        @ParameterizedTest
        @MethodSource("com.sportradar.livedata.sdk.common.networking.TcpGatewayTest#readLoopFailures")
        void shouldCompleteDisconnectWhenReadLoopFailsToTerminate(final Exception failure)
                throws Exception {
            when(readLoop.get(anyLong(), any(TimeUnit.class))).thenThrow(failure);

            tcpGateway.disconnect(false);

            assertThat(tcpGateway.isConnected()).isFalse();
        }

        @Test
        void shouldCancelReadLoopWhenItTerminatesInTime() {
            tcpGateway.disconnect(false);

            verify(readLoop).cancel(true);
        }

        @Test
        void shouldRestoreInterruptFlagWhenInterruptedWhileWaitingForReadLoop() throws Exception {
            when(readLoop.get(anyLong(), any(TimeUnit.class))).thenThrow(new InterruptedException());

            tcpGateway.disconnect(false);

            assertThat(Thread.interrupted()).isTrue();
        }

        @Test
        void shouldNotWaitForReadLoopWhenAlreadyDone() throws Exception {
            when(readLoop.isDone()).thenReturn(true);

            tcpGateway.disconnect(true);

            verify(readLoop, never()).get(anyLong(), any(TimeUnit.class));
        }
    }

    static Stream<Arguments> readLoopFailures() {
        return Stream.of(
                Arguments.of(new TimeoutException()),
                Arguments.of(new ExecutionException(new IllegalStateException())),
                Arguments.of(new CancellationException()));
    }
}
