package com.sportradar.livedata.sdk.common.networking;

import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import com.sportradar.livedata.sdk.common.timer.TimerListener;
import org.joda.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class ReconnectingGatewayTest {

    private static final long TIMEOUT_MS = 5000;

    GatewayListener gatewayListenerMock = mock(GatewayListener.class);

    private ReconnectingGateway gateway;
    private FakeGateway fakeGateway;
    private ReconnectingGateway reconnectingGateway;
    private final Logger logger = LoggerFactory.getLogger(ReconnectingGatewayTest.class);

    @BeforeEach
    public void setUp() {
        fakeGateway = new FakeGateway();
      Timer reconnectTimer = new PeriodicTimer(Executors.newScheduledThreadPool(2));
      TimerListenerImpl timerListener = new TimerListenerImpl();
        reconnectTimer.setListener(timerListener);
      int initialReconnectInterval = 10;
      int reconnectInterval = 10;
      this.gateway = new ReconnectingGateway(
                fakeGateway,
          reconnectTimer,
                Duration.millis(initialReconnectInterval),
                Duration.millis(reconnectInterval));
        //this.gateway.setListener(gatewayListenerMock);

        this.reconnectingGateway = new ReconnectingGateway(
                fakeGateway,
            reconnectTimer,
                Duration.millis(initialReconnectInterval),
                Duration.millis(reconnectInterval));
        this.reconnectingGateway.setListener(gatewayListenerMock);
    }

    @AfterEach
    public void tearDown() {
    }

  @Test//(timeout = 500)
    void connectionDataIsSend() throws Exception {
        final int CONNECTION_REQUESTS = 1;
        FakeGatewayListenerImpl impl = new FakeGatewayListenerImpl(fakeGateway, CONNECTION_REQUESTS);
        this.fakeGateway.setFakeGatewayListener(impl);

        final byte[] data = {0x01, 0x02, 0x03, 0x04};

        gateway.connect();
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onConnected();
        assertThat(impl.getConnectionRequests()).isEqualTo(CONNECTION_REQUESTS);

        gateway.sendData(data);
        assertThat(impl.getConnectionRequests()).isEqualTo(CONNECTION_REQUESTS);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));
        assertThat(impl.getData()).isEqualTo(data);

        gateway.disconnect(true);
        assertThat(impl.getConnectionRequests()).isEqualTo(CONNECTION_REQUESTS);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onDisconnected(isNull());

        InOrder inOrder = inOrder(gatewayListenerMock);
        inOrder.verify(gatewayListenerMock).onConnected();
        inOrder.verify(gatewayListenerMock).onDataReceived(any(InputStream.class));
        inOrder.verify(gatewayListenerMock).onDisconnected(isNull());
    }

    @Test//(timeout = 500)
    void onDisconnectedWithExceptionParameter() throws Exception {
        FakeGatewayListenerImpl impl = new FakeGatewayListenerImpl(fakeGateway, 1);
        this.fakeGateway.setFakeGatewayListener(impl);

        gateway.connect();
        verify(gatewayListenerMock, timeout(TIMEOUT_MS).atLeastOnce()).onConnected();

        gateway.disconnect(true);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onDisconnected(isNull());

        InOrder inOrder = inOrder(gatewayListenerMock);
        inOrder.verify(gatewayListenerMock, atLeastOnce()).onConnected();
        inOrder.verify(gatewayListenerMock).onDisconnected(isNull());
    }

    @Test
    void onDataReceived() throws Exception {
        FakeGatewayListenerImpl impl = new FakeGatewayListenerImpl(fakeGateway, 1);
        this.fakeGateway.setFakeGatewayListener(impl);

        gateway.connect();
        verify(gatewayListenerMock, timeout(TIMEOUT_MS).atLeastOnce()).onConnected();

        gateway.sendData(new byte[0]);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onDataReceived(any(InputStream.class));

        gateway.disconnect(true);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS)).onDisconnected(isNull());

        InOrder inOrder = inOrder(gatewayListenerMock);
        inOrder.verify(gatewayListenerMock, atLeastOnce()).onConnected();
        inOrder.verify(gatewayListenerMock).onDataReceived(any(InputStream.class));
        inOrder.verify(gatewayListenerMock).onDisconnected(isNull());
    }

    @Test
    void testReconnectionAttempt() throws Exception {

        FakeGatewayListenerImpl impl = new FakeGatewayListenerImpl(fakeGateway, 5);
        this.fakeGateway.setFakeGatewayListener(impl);
        this.gateway.setListener(new GatewayListener() {

            /**
             * Invoked by the observed {@link Gateway} instance when it receives new data from the server.
             *
             * @param stream The {@link java.io.InputStream}  containing the received data.
             */
            @Override
            public void onDataReceived(InputStream stream) {

            }

            /**
             * Invoked by the observed {@link Gateway} instance when it establishes a connection to the server.
             */
            @Override
            public void onConnected() {

            }

            /**
             * Invoked by the observed {@link Gateway} instance when it's connection to the server is dropped.
             *
             * @param ex The {@link Exception} which caused the connection to be dropped, or a null reference if disconnect operation was requested.
             */
            @Override
            public void onDisconnected(Exception ex) {

            }
        });

        gateway.connect();
        verify(gatewayListenerMock, timeout(TIMEOUT_MS).atLeastOnce()).onConnected();

        assertThat(reconnectingGateway.isConnected()).isTrue();
        assertThat(fakeGateway.isConnected()).isTrue();
    }

    private class TimerListenerImpl implements TimerListener {

        /**
         * Invoked by the observed {@link Timer} implementation when the timer's interval elapses.
         */
        @Override
        public void onTick() {
            logger.debug("TimerListenerImpl.onTick");
        }
    }
}
