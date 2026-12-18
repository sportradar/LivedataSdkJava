package com.sportradar.livedata.sdk.proto.common;

import com.sportradar.livedata.sdk.common.classes.SdkVersion;
import com.sportradar.livedata.sdk.proto.dto.OutgoingMessage;
import com.sportradar.livedata.sdk.proto.dto.incoming.livescout.Login;
import com.sportradar.livedata.sdk.proto.livescout.LiveScoutOutgoingMessageFactory;
import jakarta.xml.bind.JAXBContext;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the LiveScout protocol JAXB binding used at feed connect (login marshal). Regression:
 * livedata-datamodel must use Jakarta bind annotations compatible with {@code jakarta.xml.bind} +
 * {@code jaxb-runtime}
 */
class LiveScoutProtocolJaxbBindingTest {

  private static final String INCOMING_PACKAGE =
      com.sportradar.livedata.sdk.proto.dto.incoming.livescout.ObjectFactory.class.getPackage()
          .getName();

  private static final String OUTGOING_PACKAGE =
      com.sportradar.livedata.sdk.proto.dto.outgoing.livescout.ObjectFactory.class.getPackage()
          .getName();

  @Test
  void loginRequestMarshalsWithOutgoingPackageJaxbContext() throws Exception {
    JAXBContext outgoingContext = JAXBContext.newInstance(OUTGOING_PACKAGE);
    JaxbMessageWriter<OutgoingMessage> writer =
        new JaxbMessageWriter<>(new JaxbFactory(outgoingContext));

    OutgoingMessage login = new LiveScoutOutgoingMessageFactory(new SdkVersion())
        .buildLoginRequest("sdk-test-user", "sdk-test-pass", null);

    byte[] payload = writer.write(login);
    String xml = new String(payload, StandardCharsets.UTF_8);

    assertThat(xml)
        .contains("<login")
        .contains("sdk-test-user");
  }

  @Test
  void loginResponseUnmarshalsWithIncomingPackageJaxbContext() throws Exception {
    JAXBContext incomingContext = JAXBContext.newInstance(INCOMING_PACKAGE);
    var unmarshaller = new JaxbFactory(incomingContext).buildUnmarshaller();

    byte[] message = "<login result=\"valid\"/>".getBytes(StandardCharsets.UTF_8);
    Object parsed = unmarshaller.unmarshal(new ByteArrayInputStream(message));

    assertThat(parsed).isInstanceOf(Login.class);
    assertThat(((Login) parsed).getResult()).isEqualTo("valid");
  }
}
