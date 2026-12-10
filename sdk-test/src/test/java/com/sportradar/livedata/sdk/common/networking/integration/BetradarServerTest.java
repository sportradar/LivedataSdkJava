/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common.networking.integration;

import com.sportradar.livedata.sdk.common.classes.SdkVersion;
import com.sportradar.livedata.sdk.common.networking.ConnectionMonitoringGateway;
import com.sportradar.livedata.sdk.common.networking.Gateway;
import com.sportradar.livedata.sdk.common.networking.ReconnectingGateway;
import com.sportradar.livedata.sdk.common.networking.TcpGateway;
import com.sportradar.livedata.sdk.common.rategate.NullRateGate;
import com.sportradar.livedata.sdk.common.rategate.RateLimiter;
import com.sportradar.livedata.sdk.common.settings.AuthSettings;
import com.sportradar.livedata.sdk.common.settings.LiveScoutSettings;
import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import com.sportradar.livedata.sdk.proto.LiveFeedProtocol;
import com.sportradar.livedata.sdk.proto.common.*;
import com.sportradar.livedata.sdk.proto.dto.IncomingMessage;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.proto.livescout.LiveScoutOutgoingMessageFactory;
import com.sportradar.livedata.sdk.proto.livescout.LiveScoutOutgoingMessageInspector;
import com.sportradar.livedata.sdk.proto.livescout.auth.CredentialsAuthMessageProvider;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.InOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Server test
 */
@Disabled
class BetradarServerTest {

    private static final Logger logger = LoggerFactory.getLogger(BetradarServerTest.class);

    private static final long TIMEOUT_MS = 25000;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    @SuppressWarnings("unchecked")
    private final ProtocolListener<IncomingMessage> protocolListener = mock(ProtocolListener.class);

    private Gateway gateway;
    MessageParser<IncomingMessage> clientMessageParser;
    MessageWriter<OutgoingMessage> clientMessageWriter;

    @BeforeEach
    public void setUp() throws IOException, JAXBException {
        JAXBContext jaxbContext = JAXBContext.newInstance(IncomingMessage.class, OutgoingMessage.class);
        JaxbBuilder jaxbBuilder = new JaxbFactory(jaxbContext);

        Gateway tcpGateway = new TcpGateway(executor, SSLSocketFactory.getDefault(), new InetSocketAddress("liveodds.betradar.com", 1981), 1024);

        ScheduledExecutorService executorService = Executors.newScheduledThreadPool(2);
        Timer reconnectTimer = new PeriodicTimer(executorService);
        Gateway reconnectingGateway = new ReconnectingGateway(tcpGateway, reconnectTimer, Duration.standardSeconds(5), Duration.standardSeconds(5));

        Timer monitoringTimer = new PeriodicTimer(executorService);
        gateway = new ConnectionMonitoringGateway(reconnectingGateway, monitoringTimer, Duration.standardSeconds(2), Duration.standardSeconds(10), false);

        clientMessageParser = new JaxbMessageParser<>(
                jaxbBuilder,
                new IncrementalMessageTokenizer(4 * 1024 * 1024));
        clientMessageWriter = new JaxbMessageWriter<>(jaxbBuilder);
    }

    @Test
    @Timeout(25)
    void protocolLogsInAndStops() {
        AuthSettings authSettings = new AuthSettings("1762", "DirKES7ew");
        LiveScoutSettings settings = LiveScoutSettings.builder(false)
                .authSettings(authSettings)
                .build();

        Protocol<IncomingMessage, OutgoingMessage> protocol = new LiveFeedProtocol(
                gateway,
                clientMessageParser,
                clientMessageWriter,
                new RateLimiter(new NullRateGate(), new NullRateGate(), new NullRateGate()),
                new LiveScoutOutgoingMessageInspector(),
                new CredentialsAuthMessageProvider(new LiveScoutOutgoingMessageFactory(new SdkVersion()), settings.getAuthSettings()));

        protocol.setListener(protocolListener);

        protocol.start();
        logger.debug("Waiting for protocol to enter 'logged_in' state");
        verify(protocolListener, timeout(TIMEOUT_MS)).onLoggedIn();

        logger.debug("Sending meta request to server");
        logger.debug("Waiting for protocol to enter 'data_received' state");
        verify(protocolListener, timeout(TIMEOUT_MS).times(2)).onMessageReceived(any(IncomingMessage.class));

        logger.debug("stopping the protocol");
        protocol.stop();

        logger.debug("Waiting for protocol to enter 'stopped' state");
        verify(protocolListener, timeout(2500)).onDisconnected();

        InOrder inOrder = inOrder(protocolListener);
        inOrder.verify(protocolListener).onLoggedIn();
        inOrder.verify(protocolListener, times(2)).onMessageReceived(any(IncomingMessage.class));
        inOrder.verify(protocolListener).onDisconnected();
    }
}
