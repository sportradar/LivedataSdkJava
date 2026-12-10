package com.sportradar.livedata.sdk.system;

import com.sportradar.livedata.sdk.common.enums.FeedEventType;
import com.sportradar.livedata.sdk.common.settings.AuthSettings;
import com.sportradar.livedata.sdk.dispatch.livescout.LiveScoutDispatcher;
import com.sportradar.livedata.sdk.feed.livescout.entities.LiveScoutEntityBase;
import com.sportradar.livedata.sdk.feed.livescout.entities.MatchUpdateEntity;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeed;
import com.sportradar.livedata.sdk.feed.livescout.interfaces.LiveScoutFeedListener;
import com.sportradar.livedata.sdk.system.framework.actions.LiveScoutEntityDispatchAction;
import com.sportradar.livedata.sdk.system.framework.common.SdkDataListener;
import com.sportradar.livedata.sdk.system.framework.livescout.LiveScoutServerMock;
import com.sportradar.livedata.sdk.system.framework.livescout.LiveScoutSystemTestFramework;
import org.joda.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@Disabled
class LiveScoutSystemTest {

    private List<LiveScoutEntityBase> dispatchedEntities;
    private LiveScoutDispatcher mockDispatcher;
    private LiveScoutFeedListener mockListener;
    private LiveScoutSystemTestFramework testFramework;//test
    private LiveScoutEntityDispatchAction dispatchAction;//test


    @BeforeEach
    public void setUp() throws Exception {
        mockDispatcher = mock(LiveScoutDispatcher.class);
        mockListener = mock(LiveScoutFeedListener.class);
        dispatchAction = new LiveScoutEntityDispatchAction();
        dispatchedEntities = dispatchAction.getEntities();
        doAnswer(dispatchAction).when(mockDispatcher).dispatchEntity(any(LiveScoutEntityBase.class));
        SdkDataListener sdkDataListener = entity -> { };
        testFramework = new LiveScoutSystemTestFramework(
                mockDispatcher,
                sdkDataListener);
        testFramework.server().validBookmakers().put("1000", "password");
        AuthSettings authSettings = new AuthSettings("1000", "password");
        testFramework.settings().authSettings(authSettings);
        //send alive message to server every 2 sec
        testFramework.settings().clientAliveMsgTimeout(Duration.standardSeconds(2));
        //receive alive message from server every 1 sec
        testFramework.settings().serverAliveMsgTimeout(Duration.standardSeconds(1));

        testFramework.server().setReciveAliveDelay(1500);
        testFramework.server().setSendAliveDelay(1000);

        LiveScoutFeed feed = testFramework.createFeed();
        feed.open(mockListener);//shoots connected message
        testFramework.gateway().notifyConnected();//normal listener is null, so event does not shoot
        //should come as login event from server
        verify(mockListener, timeout(1000)).onOpened(any(LiveScoutFeed.class));
    }


    @AfterEach
    public void TearDown() {
        verify(mockDispatcher).dispatchOnFeedEvent(any(LiveScoutFeed.class), eq(FeedEventType.CONNECTED));
        //runs inside Dispatcher realisation, as it was mocked, listener was not called
        verify(mockListener).onFeedEvent(any(LiveScoutFeed.class), eq(FeedEventType.CONNECTED));
        verify(mockDispatcher).setFeed(any(LiveScoutFeed.class));
        verify(mockDispatcher).start(mockListener);
    }


    @Test
    void handle_Full_Match_onInitialized() throws Exception {
        dispatchAction.setExpectedNumberOfMessages(1);
        testFramework.server().sendFullMatch();

        assertThat(dispatchAction.awaitExpectedMessages(500, TimeUnit.MILLISECONDS)).isTrue();
        Thread.sleep(100); //if any more msgs should arrive
        assertThat(dispatchedEntities).hasSize(1);
        assertThat(dispatchedEntities.get(0)).isInstanceOf(MatchUpdateEntity.class);
        verify(mockListener).onInitialized(any(LiveScoutFeed.class));
    }


    @Test
    void handle_Logout_If_Ct_Not_Recived() throws Exception {

        assertThat(testFramework.server().isLoggedin()).isTrue();
        //wait until server automatic log out user
        Thread.sleep(testFramework.server().getReciveAliveDelay() + 500);
        assertThat(testFramework.server().isLoggedin()).isFalse();
    }


    @Test
    void handle_Invalid_Message_Logging() throws Exception {
        testFramework.server().sendFullMatch();
        LiveScoutServerMock server = testFramework.server();
        server.sendAlive();
        server.sendCustomMessage("Some not valid msg!".getBytes());
        server.sendAlive();
        verify(mockListener, timeout(1000)).onInitialized(any(LiveScoutFeed.class));
    }


}
