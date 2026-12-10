package com.sportradar.livedata.sdk.common.networking.integration;

import com.sportradar.livedata.sdk.common.exceptions.SdkException;
import com.sportradar.livedata.sdk.common.networking.Gateway;
import com.sportradar.livedata.sdk.common.networking.GatewayListener;
import com.sportradar.livedata.sdk.common.networking.TcpGateway;
import com.sportradar.livedata.sdk.common.settings.LiveScoutSettings;
import com.sportradar.livedata.sdk.proto.common.*;
import com.sportradar.livedata.sdk.proto.dto.IncomingMessage;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.util.FakeServer;
import com.sportradar.livedata.sdk.util.TcpServer;
import org.apache.commons.net.DefaultSocketFactory;
import org.junit.jupiter.api.*;
import org.mockito.InOrder;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * Contains end-to-end tests for the SDK
 */
@Disabled("Timing-sensitive end-to-end test binding fixed port 5055; run manually")
class TcpGatewayIntegrationTest {

    private static final long TIMEOUT_MS = 5000;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    private final GatewayListener clientListener = mock(GatewayListener.class);

    private FakeServer serverDriver;
    private Gateway client;

    @BeforeEach
    public void setUp() throws IOException, JAXBException {
        JAXBContext jaxbContext = JAXBContext.newInstance(OutgoingMessage.class, IncomingMessage.class);
        JaxbBuilder builder = new JaxbFactory(jaxbContext);

        MessageParser<OutgoingMessage> messageParser = new JaxbMessageParser<>(builder, null);
        MessageWriter<IncomingMessage> messageWriter = new JaxbMessageWriter<>(builder);

        LiveScoutSettings serverSettings = LiveScoutSettings.builder(false).build();
        serverDriver = new FakeServer(new TcpServer(executor, 5055), messageParser, messageWriter, serverSettings);
        client = new TcpGateway(executor, new DefaultSocketFactory(), new InetSocketAddress("localhost", 5055), 1024);
        client.setListener(clientListener);
    }

    @SuppressWarnings("all")
    @AfterEach
    public void tearDown() throws InterruptedException {
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.SECONDS);
    }

    @Test
    @Timeout(1)
    public void sdkStartsAndStopsConnection() throws InterruptedException, IOException {
        serverDriver.start();
        client.connect();

        verify(clientListener, timeout(400)).onConnected();
        serverDriver.hasClientConnected();

        client.disconnect(false);
        verify(clientListener, timeout(400)).onDisconnected(isNull());

        serverDriver.stop();

        InOrder inOrder = inOrder(clientListener);
        inOrder.verify(clientListener).onConnected();
        inOrder.verify(clientListener).onDisconnected(isNull());
    }

    @Test
    @Timeout(1)
    public void gatewayDetectsWhenServerDropsConnection() throws InterruptedException, IOException {
        serverDriver.start();
        client.connect();
        verify(clientListener, timeout(200)).onConnected();

        serverDriver.stop();
        verify(clientListener, timeout(200)).onDisconnected(any());

        InOrder inOrder = inOrder(clientListener);
        inOrder.verify(clientListener).onConnected();
        inOrder.verify(clientListener).onDisconnected(any());
    }

    @Test
    @Timeout(5)
    public void gatewayReceivesData() throws InterruptedException, IOException, SdkException {
        serverDriver.start();
        client.connect();

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();
        serverDriver.sendMessage();

        verify(clientListener, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));
        client.disconnect(false);
        serverDriver.stop();
    }
}
