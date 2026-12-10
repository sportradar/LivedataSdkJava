package com.sportradar.livedata.sdk.proto.common;

import com.sportradar.livedata.sdk.proto.dto.MessageBase;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import javax.xml.stream.XMLStreamReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JaxbMessageParserTest {

    private static final byte[] MESSAGE = "<match/>".getBytes(StandardCharsets.UTF_8);

    private final JaxbBuilder builder = mock(JaxbBuilder.class);
    private final Unmarshaller unmarshaller = mock(Unmarshaller.class);

    private JaxbMessageParser<MessageBase> parser;

    @BeforeEach
    void setUp() throws Exception {
        when(builder.getEncoding()).thenReturn(StandardCharsets.UTF_8.name());
        when(builder.buildUnmarshaller()).thenReturn(unmarshaller);
        when(unmarshaller.unmarshal(any(XMLStreamReader.class)))
                .thenThrow(new JAXBException("invalid"));
        parser = new JaxbMessageParser<>(builder, null);
    }

    @Test
    void shouldThrowProtocolExceptionWhenUnmarshallingByteArrayStreamFails() {
        final ByteArrayInputStream stream = new ByteArrayInputStream(MESSAGE);

        assertThatThrownBy(() -> parser.processData(stream))
                .isInstanceOf(ProtocolException.class)
                .hasCauseInstanceOf(JAXBException.class);
    }

    @Test
    void shouldThrowProtocolExceptionWhenUnmarshallingOtherStreamFails() {
        final BufferedInputStream stream = new BufferedInputStream(new ByteArrayInputStream(MESSAGE));

        assertThatThrownBy(() -> parser.processData(stream))
                .isInstanceOf(ProtocolException.class)
                .hasCauseInstanceOf(JAXBException.class);
    }
}
