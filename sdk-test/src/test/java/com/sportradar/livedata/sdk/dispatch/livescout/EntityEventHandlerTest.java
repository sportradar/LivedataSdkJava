package com.sportradar.livedata.sdk.dispatch.livescout;

import com.sportradar.livedata.sdk.feed.common.entities.EventIdentifier;
import com.sportradar.livedata.sdk.feed.livescout.entities.*;
import com.sportradar.livedata.sdk.feed.livescout.enums.ScoutFeedType;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeed;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeedListener;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;


class EntityEventHandlerTest {

    private final LiveScoutFeedListener listenerMock = mock(LiveScoutFeedListener.class);
    private final LiveScoutFeed feed = mock(LiveScoutFeed.class);
    private final EntityEventHandler handler = new TestEntityEventHandler(
        2,
        2,
        listenerMock,
        feed);


    @Test
    void matchListUpdateEntityIsDispatched() {
        final MatchListUpdateEntity entity = new TestMatchListUpdateEntity(EventIdentifier.id(1L));

        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity)), 1L, false);
        final MatchListUpdateEntity notHandledEntity = new TestMatchListUpdateEntity(
            EventIdentifier.id(2L));
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1, false);
        verify(listenerMock).onMatchListUpdateReceived(same(feed), same(entity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void matchListEntityIsDispatched() {
        final MatchListEntity entity = new TestMatchListEntity(EventIdentifier.id(1L));

        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity)), 1L, false);
        final MatchListEntity notHandledEntity = new TestMatchListEntity(EventIdentifier.id(2L));
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1L, false);
        verify(listenerMock).onMatchListReceived(same(feed), same(entity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void matchStopEntityIsDispatched() {
        final MatchStopEntity entity = new TestMatchStopEntity(EventIdentifier.id(1L));

        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity)), 1L, false);
        final MatchStopEntity notHandledEntity = new TestMatchStopEntity(EventIdentifier.id(2L));
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1L, false);
        verify(listenerMock).onMatchStopped(same(feed), same(entity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void matchUpdateEntityIsDispatched() {
        final MatchUpdateEntity matchUpdateEntity = new TestMatchUpdateEntity(
            EventIdentifier.id(1L), null);
        final MatchUpdateEntity fullUpdateEntity = new TestMatchUpdateEntity(EventIdentifier.id(1L),
            new TestMatchHeaderEntity(ScoutFeedType.FULL));
        final MatchUpdateEntity fullPaginatedUpdateEntity = new TestMatchUpdateEntity(
            EventIdentifier.id(1L), new TestMatchHeaderEntity(ScoutFeedType.FULL_PAGINATED));
        final MatchUpdateEntity deltaUpdateEntity = new TestMatchUpdateEntity(
            EventIdentifier.id(1L), new TestMatchHeaderEntity(ScoutFeedType.DELTA));
        final MatchUpdateEntity deltaUpdateDeltaEntity = new TestMatchUpdateEntity(
            EventIdentifier.id(1L), new TestMatchHeaderEntity(ScoutFeedType.DELTAUPDATE));

        final MatchUpdateEntity notHandledEntity = new TestMatchUpdateEntity(EventIdentifier.id(2L),
            null);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(matchUpdateEntity)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(fullUpdateEntity)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(fullPaginatedUpdateEntity)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(deltaUpdateEntity)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(deltaUpdateDeltaEntity)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1, false);

        verify(listenerMock).onMatchUpdateReceived(same(feed), same(matchUpdateEntity));
        verify(listenerMock).onFullMatchUpdateReceived(same(feed), same(fullUpdateEntity));
        verify(listenerMock).onFullPaginatedMatchUpdateReceived(same(feed), same(fullPaginatedUpdateEntity));
        verify(listenerMock).onMatchDeltaUpdateReceived(same(feed), same(deltaUpdateEntity));
        verify(listenerMock).onMatchDeltaUpdateUpdateReceived(same(feed), same(deltaUpdateDeltaEntity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void matchBookEntityIsDispatched() {
        final MatchBookingEntity entity = new TestMatchBookingEntity(EventIdentifier.id(1L));

        final MatchBookingEntity notHandledEntity = new TestMatchBookingEntity(
            EventIdentifier.id(2L));
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity)), 1, true);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1, true);
        verify(listenerMock).onMatchBooked(same(feed), same(entity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void lineupsEntityIsDispatched() {
        final LineupsEntity entity = new TestLineupsEntity(EventIdentifier.id(1L));

        final LineupsEntity notHandledEntity = new TestLineupsEntity(EventIdentifier.id(2L));
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity)), 1, true);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(notHandledEntity)), 1, true);

        verify(listenerMock).onLineupsReceived(same(feed), same(entity));
        verifyNoMoreInteractions(listenerMock);
    }

    @Test
    void entityIsDispatchedExactlyOneTime() {
        EntityEventHandler handler1 = new TestEntityEventHandler(
            1,
            2,
            listenerMock,
            feed);

        final MatchStopEntity entity1 = new TestMatchStopEntity(EventIdentifier.id(1L));
        final MatchStopEntity entity4 = new TestMatchStopEntity(EventIdentifier.id(4L));
        final MatchStopEntity entity5 = new TestMatchStopEntity(EventIdentifier.id(5L));
        final MatchStopEntity entity17 = new TestMatchStopEntity(EventIdentifier.id(17L));

        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity1)), 1, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity4)), 4, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity5)), 5, false);
        handler.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity17)), 17, false);

        handler1.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity1)), 1, false);
        handler1.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity4)), 4, false);
        handler1.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity5)), 5, false);
        handler1.onEvent(markAsValid(new LiveScoutDispatcherContainer(entity17)), 17, false);

        verify(listenerMock).onMatchStopped(same(feed), same(entity1));
        verify(listenerMock).onMatchStopped(same(feed), same(entity4));
        verify(listenerMock).onMatchStopped(same(feed), same(entity5));
        verify(listenerMock).onMatchStopped(same(feed), same(entity17));
        verifyNoMoreInteractions(listenerMock);


    }

    static class TestEntityEventHandler extends EntityEventHandler {

        TestEntityEventHandler(int id, int dispatcherCount, LiveScoutFeedListener listener, LiveScoutFeed feed) {
            super(id, dispatcherCount, listener, feed);
        }
    }


    static class TestMatchListUpdateEntity extends MatchListUpdateEntity {

        private final EventIdentifier eventId;

        TestMatchListUpdateEntity(EventIdentifier eventId) {
            this.eventId = eventId;
        }

        /**
         * Get the unique event id.
         *
         * @return - an event id or null
         */
        @Override
        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    static class TestMatchListEntity extends MatchListEntity {

        private final EventIdentifier eventId;

        TestMatchListEntity(EventIdentifier eventId) {
            this.eventId = eventId;
        }

        @Override
        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    static class TestMatchStopEntity extends MatchStopEntity {

        private final EventIdentifier eventId;

        TestMatchStopEntity(EventIdentifier eventId) {
            this.eventId = eventId;
        }

        @Override
        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    static class TestMatchUpdateEntity extends MatchUpdateEntity {

        private final EventIdentifier eventId;
        private final MatchHeaderEntity matchHeader;

        TestMatchUpdateEntity(EventIdentifier eventId, MatchHeaderEntity matchHeader) {
            super();
            this.eventId = eventId;
            this.matchHeader = matchHeader;
        }

        @Override
        public MatchHeaderEntity getMatchHeader() {
            return this.matchHeader;
        }

        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    static class TestMatchHeaderEntity extends MatchHeaderEntity {

        private final ScoutFeedType feedType;

        TestMatchHeaderEntity(ScoutFeedType feedType) {
            this.feedType = feedType;
        }

        @Override
        public ScoutFeedType getFeedType() {
            return feedType;
        }
    }

    static class TestMatchBookingEntity extends MatchBookingEntity {

        private final EventIdentifier eventId;

        TestMatchBookingEntity(EventIdentifier eventId) {
            super();
            this.eventId = eventId;
        }

        @Override
        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    static class TestLineupsEntity extends LineupsEntity {

        private final EventIdentifier eventId;

        TestLineupsEntity(EventIdentifier eventId) {
            this.eventId = eventId;
        }

        @Override
        public EventIdentifier getEventId() {
            return eventId;
        }
    }

    private static LiveScoutDispatcherContainer markAsValid(LiveScoutDispatcherContainer obj) {
        obj.copy(obj);
        return obj;
    }
}
