package com.sportradar.livedata.sdk.proto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sportradar.livedata.sdk.common.networking.Gateway;
import com.sportradar.livedata.sdk.common.networking.GatewayListener;
import com.sportradar.livedata.sdk.common.rategate.RateGate;
import com.sportradar.livedata.sdk.common.rategate.RateLimiter;
import com.sportradar.livedata.sdk.proto.common.MessageParser;
import com.sportradar.livedata.sdk.proto.common.MessageParserListener;
import com.sportradar.livedata.sdk.proto.common.MessageWriter;
import com.sportradar.livedata.sdk.proto.common.OutgoingMessageInspector;
import com.sportradar.livedata.sdk.proto.common.ProtocolException;
import com.sportradar.livedata.sdk.proto.common.ProtocolListener;
import com.sportradar.livedata.sdk.proto.dto.IncomingMessage;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.proto.dto.incoming.livescout.Login;
import com.sportradar.livedata.sdk.proto.livescout.auth.AuthMessageProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LiveFeedProtocolTest {

  private static final long TIMEOUT_MS = 5000;

  private final Gateway gateway = mock(Gateway.class);
  @SuppressWarnings("unchecked")
  private final MessageParser<IncomingMessage> messageParser = mock(MessageParser.class);
  @SuppressWarnings("unchecked")
  private final MessageWriter<OutgoingMessage> messageWriter = mock(MessageWriter.class);
  @SuppressWarnings("unchecked")
  private final OutgoingMessageInspector<OutgoingMessage> inspector =
      mock(OutgoingMessageInspector.class);
  @SuppressWarnings("unchecked")
  private final ProtocolListener<IncomingMessage> listener = mock(ProtocolListener.class);
  private final AuthMessageProvider authMessageProvider = mock(AuthMessageProvider.class);
  private final RateGate loginLimiter = mock(RateGate.class);
  private final RateGate requestLimiter = mock(RateGate.class);
  private final RateGate matchRequestLimiter = mock(RateGate.class);
  private final OutgoingMessage message = mock(OutgoingMessage.class);

  private LiveFeedProtocol protocol;

  @BeforeEach
  void setUp() {
    when(messageWriter.getEncoding()).thenReturn(StandardCharsets.UTF_8.name());
    when(loginLimiter.howLongToWait()).thenReturn(Duration.ZERO);
    protocol = new LiveFeedProtocol(
        gateway,
        messageParser,
        messageWriter,
        new RateLimiter(loginLimiter, requestLimiter, matchRequestLimiter),
        inspector,
        authMessageProvider);
    protocol.setListener(listener);
  }

  @Test
  void shouldSendRawDataWithNewLineWhenSendingString() throws Exception {
    protocol.sendMessage("<request/>");

    verify(gateway).sendData("<request/>\n".getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void shouldThrowProtocolExceptionWhenSendingStringFails() throws Exception {
    doThrow(new IOException("send failure")).when(gateway).sendData(any(byte[].class));

    assertThatThrownBy(() -> protocol.sendMessage("<request/>"))
        .isInstanceOf(ProtocolException.class);
  }

  @Test
  void shouldThrowProtocolExceptionWhenSendingMessageFails() throws Exception {
    when(messageWriter.write(message)).thenReturn(new byte[] {0x01});
    doThrow(new IOException("send failure")).when(gateway).sendData(any(byte[].class));

    assertThatThrownBy(() -> protocol.sendMessage(message, true))
        .isInstanceOf(ProtocolException.class);
  }

  @Test
  void shouldSendLogoutWhenStopped() throws Exception {
    when(authMessageProvider.buildLogOutRequest()).thenReturn(message);
    when(messageWriter.write(message)).thenReturn(new byte[] {0x01});

    protocol.stop();

    verify(gateway).sendData(new byte[] {0x01});
  }

  @Test
  void shouldNotifyListenerWhenGatewayDisconnectsOnRequest() {
    gatewayListener().onDisconnected(null);

    verify(listener).onDisconnected();
  }

  @Test
  void shouldForwardNonLoginMessagesToListener() {
    final IncomingMessage incoming = mock(IncomingMessage.class);

    parserListener().onMessageReady(incoming);

    verify(listener).onMessageReceived(incoming);
  }

  private GatewayListener gatewayListener() {
    final ArgumentCaptor<GatewayListener> captor = ArgumentCaptor.forClass(GatewayListener.class);
    verify(gateway).setListener(captor.capture());
    return captor.getValue();
  }

  @SuppressWarnings("unchecked")
  private MessageParserListener<IncomingMessage> parserListener() {
    final ArgumentCaptor<MessageParserListener<IncomingMessage>> captor =
        ArgumentCaptor.forClass(MessageParserListener.class);
    verify(messageParser).setListener(captor.capture());
    return captor.getValue();
  }

  @Nested
  class NonBlockingRateLimiting {

    @BeforeEach
    void setUp() {
      when(inspector.isRateLimited(message)).thenReturn(true);
      when(inspector.getEventRequestRateLimitCount(message)).thenReturn(2);
      when(requestLimiter.howLongToWait()).thenReturn(Duration.ZERO);
      when(matchRequestLimiter.howLongToWait(2)).thenReturn(Duration.ZERO);
    }

    @Test
    void shouldNotSendWhenRequestLimiterRequiresWaiting() throws Exception {
      when(requestLimiter.howLongToWait()).thenReturn(Duration.millis(10));

      assertThat(protocol.sendMessage(message, false)).isFalse();
    }

    @Test
    void shouldNotSendWhenMatchRequestLimiterRequiresWaiting() throws Exception {
      when(matchRequestLimiter.howLongToWait(2)).thenReturn(Duration.millis(10));

      assertThat(protocol.sendMessage(message, false)).isFalse();
    }

    @Test
    void shouldSendWhenNoLimiterRequiresWaiting() throws Exception {
      when(messageWriter.write(message)).thenReturn(new byte[] {0x01});

      assertThat(protocol.sendMessage(message, false)).isTrue();
    }
  }

  @Nested
  class RateLimiting {

    @BeforeEach
    void setUp() throws Exception {
      when(inspector.isRateLimited(message)).thenReturn(true);
      when(inspector.getEventRequestRateLimitCount(message)).thenReturn(2);
      when(messageWriter.write(message)).thenReturn(new byte[] {0x01});
      when(requestLimiter.howLongToWait()).thenReturn(Duration.millis(10));
      when(matchRequestLimiter.howLongToWait(2)).thenReturn(Duration.millis(10));
    }

    @Test
    void shouldWaitForRequestLimiterWhenBlocking() throws Exception {
      protocol.sendMessage(message, true);

      verify(requestLimiter).waitToProceed();
    }

    @Test
    void shouldWaitForMatchRequestLimiterWhenBlocking() throws Exception {
      protocol.sendMessage(message, true);

      verify(matchRequestLimiter).waitToProceed(2);
    }

    @Test
    void shouldThrowProtocolExceptionAndRestoreInterruptFlagWhenLimiterIsInterrupted()
        throws Exception {
      doThrow(new InterruptedException()).when(requestLimiter).waitToProceed();

      assertThatThrownBy(() -> protocol.sendMessage(message, true))
          .isInstanceOf(ProtocolException.class);
      assertThat(Thread.interrupted()).isTrue();
    }
  }

  @Test
  void shouldDisconnectWhenLogoutRequestFails() throws Exception {
    when(authMessageProvider.buildLogOutRequest()).thenReturn(message);
    when(messageWriter.write(message)).thenThrow(new ProtocolException("write failure"));

    protocol.stop();

    verify(gateway).disconnect(false);
  }

  @Nested
  class OnGatewayConnected {

    @Test
    void shouldReconnectAfterLoginLimitWhenLimitExceeded() throws Exception {
      when(loginLimiter.howLongToWait()).thenReturn(Duration.standardSeconds(3));
      when(loginLimiter.waitToProceed(anyInt(), any(Duration.class)))
          .thenReturn(true);

      gatewayListener().onConnected();

      verify(gateway, timeout(TIMEOUT_MS)).connect();
    }

    @Test
    void shouldDisconnectWhenLoginLimitExceeded() {
      when(loginLimiter.howLongToWait()).thenReturn(Duration.standardSeconds(3));

      gatewayListener().onConnected();

      verify(gateway).disconnect(true);
    }

    @Test
    void shouldNotSendLoginWhenBuildingLoginRequestFails() throws Exception {
      when(authMessageProvider.buildLoginRequest()).thenReturn(message);
      when(messageWriter.write(message)).thenThrow(new ProtocolException("write failure"));

      gatewayListener().onConnected();

      verify(gateway, never()).sendData(any(byte[].class));
    }

    @Test
    void shouldReconnectAndRestoreInterruptFlagWhenInterruptedWhileWaitingForLoginLimiter()
        throws Exception {
      when(loginLimiter.howLongToWait()).thenReturn(Duration.standardSeconds(1));
      doThrow(new InterruptedException()).when(loginLimiter).waitToProceed();

      gatewayListener().onConnected();

      verify(gateway).connect();
      assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void shouldWaitForLoginLimiterWhenLoginIsDelayed() throws Exception {
      when(loginLimiter.howLongToWait()).thenReturn(Duration.standardSeconds(1));

      gatewayListener().onConnected();

      verify(loginLimiter).waitToProceed();
    }

    @Test
    void shouldSendLoginRequestWhenConnected() throws Exception {
      when(authMessageProvider.buildLoginRequest()).thenReturn(message);
      when(messageWriter.write(message)).thenReturn(new byte[] {0x01});

      gatewayListener().onConnected();

      verify(gateway).sendData(new byte[] {0x01});
    }
  }

  @Nested
  class OnLoginParsed {

    private final Login login = new Login();

    @Test
    void shouldNotifyLoggedInWhenLoginIsValid() {
      login.setResult("valid");

      parserListener().onMessageReady(login);

      verify(listener).onLoggedIn();
    }

    @Test
    void shouldNotNotifyLoggedInWhenLoginIsInvalid() {
      login.setResult("invalid");

      parserListener().onMessageReady(login);

      verify(listener, never()).onLoggedIn();
    }
  }
}
