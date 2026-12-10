/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.proto.rategate;

import com.sportradar.livedata.sdk.common.rategate.RateGate;
import com.sportradar.livedata.sdk.common.rategate.SimpleRateGate;
import com.sportradar.livedata.sdk.common.timer.TimeProvider;
import com.sportradar.livedata.sdk.util.FakeTimeProvider;
import org.joda.time.DateTime;
import org.joda.time.Duration;
import org.joda.time.Period;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

class SimpleRateGateTest {

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void validatesNumberParameter() {
        Duration duration = Duration.standardDays(1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SimpleRateGate(-1, duration, executor, "name"));
    }

    @Test
    void validatesDurationParameter() {
        Duration duration = Duration.millis(-1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SimpleRateGate(1, duration, executor, "name"));
    }

    @Test
    void validatesRunAfterParameter() {
        Duration duration = Duration.millis(1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SimpleRateGate(1, duration, null, "name"));
    }

    @Test
    void canReturnFalseWhenWaitToProceedInvokedTooOften() throws InterruptedException {
        RateGate r = new SimpleRateGate(2, Duration.standardDays(1), executor, "name");

        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(Duration.millis(1))).isFalse();
    }

    @Test
    void canReturnFalseWhenWaitToProceedInvokedTooOftenUsingDifferentAmounts() throws InterruptedException {
        RateGate r = new SimpleRateGate(4, Duration.standardDays(1), executor, "name");

        assertThat(r.waitToProceed(2, Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(1, Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(1, Duration.millis(1))).isTrue();

        assertThat(r.waitToProceed(2, Duration.millis(1))).isFalse();
        assertThat(r.waitToProceed(1, Duration.millis(1))).isFalse();
    }

    @Test
    void canBlockWithWaitToProceed() throws InterruptedException {
        RateGate r = new SimpleRateGate(2, Duration.standardDays(1), executor, "name");

        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        DateTime before = DateTime.now();
        assertThat(r.waitToProceed(Duration.millis(100))).isFalse();
        DateTime after = DateTime.now();

        assertThat(new Period(before, after).toStandardDuration()).isGreaterThan(Duration.millis(50));
    }

    @Test
    void canBlockWithWaitToProceedUsingDifferentAmounts() throws InterruptedException {
        RateGate r = new SimpleRateGate(4, Duration.standardDays(1), executor, "name");
        assertThat(r.waitToProceed(1, Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(2, Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(1, Duration.millis(1))).isTrue();

        DateTime before = DateTime.now();
        assertThat(r.waitToProceed(Duration.millis(100))).isFalse();
        DateTime after = DateTime.now();

        assertThat(new Period(before, after).toStandardDuration()).isGreaterThan(Duration.millis(50));
    }


    @Test
    void reportsTrueAfterWaitToProceedExpiration() throws InterruptedException {
        final FakeTimeProvider fakeTime = new FakeTimeProvider(DateTime.now());
        final ExecutorTrace trace = new ExecutorTrace();
        final ScheduledExecutorService tracingExecutor = getScheduledExecutorService(trace);

        TimeProvider.setCurrent(fakeTime);

        RateGate r = new SimpleRateGate(2, Duration.standardDays(1), tracingExecutor, "name");

        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        trace.runLast();

        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        trace.runLast();
        assertThat(r.waitToProceed(Duration.millis(1))).isFalse();
        trace.runLast();

        assertAproxEqualDurations(trace, Duration.standardSeconds(5));
        fakeTime.moveForward(Duration.standardDays(2));

        trace.runLast();
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertEqualRunnables(trace);
        TimeProvider.resetToRealTime();
    }

    private ScheduledExecutorService getScheduledExecutorService(final ExecutorTrace trace) {
        final ScheduledExecutorService tracingExecutor = mock(ScheduledExecutorService.class);
        doAnswer(invocation -> {
            trace.getRunnableList().add(invocation.getArgument(0));
            trace.getDurationList().add(Duration.millis(invocation.<Long>getArgument(1)));
            return null;
        }).when(tracingExecutor).schedule(any(Runnable.class), anyLong(), eq(TimeUnit.MILLISECONDS));

        return tracingExecutor;
    }

    private void assertAproxEqualDurations(ExecutorTrace trace, Duration eps) {
        List<Duration> list = trace.getDurationList();

        for (int i = 0; i < list.size() - 1; ++i) {
            assertWithinBounds(list.get(i), list.get(i + 1), eps);
        }
    }

    private void assertEqualRunnables(ExecutorTrace trace) {
        List<Runnable> list = trace.getRunnableList();

        for (int i = 0; i < list.size() - 1; ++i) {
            assertThat(list.get(i)).isEqualTo(list.get(i + 1));
        }
    }

    private void assertWithinBounds(Duration first, Duration second, Duration eps) {
        assertThat(first).isGreaterThanOrEqualTo(second.withDurationAdded(eps, -1));
        assertThat(first).isLessThanOrEqualTo(second.withDurationAdded(eps, 1));
    }

    @Test
    void canUnblockWaitToProceedAfterExpiration() throws InterruptedException {
        final ExecutorTrace trace = new ExecutorTrace();
        final ScheduledExecutorService tracingExecutor = getScheduledExecutorService(trace);
        final FakeTimeProvider timeProvider = new FakeTimeProvider(DateTime.now());

        TimeProvider.setCurrent(timeProvider);

        RateGate r = new SimpleRateGate(2, Duration.standardDays(1), tracingExecutor, "name");

        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();

        new Thread(() -> {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                return;
            }

            timeProvider.moveForward(Duration.standardDays(2));
            trace.runLast();
        }).start();

        DateTime before = DateTime.now();
        assertThat(r.waitToProceed(Duration.millis(500))).isTrue();
        DateTime after = DateTime.now();

        assertThat(new Period(before, after).toStandardDuration()).isGreaterThan(Duration.millis(100));

        TimeProvider.resetToRealTime();
    }

    @Test
    void canReturnMeaningfulDataWithHowLongToWait() throws InterruptedException {
        RateGate r = new SimpleRateGate(2, Duration.standardDays(1), executor, "name");

        assertThat(r.howLongToWait()).isLessThan(Duration.millis(1));
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(r.howLongToWait()).isLessThan(Duration.millis(1));
        assertThat(r.waitToProceed(Duration.millis(1))).isTrue();

        assertWithinBounds(r.howLongToWait(), Duration.standardDays(1), Duration.standardMinutes(2));
    }
}
