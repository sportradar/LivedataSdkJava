package com.sportradar.livedata.sdk.dispatch.livescout;

import ch.qos.logback.classic.Level;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.sportradar.livedata.sdk.common.classes.NullSdkLogger;
import com.sportradar.livedata.sdk.common.classes.SdkLoggerProvider;
import com.sportradar.livedata.sdk.common.interfaces.SdkLogger;
import com.sportradar.livedata.sdk.common.timer.TimeProvider;
import com.sportradar.livedata.sdk.dispatch.CommonTestUtils;
import com.sportradar.livedata.sdk.dispatch.LoggingEntityEventHandlerBase;
import com.sportradar.livedata.sdk.feed.common.entities.EventIdentifier;
import com.sportradar.livedata.sdk.feed.livescout.entities.*;
import com.sportradar.livedata.sdk.feed.livescout.enums.BookMatchResult;
import com.sportradar.livedata.sdk.feed.livescout.enums.ScoutFeedType;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeed;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeedListener;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.Mockito.mock;

class LoggingEntityEventHandlerTest extends LoggingEntityEventHandlerBase {

    private static final long EVENT_ID = 1;
    private static final boolean IS_END_OF_BATCH = false;
    private static final long SEQUENCE_NUMBER = 123;
    private static final long VIRTUAL_GAME_ID = 1;
    private EntityEventHandler entityEventHandler;
    private final LiveScoutFeedListener feedListenerMock = mock(LiveScoutFeedListener.class);
    private final LiveScoutFeed feedMock = mock(LiveScoutFeed.class);

    public LoggingEntityEventHandlerTest() {
    }

    @BeforeEach
    @Override
    public void setUp() throws Exception {
        super.setUp();

      int id = 1;
      int dispatcherCount = 1;
      entityEventHandler = new LoggingEntityEventHandler(
          id,
          dispatcherCount,
                feedListenerMock,
                feedMock);
    }

    @AfterAll
    public static void tearDownAfterAll() {
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(SdkLogger.class).toInstance(NullSdkLogger.INSTANCE);
            }
        });
        injector.getInstance(SdkLoggerProvider.class);
    }

    @Test
    void testOnEvent_DispatchMatchList_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchListEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListEntity.class);
        List<MatchUpdateEntity> matchUpdateEntities = new ArrayList<>();
        MatchUpdateEntity matchUpdateEntity = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(0L), null);
        matchUpdateEntities.add(matchUpdateEntity);
        CommonTestUtils.setFieldValue(MatchListEntity.class, "matches", entity, matchUpdateEntities);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchListReceived : %s", entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    private static LiveScoutDispatcherContainer markAsValid(LiveScoutDispatcherContainer obj) {
        obj.copy(obj);
        return obj;
    }

    @Test
    void testOnEvent_DispatchMatchList_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchListEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListEntity.class);
        List<MatchUpdateEntity> matchUpdateEntities = new ArrayList<>();
        MatchUpdateEntity matchUpdateEntity = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(0L), null);
        matchUpdateEntities.add(matchUpdateEntity);
        CommonTestUtils.setFieldValue(MatchListEntity.class, "matches", entity, matchUpdateEntities);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchListReceived #%s", matchUpdateEntities.size());
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_DispatchMatchList_InfoLevel_EmptyMatchList() throws Exception {
        logger.setLevel(Level.INFO);
        MatchListEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListEntity.class);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = "[Elapsed 0] Discarding MatchList client event notify: empty match list";
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_LineupsEntity_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        LineupsEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, LineupsEntity.class);
        List<PlayerEntity> players = new ArrayList<>();
        PlayerEntity playerEntity = new PlayerEntity();
        players.add(playerEntity);
        CommonTestUtils.setFieldValue(LineupsEntity.class, "players", entity, players);
        CommonTestUtils.setFieldValue(LineupsEntity.class, "matchId", entity, 1);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] Lineups match id : %s", 1);
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchBookingEntity_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchBookingEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchBookingEntity.class);
        BookMatchResult result = BookMatchResult.INVALID;
        String entityMessage = "match booking message";
        CommonTestUtils.setFieldValue(MatchBookingEntity.class, "result", entity, result);
        CommonTestUtils.setFieldValue(MatchBookingEntity.class, "message", entity, entityMessage);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] OnMatchBookingReply : %s", entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    @Test
    void testOnEvent_MatchBookingEntity_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchBookingEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchBookingEntity.class);
        BookMatchResult result = BookMatchResult.VALID;
        String entityMessage = "match booking message";
        CommonTestUtils.setFieldValue(MatchBookingEntity.class, "result", entity, result);
        CommonTestUtils.setFieldValue(MatchBookingEntity.class, "message", entity, entityMessage);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] OnMatchBookingReply %s %s", result, entityMessage);
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchListUpdateEntity_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchListUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListUpdateEntity.class);
        List<MatchUpdateEntity> matchUpdateEntities = new ArrayList<>();
        MatchUpdateEntity matchUpdateEntity = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(0L), null);
        matchUpdateEntities.add(matchUpdateEntity);
        CommonTestUtils.setFieldValue(MatchListUpdateEntity.class, "matches", entity, matchUpdateEntities);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchListUpdateReceived : %s", entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    @Test
    void testOnEvent_MatchListUpdateEntity_DebugLevel_EmptyMatchOdds() throws Exception {
        logger.setLevel(Level.INFO);
        MatchListUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListUpdateEntity.class);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = "[Elapsed 0] Discarding MatchListUpdate client event notify: empty match list";
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchListUpdateEntity_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchListUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchListUpdateEntity.class);
        List<MatchUpdateEntity> matchUpdateEntities = new ArrayList<>();
        MatchUpdateEntity matchUpdateEntity = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(0L), null);
        matchUpdateEntities.add(matchUpdateEntity);
        CommonTestUtils.setFieldValue(MatchListUpdateEntity.class, "matches", entity, matchUpdateEntities);

        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchListUpdateReceived #%s", matchUpdateEntities.size());
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchStopEntity_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchStopEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchStopEntity.class);
        long matchId = 123;
        String reason = "stopped reason";
        CommonTestUtils.setFieldValue(MatchStopEntity.class, "matchId", entity, matchId);
        CommonTestUtils.setFieldValue(MatchStopEntity.class, "reason", entity, reason);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchStopped %s %s", matchId, reason);
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchStopEntity_InfoLevel_EmptyValues() throws Exception {
        logger.setLevel(Level.INFO);
        MatchStopEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchStopEntity.class);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = "[Elapsed 0] onMatchStopped 0 null";
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeDeltaUpdate_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.DELTAUPDATE;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchDeltaUpdateUpdateReceived [%s] : %s", entity.getMatchHeader().getMatchId(), entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeDeltaUpdate_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.DELTAUPDATE;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchDeltaUpdateUpdateReceived %s %s", entity.getMatchHeader().getMatchId(), entity.getMatchStatus());
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeDelta_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.DELTA;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchDeltaUpdateReceived [%s] : %s", entity.getMatchHeader().getMatchId(), entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeDelta_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.DELTA;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onMatchDeltaUpdateReceived %s %s", entity.getMatchHeader().getMatchId(), entity.getMatchStatus());
        assertEqualMessage(Level.INFO, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeFull_DebugLevel() throws Exception {
        logger.setLevel(Level.DEBUG);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.FULL;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onFullMatchUpdateReceived [%s] : %s", matchId, entity);
        assertEqualMessage(Level.DEBUG, message);
    }

    @Test
    void testOnEvent_MatchUpdateEntity_FeedTypeFull_InfoLevel() throws Exception {
        logger.setLevel(Level.INFO);
        MatchUpdateEntity entity = EntityMock.createFake(VIRTUAL_GAME_ID, EVENT_ID, SEQUENCE_NUMBER, MatchUpdateEntity.class);
        long matchId = 123;
        MatchHeaderEntity matchHeader = ScoutFakeBetStopFactory.generateBetStop(EventIdentifier.id(matchId), null).getMatchHeader();
        ScoutFeedType feedType = ScoutFeedType.FULL;
        CommonTestUtils.setFieldValue(MatchHeaderEntity.class, "feedType", matchHeader, feedType);
        CommonTestUtils.setFieldValue(MatchUpdateEntity.class, "matchHeader", entity, matchHeader);
        LiveScoutDispatcherContainer entityContainer = new LiveScoutDispatcherContainer(entity);
        entityEventHandler.onEvent(markAsValid(entityContainer), SEQUENCE_NUMBER, IS_END_OF_BATCH);
        String message = String.format("[Elapsed 0] onFullMatchUpdateReceived %s %s", matchId, entity.getMatchStatus());
        assertEqualMessage(Level.INFO, message);
    }

    static class EntityMock {

        public static <T> T createFake(
                final Long virtualGameId,
                final Long eventId,
                final long sequenceNumber,
                Class<T> clazz) throws Exception {
            Constructor<T> ctor = clazz.getDeclaredConstructor();
            ctor.setAccessible(true);
            T ret = ctor.newInstance();
            CommonTestUtils.setFieldValue(clazz, "timeOffset", ret, 0L);
            CommonTestUtils.setFieldValue(clazz, "timeStamp", ret, TimeProvider.getCurrent().getCurrentTime());
            CommonTestUtils.setFieldValue(clazz, "sequenceNumber", ret, sequenceNumber);

            if (virtualGameId != null) {
                CommonTestUtils.setFieldValue(clazz, "virtualGameId", ret, virtualGameId);
            }
            if (eventId != null) {
                CommonTestUtils.setFieldValue(clazz, "eventId", ret, eventId);
            }
            return ret;
        }
    }
}
