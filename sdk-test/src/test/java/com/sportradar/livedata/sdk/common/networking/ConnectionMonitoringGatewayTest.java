package com.sportradar.livedata.sdk.common.networking;

import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class ConnectionMonitoringGatewayTest {

    private static final long TIMEOUT_MS = 5000;
    GatewayListener gatewayListenerMock = null;
    private ConnectionMonitoringGateway gateway;
    private FakeGateway fakeGateway;
  private final Duration checkInterval = new Duration(10);
    private final Duration noActivityTimeout = new Duration(15);

    @BeforeEach
    void setUp() {
        gatewayListenerMock = mock(GatewayListener.class);
        this.fakeGateway = new FakeGateway();
      Timer timer = new PeriodicTimer(Executors.newScheduledThreadPool(1));
        this.gateway = new ConnectionMonitoringGateway(
                fakeGateway,
            timer,
                checkInterval,
                noActivityTimeout,
                false
        );
        this.gateway.setListener(gatewayListenerMock);
    }

  @Test
    @Timeout(5)
    void onDisconnectedWithExceptionParameter() throws Exception {
        FakeGatewayListenerImpl impl = new FakeGatewayListenerImpl(fakeGateway, 1);
        this.fakeGateway.setFakeGatewayListener(impl);

        assertThat(gateway.isConnected()).isFalse();
        assertThat(fakeGateway.isConnected()).isFalse();

        gateway.connect();
        assertThat(gateway.isConnected()).isTrue();
        assertThat(fakeGateway.isConnected()).isTrue();
        assertThat(impl.getConnectionRequests()).isEqualTo(1);
        assertThat(impl.getDisconnectedRequests()).isZero();
        verify(gatewayListenerMock, timeout(TIMEOUT_MS).atLeastOnce()).onConnected();

        gateway.disconnect(false);
        assertThat(impl.getConnectionRequests()).isGreaterThanOrEqualTo(1);
        assertThat(impl.getDisconnectedRequests()).isGreaterThanOrEqualTo(1);
        verify(gatewayListenerMock, timeout(TIMEOUT_MS).atLeastOnce()).onDisconnected(isNull());

        assertThat(fakeGateway.isConnected()).isFalse();
        assertThat(gateway.isConnected()).isFalse();
    }

}
