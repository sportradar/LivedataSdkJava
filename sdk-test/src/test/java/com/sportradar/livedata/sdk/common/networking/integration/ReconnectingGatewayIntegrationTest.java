package com.sportradar.livedata.sdk.common.networking.integration;

import com.sportradar.livedata.sdk.common.exceptions.SdkException;
import com.sportradar.livedata.sdk.common.networking.Gateway;
import com.sportradar.livedata.sdk.common.networking.GatewayListener;
import com.sportradar.livedata.sdk.common.networking.ReconnectingGateway;
import com.sportradar.livedata.sdk.common.networking.TcpGateway;
import com.sportradar.livedata.sdk.common.settings.AuthSettings;
import com.sportradar.livedata.sdk.common.settings.LiveScoutSettings;
import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import com.sportradar.livedata.sdk.proto.common.*;
import com.sportradar.livedata.sdk.proto.dto.IncomingMessage;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.util.FakeServer;
import com.sportradar.livedata.sdk.util.TcpServer;
import org.apache.commons.net.DefaultSocketFactory;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * Integration tests for the {@link ReconnectingGateway} class.
 */
@Disabled
class ReconnectingGatewayIntegrationTest {

    private static final long TIMEOUT_MS = 5000;

    private final GatewayListener clientListener = mock(GatewayListener.class);
    private final ExecutorService executor = Executors.newCachedThreadPool();


    private FakeServer serverDriver;
    private Gateway client;


    @BeforeEach
    public void setUp() throws IOException, JAXBException {
        JAXBContext jaxbContext = JAXBContext.newInstance(OutgoingMessage.class, IncomingMessage.class);
        JaxbBuilder JaxbBuilder = new JaxbFactory(jaxbContext);
        MessageParser<OutgoingMessage> messageParser = new JaxbMessageParser<>(JaxbBuilder, null);
        MessageWriter<IncomingMessage> messageWriter = new JaxbMessageWriter<>(JaxbBuilder);
        AuthSettings authSettings = new AuthSettings("1", "key");
        LiveScoutSettings serverSettings = LiveScoutSettings.builder(false)
                .authSettings(authSettings)
                .build();
        this.serverDriver = new FakeServer(new TcpServer(executor, 5055), messageParser, messageWriter, serverSettings);

        Gateway actualGateway = new TcpGateway(executor, new DefaultSocketFactory(), new InetSocketAddress("localhost", 5055), 1024);
        Timer reconnectTimer = new PeriodicTimer(Executors.newScheduledThreadPool(1));
        this.client = new ReconnectingGateway(actualGateway, reconnectTimer, Duration.millis(300), Duration.millis(300));
        this.client.setListener(clientListener);
    }

    @Test
    void gatewayConnectsToServerWhenServerIsStarted() throws IOException, InterruptedException {
        serverDriver.scheduleStart(1500);
        client.connect();
        serverDriver.waitForServerToStart(2000);

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        client.disconnect(false);
        serverDriver.stop();
    }

    @Test
    void gatewayDetectWhenServerDropsTheConnection() throws IOException, InterruptedException {
        serverDriver.start();
        client.connect();

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();
        serverDriver.stop();
        verify(clientListener, timeout(TIMEOUT_MS)).onDisconnected(any());
    }

    @Test
    @Timeout(5)//(value = 5000, unit = TimeUnit.MICROSECONDS)
    void gatewayReconnectsIfConnectionClosed() throws IOException, InterruptedException {
        serverDriver.start();
        client.connect();
        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        serverDriver.disconnectClient();
        verify(clientListener, timeout(TIMEOUT_MS).atLeastOnce()).onDisconnected(any());

        verify(clientListener, timeout(TIMEOUT_MS).times(2)).onConnected();
        client.disconnect(false);
        serverDriver.stop();

        InOrder inOrder = inOrder(clientListener);
        inOrder.verify(clientListener).onConnected();
        inOrder.verify(clientListener, atLeastOnce()).onDisconnected(any());
        inOrder.verify(clientListener).onConnected();
    }

    @Test
    void gatewayReceivesData() throws IOException, InterruptedException, SdkException {
        serverDriver.start();
        client.connect();
        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        serverDriver.sendMessage();
        verify(clientListener, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));

        client.disconnect(false);
        serverDriver.stop();
    }
}
