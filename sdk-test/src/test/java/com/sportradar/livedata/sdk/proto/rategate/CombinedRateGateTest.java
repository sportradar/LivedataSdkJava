/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.proto.rategate;

import com.sportradar.livedata.sdk.common.rategate.CombinedRateGate;
import com.sportradar.livedata.sdk.common.rategate.RateGate;
import com.sportradar.livedata.sdk.common.rategate.RateGateListener;
import com.sportradar.livedata.sdk.common.rategate.SimpleRateGate;
import org.joda.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CombinedRateGateTest {

    private static final Duration WAIT = Duration.millis(1);

    @Test
    void honoursAndBehaviourForWaitToProceed() throws InterruptedException {
        RateGate combined = new CombinedRateGate(
                new SimpleRateGate(2, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test"),
                new SimpleRateGate(3, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test")
        );

        assertThat(combined.waitToProceed(1, Duration.millis(1))).isTrue();
        assertThat(combined.waitToProceed(1, Duration.millis(1))).isTrue();
        assertThat(combined.waitToProceed(1, Duration.millis(1))).isFalse();
    }

    @Test
    void returnsMaxForHowLongToWait() throws InterruptedException {
        RateGate combined = new CombinedRateGate(
                new SimpleRateGate(2, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test"),
                new SimpleRateGate(3, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test")
        );

        assertThat(combined.howLongToWait()).isEqualTo(Duration.ZERO);
        assertThat(combined.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(combined.howLongToWait()).isEqualTo(Duration.ZERO);
        assertThat(combined.waitToProceed(Duration.millis(1))).isTrue();
        assertThat(combined.howLongToWait()).isNotEqualTo(Duration.ZERO);
    }

    @Test
    void oneUsedUpAffectsCombo() throws InterruptedException {
        RateGate one = new SimpleRateGate(1, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test");

        RateGate combined = new CombinedRateGate(
                new SimpleRateGate(100, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test"),
                one);

        assertThat(one.waitToProceed(1, Duration.millis(1))).isTrue();
        assertThat(combined.waitToProceed(1, Duration.millis(1))).isFalse();
    }

    @Test
    void shouldConsumeAllGatesWhenBlockingWaitToProceedCalled() throws InterruptedException {
        final RateGate first = new SimpleRateGate(
                1, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test");
        final RateGate second = new SimpleRateGate(
                2, Duration.standardDays(1), Executors.newSingleThreadScheduledExecutor(), "test");
        final RateGate combined = new CombinedRateGate(first, second);

        combined.waitToProceed(1);

        assertThat(first.howLongToWait()).isGreaterThan(Duration.ZERO);
    }

    @Nested
    class InvalidAmount {

        private final RateGate combined = new CombinedRateGate(mock(RateGate.class), mock(RateGate.class));

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void shouldRejectBlockingWaitWhenAmountIsNotPositive(final int amount) {
            assertThatThrownBy(() -> combined.waitToProceed(amount))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void shouldRejectTimedWaitWhenAmountIsNotPositive(final int amount) {
            assertThatThrownBy(() -> combined.waitToProceed(amount, WAIT))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Interruption {

        private final RateGate interrupted = mock(RateGate.class);
        private final RateGate combined = new CombinedRateGate(interrupted, mock(RateGate.class));

        @Test
        void shouldThrowInterruptedExceptionWhenBlockingWaitIsInterrupted() throws InterruptedException {
            doThrow(new InterruptedException()).when(interrupted).waitToProceed(1);

            assertThatThrownBy(() -> combined.waitToProceed(1)).isInstanceOf(InterruptedException.class);
        }

        @Test
        void shouldThrowInterruptedExceptionWhenTimedWaitIsInterrupted() throws InterruptedException {
            when(interrupted.waitToProceed(anyInt(), any(Duration.class)))
                    .thenThrow(new InterruptedException());

            assertThatThrownBy(() -> combined.waitToProceed(1, WAIT))
                    .isInstanceOf(InterruptedException.class);
        }
    }

    @Nested
    class Listener {

        private final RateGate first = mock(RateGate.class);
        private final RateGate second = mock(RateGate.class);
        private final RateGateListener listener = mock(RateGateListener.class);
        private final CombinedRateGate combined = new CombinedRateGate(first, second);

        @Test
        void shouldNotifyListenerWhenAllGatesPassed() {
            combined.setListener(listener);

            capturedListener(first).onRateGatePassed(1);
            capturedListener(second).onRateGatePassed(1);

            verify(listener).onRateGatePassed(1);
        }

        @Test
        void shouldNotNotifyListenerWhenOnlySomeGatesPassed() {
            combined.setListener(listener);

            capturedListener(first).onRateGatePassed(1);

            verify(listener, never()).onRateGatePassed(anyInt());
        }

        @Test
        void shouldResetPassedGatesWhenNoListenerIsSet() {
            capturedListener(first).onRateGatePassed(1);
            capturedListener(second).onRateGatePassed(1);
            combined.setListener(listener);

            capturedListener(first).onRateGatePassed(1);

            verify(listener, never()).onRateGatePassed(anyInt());
        }

        private RateGateListener capturedListener(final RateGate gate) {
            final ArgumentCaptor<RateGateListener> captor = ArgumentCaptor.forClass(RateGateListener.class);
            verify(gate).setListener(captor.capture());
            return captor.getValue();
        }
    }
}
