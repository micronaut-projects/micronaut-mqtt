/*
 * Copyright 2017-2027 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.mqtt.test.intercept;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.util.StringUtils;
import io.micronaut.messaging.Acknowledgement;
import io.micronaut.mqtt.annotation.MqttSubscriber;
import io.micronaut.mqtt.annotation.Topic;
import io.micronaut.mqtt.exception.MqttSubscriberException;
import io.micronaut.mqtt.exception.MqttSubscriberExceptionHandler;
import io.micronaut.mqtt.test.AbstractMQTTTest;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

import static java.time.Duration.ofSeconds;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

public abstract class AsyncSubscriberSpec implements AbstractMQTTTest {

    @Test
    void testSubscriberCanCompleteWithTheStageOfAPublisher() {
        try (ApplicationContext ctx = startAsyncContext(Map.of())) {
            ctx.getBean(getClient()).request("one");

            AsyncSubscriber subscriber = ctx.getBean(AsyncSubscriber.class);
            await().atMost(ofSeconds(10)).untilAsserted(() -> {
                assertEquals(List.of("one"), subscriber.replies);
                assertEquals(List.of("one"), subscriber.completed);
            });
        }
    }

    @Test
    void testExceptionHandlerReceivesTheExceptionOfAFailedStage() {
        try (ApplicationContext ctx = startAsyncContext(Map.of())) {
            AsyncSubscriberClient client = ctx.getBean(getClient());
            PendingSubscriber subscriber = ctx.getBean(PendingSubscriber.class);
            client.pending("one");
            await().atMost(ofSeconds(10)).until(() -> subscriber.stages.size() == 1);
            assertEquals(List.of(), subscriber.exceptions);

            IOException failure = new IOException("failed");
            subscriber.stages.get(0).completeExceptionally(failure);

            await().atMost(ofSeconds(10)).untilAsserted(() -> {
                assertEquals(1, subscriber.exceptions.size());
                assertSame(failure, subscriber.exceptions.get(0).getCause());
            });
            client.pending("two");
            await().atMost(ofSeconds(10)).until(() -> subscriber.stages.size() == 2);
        }
    }

    protected ApplicationContext startAsyncContext(Map<String, Object> config) {
        Map<String, Object> all = new HashMap<>(config);
        all.put("asyncsubscribertest", true);
        return startContext(all);
    }

    public abstract Class<? extends AsyncSubscriberClient> getClient();

    @Requires(property = "asyncsubscribertest", value = StringUtils.TRUE)
    @MqttSubscriber
    public static class AsyncSubscriber {

        public final List<String> replies = new CopyOnWriteArrayList<>();
        public final List<String> completed = new CopyOnWriteArrayList<>();
        private final BeanProvider<AsyncSubscriberClient> client;

        public AsyncSubscriber(BeanProvider<AsyncSubscriberClient> client) {
            this.client = client;
        }

        @Topic("test/async/request")
        public CompletionStage<Void> request(String body) {
            return client.get().reply(body).thenRun(() -> completed.add(body));
        }

        @Topic("test/async/reply")
        public void reply(String body) {
            replies.add(body);
        }
    }

    @Requires(property = "asyncsubscribertest", value = StringUtils.TRUE)
    @MqttSubscriber
    public static class PendingSubscriber implements MqttSubscriberExceptionHandler {

        public final List<CompletableFuture<Void>> stages = new CopyOnWriteArrayList<>();
        public final List<MqttSubscriberException> exceptions = new CopyOnWriteArrayList<>();

        @Topic(value = "test/async/pending", qos = 1)
        public CompletableFuture<Void> receive(String body) {
            CompletableFuture<Void> stage = new CompletableFuture<>();
            stages.add(stage);
            return stage;
        }

        @Override
        public void handle(MqttSubscriberException exception) {
            exceptions.add(exception);
        }
    }

    @Requires(property = "manualackstest", value = StringUtils.TRUE)
    @MqttSubscriber
    public static class ManualAckSubscriber {

        public final List<Acknowledgement> acknowledgements = new CopyOnWriteArrayList<>();

        @Topic(value = "test/async/manual", qos = 1)
        public CompletionStage<Void> receive(String body, Acknowledgement acknowledgement) {
            acknowledgements.add(acknowledgement);
            return CompletableFuture.completedStage(null);
        }
    }
}
