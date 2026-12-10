package com.sportradar.livedata.sdk.common.timer;

import org.joda.time.DateTime;

import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Base type for SDK time access ({@link DateTime}). Deprecated {@link Date} helpers remain for binary
 * compatibility until removal in 2.0.23+.
 */
@SuppressWarnings("java:S2143")
public abstract class TimeProviderBase {

    private static final AtomicReference<TimeProviderBase> CURRENT = new AtomicReference<>();

    /**
     * Gets the currently used {@link TimeProviderBase} instance.
     *
     * @return The currently used {@link TimeProviderBase} instance.
     */
    public static TimeProviderBase getCurrent() {
        // Lazy default avoids a superclass/subclass class-initialization cycle
        TimeProviderBase instance = CURRENT.get();
        if (instance == null) {
            final TimeProviderBase defaultProvider = new RealTimeTimeProvider();
            if (!CURRENT.compareAndSet(null, defaultProvider)) {
                instance = CURRENT.get();
            } else {
                instance = defaultProvider;
            }
        }
        return instance;
    }

    /**
     * When overridden in derived class, gets the {@link org.joda.time.DateTime} specifying the current date and time.
     *
     * @return the {@link org.joda.time.DateTime} specifying the current date and time.
     */
    public abstract DateTime getDateTime();

    public DateTime getCurrentTime() {
        return getDateTime();
    }

    /**
     * Gets the {@link Date} specifying the current date and time.
     *
     * @return The {@link Date} specifying the current date and time.
     * @deprecated Use {@link #getDateTime()} instead.
     */
    @Deprecated(since = "2.0.23", forRemoval = true)
    public Date getDate() {
        return getDateTime().toDate();
    }

    /**
     * Adds millis to current date
     *
     * @param millis milliseconds to add to current date
     * @return The {@link Date} specifying future date and time
     * @deprecated Use {@link #getDateTime()} with {@link DateTime#plusMillis(int)} instead.
     */
    @Deprecated(since = "2.0.23", forRemoval = true)
    public Date getFutureDate(long millis) {
        return getDateTime().plus(millis).toDate();
    }

    /**
     * Sets the currently used {@link TimeProviderBase} instance.
     *
     * @param provider The {@link TimeProviderBase} to be used.
     * @throws IllegalArgumentException The {@code provider} is a null reference.
     */
    public static void setCurrent(TimeProviderBase provider) {
        checkNotNull(provider, "The provider cannot be a null reference");

        CURRENT.set(provider);
    }

    /**
     * Sets the currently used {@link TimeProviderBase} to default one which uses system time.
     */
    public static void resetToRealTime() {
        CURRENT.set(new RealTimeTimeProvider());
    }
}
