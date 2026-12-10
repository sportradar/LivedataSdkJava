package com.sportradar.livedata.sdk.common.timer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.joda.time.DateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

@SuppressWarnings("removal")
@ResourceLock("com.sportradar.livedata.sdk.common.timer.TimeProviderBase")
class TimeProviderBaseTest {

  private static final DateTime NOW = new DateTime(2026, 11, 30, 12, 0, 0, 0);

  private final TimeProviderBase provider = new TimeProviderBase() {
    @Override
    public DateTime getDateTime() {
      return NOW;
    }
  };

  @AfterEach
  void tearDown() {
    TimeProviderBase.resetToRealTime();
  }

  @Test
  void shouldReturnDateOfCurrentDateTimeWhenGetDateCalled() {
    assertThat(provider.getDate()).isEqualTo(NOW.toDate());
  }

  @Test
  void shouldAddMillisToCurrentDateWhenGetFutureDateCalled() {
    assertThat(provider.getFutureDate(1500L)).isEqualTo(new Date(NOW.getMillis() + 1500L));
  }

  @Test
  void shouldReturnCurrentDateTimeWhenGetCurrentTimeCalled() {
    assertThat(provider.getCurrentTime()).isEqualTo(NOW);
  }

  @Test
  void shouldReturnRealTimeProviderWhenGetCurrentCalledWithEmptyReference() throws Exception {
    clearCurrentReference();

    assertThat(TimeProviderBase.getCurrent()).isInstanceOf(RealTimeTimeProvider.class);
  }

  @Test
  void shouldReturnConfiguredProviderWhenSetCurrentCalled() {
    TimeProviderBase custom = provider;

    TimeProviderBase.setCurrent(custom);

    assertThat(TimeProviderBase.getCurrent()).isSameAs(custom);
  }

  @Test
  void shouldRejectNullProviderWhenSetCurrentCalled() {
    assertThatNullPointerException()
        .isThrownBy(() -> TimeProviderBase.setCurrent(null))
        .withMessage("The provider cannot be a null reference");
  }

  @Test
  void shouldResetToRealTimeProviderWhenResetToRealTimeCalled() {
    TimeProviderBase.setCurrent(provider);

    TimeProviderBase.resetToRealTime();

    assertThat(TimeProviderBase.getCurrent()).isInstanceOf(RealTimeTimeProvider.class);
  }

  @Test
  void shouldInitializeCurrentOnceWhenGetCurrentCalledConcurrentlyWithEmptyReference()
      throws Exception {
    clearCurrentReference();
    final int threadCount = 8;
    final CountDownLatch start = new CountDownLatch(1);
    final CountDownLatch done = new CountDownLatch(threadCount);
    final List<TimeProviderBase> results = new CopyOnWriteArrayList<>();
    final Thread[] threads = new Thread[threadCount];
    for (int i = 0; i < threadCount; i++) {
      threads[i] =
          new Thread(
              () -> {
                try {
                  start.await();
                  results.add(TimeProviderBase.getCurrent());
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                } finally {
                  done.countDown();
                }
              });
      threads[i].start();
    }
    start.countDown();
    assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
    for (final Thread thread : threads) {
      thread.join(10_000);
    }

    assertThat(results)
        .hasSize(threadCount)
        .allMatch(RealTimeTimeProvider.class::isInstance);
    assertThat(new HashSet<>(results)).hasSize(1);
  }

  private static void clearCurrentReference() throws Exception {
    final Field field = TimeProviderBase.class.getDeclaredField("CURRENT");
    field.setAccessible(true);
    @SuppressWarnings("unchecked")
    final AtomicReference<TimeProviderBase> current =
        (AtomicReference<TimeProviderBase>) field.get(null);
    current.set(null);
  }
}
