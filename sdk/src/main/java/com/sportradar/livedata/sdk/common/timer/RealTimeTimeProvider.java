package com.sportradar.livedata.sdk.common.timer;

import org.joda.time.DateTime;


/**
 * A {@link TimeProviderBase} implementation which uses system time
 *
 * @author uros.bregar
 */
public class RealTimeTimeProvider extends TimeProviderBase {

    /**
     * When overridden in derived class, gets the {@link org.joda.time.DateTime} specifying the current date and time.
     *
     * @return the {@link org.joda.time.DateTime} specifying the current date and time.
     */
    public DateTime getDateTime() {
        return DateTime.now();
    }
}
