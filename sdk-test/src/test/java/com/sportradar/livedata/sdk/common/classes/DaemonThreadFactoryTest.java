package com.sportradar.livedata.sdk.common.classes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class DaemonThreadFactoryTest {

  private final DaemonThreadFactory factory = new DaemonThreadFactory("sdk");

  @Test
  void shouldCreateDaemonThreadWhenCreatorIsNotDaemon() throws Exception {
    final Thread thread = newThreadFrom(creator -> creator.setDaemon(false));

    assertThat(thread.isDaemon()).isTrue();
  }

  @Test
  void shouldCreateDaemonThreadWhenCreatorIsDaemon() throws Exception {
    final Thread thread = newThreadFrom(creator -> creator.setDaemon(true));

    assertThat(thread.isDaemon()).isTrue();
  }

  @Test
  void shouldUseNormalPriorityWhenCreatorHasNormalPriority() throws Exception {
    final Thread thread = newThreadFrom(creator -> creator.setPriority(Thread.NORM_PRIORITY));

    assertThat(thread.getPriority()).isEqualTo(Thread.NORM_PRIORITY);
  }

  @Test
  void shouldUseNormalPriorityWhenCreatorHasLowPriority() throws Exception {
    final Thread thread = newThreadFrom(creator -> creator.setPriority(Thread.MIN_PRIORITY));

    assertThat(thread.getPriority()).isEqualTo(Thread.NORM_PRIORITY);
  }

  @Test
  void shouldPrefixThreadNameWhenPrefixGiven() {
    assertThat(factory.newThread(() -> { }).getName()).matches("sdk-pool-\\d+-thread-1");
  }

  @ParameterizedTest
  @NullAndEmptySource
  void shouldOmitPrefixWhenPrefixMissing(final String prefix) {
    final Thread thread = new DaemonThreadFactory(prefix).newThread(() -> { });

    assertThat(thread.getName()).matches("pool-\\d+-thread-1");
  }

  @Test
  void shouldNumberThreadsSequentiallyWhenCreatingMultipleThreads() {
    factory.newThread(() -> { });

    assertThat(factory.newThread(() -> { }).getName()).endsWith("-thread-2");
  }

  private Thread newThreadFrom(final Consumer<Thread> creatorSetup)
      throws ExecutionException, InterruptedException, TimeoutException {
    final CompletableFuture<Thread> created = new CompletableFuture<>();
    final Thread creator = new Thread(() -> created.complete(factory.newThread(() -> { })));
    creatorSetup.accept(creator);
    creator.start();
    return created.get(5, TimeUnit.SECONDS);
  }
}
