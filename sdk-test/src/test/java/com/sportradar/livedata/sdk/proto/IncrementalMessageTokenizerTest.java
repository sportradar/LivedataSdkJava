package com.sportradar.livedata.sdk.proto;

import ch.qos.logback.classic.Level;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.sportradar.livedata.sdk.common.classes.NullSdkLogger;
import com.sportradar.livedata.sdk.common.classes.SdkLoggerProvider;
import com.sportradar.livedata.sdk.common.interfaces.SdkLogger;
import com.sportradar.livedata.sdk.proto.common.IncrementalMessageTokenizer;
import com.sportradar.livedata.sdk.proto.common.MessageTokenizerListener;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class IncrementalMessageTokenizerTest {

    private SdkLogger sdkLogger;
    private final int bufferSize = 1000;
    private IncrementalMessageTokenizer incrementalMessageTokenizerCrLfCrLf;
    private InputStream inputStream;
    private MessageTokenizerListener messageTokenizerListener;

    @BeforeEach
    public void setUp() {
        sdkLogger = mock(SdkLogger.class);
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(SdkLogger.class).toInstance(sdkLogger);
            }
        });
        injector.getInstance(SdkLoggerProvider.class);
        incrementalMessageTokenizerCrLfCrLf = new IncrementalMessageTokenizer(bufferSize);
        messageTokenizerListener = mock(MessageTokenizerListener.class);
        incrementalMessageTokenizerCrLfCrLf.setListener(messageTokenizerListener);
    }

    @AfterAll
    public static void tearDownAfterAll() {
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(SdkLogger.class).toInstance(NullSdkLogger.INSTANCE);
            }
        });
        injector.getInstance(SdkLoggerProvider.class);
    }

    @Test
    void testEmptyMessage_Without_CRLF_CRLF() throws Exception {
        String message = "";
        inputStream = new ByteArrayInputStream(message.getBytes());
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);
        verifyNoInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void testEmptyTagValue_Without_CRLF_CRLF() throws Exception {
        String message = "<tag></tag>";
        inputStream = new ByteArrayInputStream(message.getBytes());
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);
        verifyNoInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void testEmptyBetradarTagValue_Without_CRLF_CRLF() throws Exception {
        String message = "<BetradarLiveOdds></BetradarLiveOdds>";
        inputStream = new ByteArrayInputStream(message.getBytes());
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);
        verifyNoInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void test_Junk_Beetween_Two_Messages() throws Exception {
        final String message = "<BetradarLiveOdds></BetradarLiveOdds>\r\n\r\nTHISISJUNK!09<BetradarLiveOdds></BetradarLiveOdds>\r\n\r\n";

        inputStream = new ByteArrayInputStream(message.getBytes());
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);

        verify(messageTokenizerListener, times(2)).onMessageReady(any(InputStream.class));
        verify(sdkLogger, times(2)).logTraffic(false, "<BetradarLiveOdds></BetradarLiveOdds>");
        verify(sdkLogger).logInvalidMessage(Level.WARN, "Discarded data before '<' character: 'THISISJUNK!09'. Source: " + message);
        verifyNoMoreInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void test_Too_Long_Message() throws Exception {
        final String message = new String(new char[bufferSize - 1]).replace('\0', 'X');

        inputStream = new ByteArrayInputStream(message.getBytes());
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);
        inputStream.reset();
        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);

        verify(sdkLogger).logInvalidMessage(Level.ERROR,
                String.format("Discarding message as is too long. Increase buffer size. Received msg: %s",
                        message + message));
        verifyNoMoreInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void testEmptyBetradarTagValue_With_CRLF_CRLF() throws Exception {
        final String message = "<BetradarLiveOdds></BetradarLiveOdds>\r\n\r\n";
        inputStream = new ByteArrayInputStream(message.getBytes());

        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);

        verify(messageTokenizerListener).onMessageReady(any(InputStream.class));
        verify(sdkLogger).logTraffic(false, message.replace("\r\n\r\n", ""));
        verifyNoMoreInteractions(messageTokenizerListener, sdkLogger);
    }

    @Test
    void testLoginOK_With_CRLF_CRLF() throws Exception {
        final String message = "<BetradarLiveOdds xmlns=\"http://www.betradar.com/BetradarLiveOdds\" serverversion=\"2012.5\" status=\"loginok\" timestamp=\"1389696329303\"/>\r\n\r\n";
        inputStream = new ByteArrayInputStream(message.getBytes());

        incrementalMessageTokenizerCrLfCrLf.processData(inputStream);

        verify(messageTokenizerListener).onMessageReady(any(InputStream.class));
        verify(sdkLogger).logTraffic(false, message.replace("\r\n\r\n", ""));
        verifyNoMoreInteractions(messageTokenizerListener, sdkLogger);
    }
}
