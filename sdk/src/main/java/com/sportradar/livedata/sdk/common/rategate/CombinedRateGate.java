/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common.rategate;

import com.sportradar.livedata.sdk.common.classes.DaemonThreadFactory;
import lombok.extern.slf4j.Slf4j;
import org.joda.time.Duration;
import java.util.HashSet;
import java.util.concurrent.Phaser;

import static com.google.common.base.Preconditions.checkArgument;
import static com.sportradar.livedata.sdk.common.classes.Nulls.checkNotNull;

@Slf4j
public class CombinedRateGate extends RateGateBase implements RateGate {

    private static final DaemonThreadFactory PASS_ALL_GATES_THREAD_FACTORY =
            new DaemonThreadFactory("combined-rate-gate");

    private final RateGate[] rateGates;
    private final HashSet<Integer> listnerData;

    /**
     * Constuct a combined rategate.
     *
     * @param rateGates array of {@link RateGate} to combine
     */
    public CombinedRateGate(final RateGate... rateGates) {
        checkNotNull(rateGates);
        int i = 0;
        listnerData = new HashSet<>();

        for (final RateGate r : rateGates) {
            final int ii = i;
            checkNotNull(r);

            r.setListener(amount -> {
                synchronized (listenerLock) {
                    listnerData.add(ii);

                    if (listnerData.size() == rateGates.length) {
                        // Collected data from all rategates
                        if (listener != null) {
                            listener.onRateGatePassed(amount);
                        }

                        listnerData.clear();
                    }
                }
            });

            i++;
        }
        this.rateGates = rateGates;
    }

    private static class OperationResult {

        private boolean success;
        private boolean interrupted;

        public OperationResult() {
            success = true;
        }

        public synchronized boolean isSuccess() {
            return success;
        }

        public synchronized void addSuccess(boolean success) {
            this.success &= success;
        }

        public synchronized boolean isInterrupted() {
            return interrupted;
        }

        public synchronized void setInterrupted() {
            this.interrupted = true;
        }
    }

    @FunctionalInterface
    private interface GateOperation {

        boolean pass(RateGate rateGate) throws InterruptedException;
    }

    @Override
    public void waitToProceed(final int amount) throws InterruptedException {
        checkArgument(amount > 0);

        passAllGates(rateGate -> {
            rateGate.waitToProceed(amount);
            return true;
        });
    }

    /**
     * Block when configured rate-limits are exceeded.
     *
     * @param amount - number of elements
     * @param wait   - when specified this means the maximum amount of time to wait
     * @return true when we passed the gate; false when a timeout occured
     * @throws InterruptedException when somebody interrupted the waiting
     */
    @Override
    public boolean waitToProceed(
            final int amount,
            final Duration wait)
            throws InterruptedException {

        checkArgument(amount > 0);

        return passAllGates(rateGate -> rateGate.waitToProceed(amount, wait));
    }

    /**
     * Runs the operation against all combined rate gates in parallel and waits until all of them
     * have completed.
     *
     * @param operation the operation to run against each rate gate
     * @return true when the operation succeeded for all rate gates; false otherwise
     * @throws InterruptedException when the operation was interrupted for any of the rate gates
     */
    private boolean passAllGates(final GateOperation operation) throws InterruptedException {
        final Phaser phaser = new Phaser(1) {
            @Override
            protected boolean onAdvance(int phase, int registeredParties) {
                return phase >= 2 || registeredParties == 0;
            }
        };

        final OperationResult result = new OperationResult();

        for (final RateGate rateGate : rateGates) {
            phaser.register();
            PASS_ALL_GATES_THREAD_FACTORY.newThread(() -> {
                phaser.arriveAndAwaitAdvance();
                try {
                    result.addSuccess(operation.pass(rateGate));
                } catch (InterruptedException e) {
                    log.warn("Caught exception", e);
                    result.setInterrupted();
                    Thread.currentThread().interrupt();
                }

                phaser.arriveAndDeregister();
            }).start();
        }

        phaser.arriveAndAwaitAdvance();
        phaser.arriveAndAwaitAdvance();

        if (result.isInterrupted()) {
            throw new InterruptedException();
        }

        return result.isSuccess();
    }

    /**
     * Approximately how long will I have to wait?
     *
     * @param amount - number of elements
     * @return - a non-negative amount of time, zero means no need to wait.
     */
    @Override
    public Duration howLongToWait(final int amount) {
        Duration maximum = Duration.ZERO;

        for (RateGate r : rateGates) {
            Duration one = r.howLongToWait(amount);
            if (one.isLongerThan(maximum)) {
                maximum = one;
            }
        }

        return maximum;
    }
}
