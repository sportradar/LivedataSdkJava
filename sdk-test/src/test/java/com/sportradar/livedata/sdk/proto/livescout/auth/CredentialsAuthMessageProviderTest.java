package com.sportradar.livedata.sdk.proto.livescout.auth;

import com.sportradar.livedata.sdk.common.settings.AuthSettings;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.proto.livescout.LiveScoutOutgoingMessageFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CredentialsAuthMessageProviderTest {

    private LiveScoutOutgoingMessageFactory factory;
    private AuthSettings authSettings;
    private OutgoingMessage outgoingMessage;
    private CredentialsAuthMessageProvider provider;

    @BeforeEach
    void setUp() {
        factory = mock(LiveScoutOutgoingMessageFactory.class);
        authSettings = mock(AuthSettings.class);
        outgoingMessage = mock(OutgoingMessage.class);

        provider = new CredentialsAuthMessageProvider(factory, authSettings);
    }

    @Test
    void testBuildLoginRequest() {
        // there should not be missing creds, it has to be checked by settings loader
        when(authSettings.getUsername()).thenReturn("testUser");
        when(authSettings.getPassword()).thenReturn("testPass");
        when(factory.buildLoginRequest("testUser", "testPass", null)).thenReturn(outgoingMessage);

        OutgoingMessage result = provider.buildLoginRequest();
        assertSame(outgoingMessage, result);
    }
}
