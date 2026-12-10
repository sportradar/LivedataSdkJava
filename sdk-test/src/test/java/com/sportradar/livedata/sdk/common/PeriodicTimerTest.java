/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common;

import com.sportradar.livedata.sdk.common.classes.BlockingList;
import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.Timer;
import org.joda.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;

import static com.sportradar.livedata.sdk.common.classes.Nulls.checkNotNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Unit tests for the {@link PeriodicTimerTest} class.
 */
class PeriodicTimerTest {

    private PeriodicTimerDriver driver = null;

    @BeforeEach
    public void setUp() {
        driver = new PeriodicTimerDriver(new PeriodicTimer(Executors.newScheduledThreadPool(1)));
    }

    @Test
    void elapsesExpectedNumberOfTimes() {
        assertThatCode(() -> driver.receiveEvents(200, 5)).doesNotThrowAnyException();
    }

    @Test
    void stopsBeforeFirstEventIsRaised() throws InterruptedException {
        driver.stopsBeforeFirstEvent(200, 20);
    }

    @Test
    void stopsBeforeOneShotIsRaised() throws InterruptedException {
        driver.stopsBeforeOneShot(200);
    }

    @Test
    void timerCanBeReused() {
        assertThatCode(() -> {
            driver.receiveEvents(200, 5);
            driver.receiveEvents(200, 5);
        }).doesNotThrowAnyException();
    }

    @Test
    void timerDoesNotThrowWhenStoppedMultipleTimes() {
        Timer timer = new PeriodicTimer(Executors.newScheduledThreadPool(1));
        assertThatCode(() -> {
            timer.stop();
            timer.stop();
        }).doesNotThrowAnyException();
    }

    private static class PeriodicTimerDriver {

        private final Logger logger = LoggerFactory.getLogger(PeriodicTimerDriver.class);
        private final long tolerance = 100;
        private final BlockingList<String> events = new BlockingList<>();

        private final Timer timer;

        public PeriodicTimerDriver(PeriodicTimer timer) {
            checkNotNull(timer, "The timer cannot be a null reference");

            this.timer = timer;
            this.timer.setListener(() -> {
                logger.debug("tick event raised");
                events.add("tick");
            });
        }

        public void receiveEvents(long timeout, int eventCount) throws InterruptedException {
            int currentCount = eventCount;
            timer.schedule(Duration.millis(timeout), Duration.millis(timeout));
            while (currentCount > 0) {
                events.compareAndRemove("tick", timeout + tolerance);
                logger.info("received tick event confirmation");
                currentCount--;
            }
            timer.stop();
        }

        public void stopsBeforeOneShot(long initialDelay) throws InterruptedException {
            this.timer.scheduleOneShot(Duration.millis(initialDelay));
            Thread.sleep(initialDelay - tolerance);
            timer.stop();
            Thread.sleep(initialDelay);
            assertThat(events.size()).isZero();
        }

        public void stopsBeforeFirstEvent(long initialDelay, long period) throws InterruptedException {
            this.timer.schedule(Duration.millis(initialDelay), Duration.millis(period));
            Thread.sleep(initialDelay - tolerance);
            timer.stop();
            Thread.sleep(initialDelay);

            assertThat(events.size()).isZero();
        }
    }
}
