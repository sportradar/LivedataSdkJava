package com.sportradar.livedata.sdk.proto.livescout.auth;

import com.sportradar.livedata.sdk.common.settings.AuthSettings;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.proto.livescout.LiveScoutOutgoingMessageFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthMessageProviderTest {

    private LiveScoutOutgoingMessageFactory factory;
  private OutgoingMessage outgoingMessage;
    private AuthMessageProvider provider;

    @BeforeEach
    void setUp() {
        factory = mock(LiveScoutOutgoingMessageFactory.class);
      AuthSettings authSettings = mock(AuthSettings.class);
        outgoingMessage = mock(OutgoingMessage.class);

        // Test stub subclass
        provider = new AuthMessageProvider(factory, authSettings) {
            @Override
            public OutgoingMessage buildLoginRequest() {
                return null; // Not needed for this test
            }
        };
    }

    @Test
    void testBuildLogOutRequest() {
        when(factory.buildLogOutRequest()).thenReturn(outgoingMessage);

        OutgoingMessage result = provider.buildLogOutRequest();
        assertSame(outgoingMessage, result, "Expected the same OutgoingMessage from factory");
    }
}
