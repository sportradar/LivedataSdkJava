package com.sportradar.livedata.sdk.feed.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sportradar.livedata.sdk.common.classes.jmx.SimpleJMX;
import com.sportradar.livedata.sdk.common.interfaces.Version;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock("default-uncaught-exception-handler")
class SdkTest {

  private final SimpleJMX jmxManager = mock(SimpleJMX.class);
  private final Version version = mock(Version.class);

  private Thread.UncaughtExceptionHandler originalHandler;

  @BeforeEach
  void setUp() {
    originalHandler = Thread.getDefaultUncaughtExceptionHandler();
  }

  @AfterEach
  void tearDown() {
    Thread.setDefaultUncaughtExceptionHandler(originalHandler);
  }

  @Test
  void shouldStartJmxWhenConstructed() {
    try (Sdk ignored = new Sdk(null, jmxManager, version)) {
      verify(jmxManager).start();
    }
  }

  @Test
  void shouldReturnVersionFromVersionProvider() {
    when(version.getVersion()).thenReturn("2.0.23");

    try (Sdk sdk = new Sdk(null, jmxManager, version)) {
      assertThat(sdk.getVersion()).isEqualTo("2.0.23");
    }
  }

  @Test
  void shouldNotStopJmxWhenClosedBeforeInitialization() {
    final Sdk sdk = new Sdk(null, jmxManager, version);

    sdk.close();

    verify(jmxManager, never()).stop();
  }

  @Test
  void shouldDelegateUncaughtExceptionsToPreviousHandler() {
    final Thread.UncaughtExceptionHandler previous = mock(Thread.UncaughtExceptionHandler.class);
    final RuntimeException failure = new IllegalStateException("uncaught");
    Thread.setDefaultUncaughtExceptionHandler(previous);

    try (Sdk ignored = new Sdk(null, jmxManager, version)) {
      Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), failure);
    }

    verify(previous).uncaughtException(Thread.currentThread(), failure);
  }

  @Test
  void shouldHandleUncaughtExceptionsWhenNoPreviousHandler() {
    Thread.setDefaultUncaughtExceptionHandler(null);

    try (Sdk ignored = new Sdk(null, jmxManager, version)) {
      final Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();

      assertThatCode(() -> handler.uncaughtException(Thread.currentThread(), new IllegalStateException()))
          .doesNotThrowAnyException();
    }
  }

  @Nested
  class Lifecycle {

    @TempDir
    Path logDir;

    @Test
    void shouldRestorePreviousUncaughtExceptionHandlerWhenClosed() throws Exception {
      final Thread.UncaughtExceptionHandler previous = mock(Thread.UncaughtExceptionHandler.class);
      Thread.setDefaultUncaughtExceptionHandler(previous);
      Sdk.init(properties());

      Sdk.getInstance().close();

      assertThat(Thread.getDefaultUncaughtExceptionHandler()).isSameAs(previous);
    }

    @Test
    void shouldPreserveInterruptFlagWhenInterruptedWhileClosing() throws Exception {
      Sdk.init(properties());
      final Sdk sdk = Sdk.getInstance();
      Thread.currentThread().interrupt();

      sdk.close();

      assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void shouldRejectInitializationWhenAlreadyInitialized() throws Exception {
      final Properties properties = properties();
      Sdk.init(properties);

      try (Sdk ignored = Sdk.getInstance()) {
        assertThatThrownBy(() -> Sdk.init(properties)).isInstanceOf(IllegalStateException.class);
      }
    }

    private Properties properties() {
      final Properties properties = new Properties();
      properties.setProperty("sdk.livescout.username", "user");
      properties.setProperty("sdk.livescout.password", "secret");
      properties.setProperty("sdk.livescout.logger.log_path", logDir.toString());
      return properties;
    }
  }
}
