package com.sportradar.livedata.sdk.common.networking.integration;

import com.sportradar.livedata.sdk.common.classes.DevHelper;
import com.sportradar.livedata.sdk.common.exceptions.SdkException;
import com.sportradar.livedata.sdk.common.networking.Gateway;
import com.sportradar.livedata.sdk.common.networking.GatewayListener;
import com.sportradar.livedata.sdk.common.networking.ReconnectingGateway;
import com.sportradar.livedata.sdk.common.networking.TcpGateway;
import com.sportradar.livedata.sdk.common.settings.LiveScoutSettings;
import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import com.sportradar.livedata.sdk.common.networking.ConnectionMonitoringGateway;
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
import java.util.concurrent.ScheduledExecutorService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * Integration tests for the {@link ConnectionMonitoringGateway} class
 */

@Disabled
class MonitoringGatewayIntegrationTest {

    private static final long TIMEOUT_MS = 3000;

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
        LiveScoutSettings serverSettings = LiveScoutSettings.builder(false).build();
        this.serverDriver = new FakeServer(new TcpServer(executor, 5055), messageParser, messageWriter, serverSettings);

        ScheduledExecutorService executorService = Executors.newScheduledThreadPool(2);
        Gateway actualGateway = new TcpGateway(executor, new DefaultSocketFactory(), new InetSocketAddress("localhost", 5055), 1024);
        Timer reconnectTimer = new PeriodicTimer(executorService);

        Gateway reconnectingGateway = new ReconnectingGateway(actualGateway, reconnectTimer, Duration.millis(300), Duration.millis(300));

        Timer monitorTimer = new PeriodicTimer(executorService);
        this.client = new ConnectionMonitoringGateway(reconnectingGateway, monitorTimer, Duration.millis(300), Duration.millis(500), false);
        this.client.setListener(clientListener);
    }

    @SuppressWarnings("unused") // not used but may be needed in future
    @Timeout(3)
    public void gatewayConnectsToTheServerWhenServerStarted() throws IOException, InterruptedException {
        serverDriver.scheduleStart(1500);
        client.connect();
        serverDriver.waitForServerToStart(2000);

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        client.disconnect(false);
        serverDriver.stop();
    }

    @Test
    @Timeout(3)
    void gatewayDetectWhenServerDropsTheConnection() throws IOException, InterruptedException {
        serverDriver.start();
        client.connect();

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();
        serverDriver.stop();
        verify(clientListener, timeout(TIMEOUT_MS)).onDisconnected(any());
        client.disconnect(false);
    }

    @Test
    @Timeout(3)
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
    @Timeout(3)
    void gatewayReceivesData() throws IOException, InterruptedException, SdkException {
        serverDriver.start();
        client.connect();
        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        serverDriver.sendMessage();
        verify(clientListener, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));

        client.disconnect(false);
        serverDriver.stop();
    }

    @Test
    @Timeout(3)
    void gatewayDisconnectsWhenAliveTimeoutElapses() throws IOException, InterruptedException {
        //This test fails when the debugger is attached because the gateway does not check alive messages
        if (DevHelper.isDebuggerAttached()) {
            return;
        }
        serverDriver.start();
        client.connect();
        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();

        //The client should automatically disconnect because it doesn't receive alive message
        verify(clientListener, timeout(TIMEOUT_MS)).onDisconnected(any());

        //The client should automatically connect because of the auto-reconnect functionality
        verify(clientListener, timeout(TIMEOUT_MS).times(2)).onConnected();

        client.disconnect(false);
        serverDriver.stop();

        InOrder inOrder = inOrder(clientListener);
        inOrder.verify(clientListener).onConnected();
        inOrder.verify(clientListener).onDisconnected(any());
        inOrder.verify(clientListener).onConnected();
    }

    @Test
    @Timeout(3)
    void gatewayDoesNotDisconnectIfReceivingAliveMessages() throws IOException, InterruptedException {
        serverDriver.start();
        client.connect();

        verify(clientListener, timeout(TIMEOUT_MS)).onConnected();
        serverDriver.startSendingAliveMessage();

        verify(clientListener, timeout(500)).onDataReceived(any(InputStream.class));
        serverDriver.stopSendingAliveMessage();

        client.disconnect(false);
        serverDriver.stop();
    }
}
