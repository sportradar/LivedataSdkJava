package com.sportradar.livedata.sdk.system.framework.actions;

import com.sportradar.livedata.sdk.feed.livescout.entities.LiveScoutEntityBase;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class LiveScoutEntityDispatchAction implements Answer<Void> {

    private final List<LiveScoutEntityBase> entities = new CopyOnWriteArrayList<>();
    private volatile CountDownLatch receivedAllExpectedMessages = new CountDownLatch(0);

    public void setExpectedNumberOfMessages(int expectedNumberOfMessages) {
        this.receivedAllExpectedMessages = new CountDownLatch(expectedNumberOfMessages);
    }

    public List<LiveScoutEntityBase> getEntities() {
        return entities;
    }

    public boolean awaitExpectedMessages(long timeout, TimeUnit unit) throws InterruptedException {
        return receivedAllExpectedMessages.await(timeout, unit);
    }

    @Override
    public Void answer(InvocationOnMock invocation) {
        entities.add(invocation.getArgument(0));
        receivedAllExpectedMessages.countDown();
        return null;
    }
}
