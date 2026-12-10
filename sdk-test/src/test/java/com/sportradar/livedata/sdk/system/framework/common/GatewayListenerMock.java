package com.sportradar.livedata.sdk.system.framework.common;

import com.sportradar.livedata.sdk.common.networking.FakeGatewayListener;

import static org.assertj.core.api.Assertions.assertThatCode;

public class GatewayListenerMock implements FakeGatewayListener {

    private final SystemTestMessageParser messageParser;

    public GatewayListenerMock(SystemTestMessageParser messageParser) {
        this.messageParser = messageParser;
    }

    @Override
    public void onConnectedRequested() {
        // Connection requests need no handling; only sent data is parsed.
    }

    @Override
    public void onDisconnectedRequested() {
        // Disconnection requests need no handling; only sent data is parsed.
    }

    @Override
    public void onSendDataRequested(byte[] data) {
        assertThatCode(() -> messageParser.parseData(data))
                .as("parseData throw an exception")
                .doesNotThrowAnyException();
    }
}
