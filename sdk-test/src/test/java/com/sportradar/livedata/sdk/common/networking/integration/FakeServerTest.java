package com.sportradar.livedata.sdk.common.networking.integration;

import com.sportradar.livedata.sdk.util.NetworkServerListener;
import com.sportradar.livedata.sdk.util.TcpServer;
import org.junit.jupiter.api.*;
import org.mockito.InOrder;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@Disabled
class FakeServerTest {

    private final ExecutorService executor = Executors.newCachedThreadPool();

    private final NetworkServerListener listener = mock(NetworkServerListener.class);

    private TcpServer server;

    @BeforeEach
    void setUp() {
        server = new TcpServer(executor, 5051);
        server.setListener(listener);
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
    }

    @Test
    @Timeout(value = 500, unit = TimeUnit.MILLISECONDS)
    void serverNotifiesWhenStartedOrStopped() throws IOException {
        server.start();
        verify(listener, timeout(100)).onStarted();
        server.stop();
        verify(listener, timeout(100)).onStopped();

        InOrder inOrder = inOrder(listener);
        inOrder.verify(listener).onStarted();
        inOrder.verify(listener).onStopped();
    }
}
