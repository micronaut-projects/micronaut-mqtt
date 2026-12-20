/*
 * Copyright 2017-2026 original authors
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
package io.micronaut.mqtt.dev;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5BlockingClient;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.BeanContext;
import io.micronaut.context.DefaultBeanContext;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Prototype;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.condition.Condition;
import io.micronaut.context.condition.ConditionContext;
import io.micronaut.context.event.BeanCreatedEvent;
import io.micronaut.context.event.BeanCreatedEventListener;
import io.micronaut.context.reload.ClassChange;
import io.micronaut.context.reload.ClassChangeEvent;
import io.micronaut.context.reload.ReloadStrategy;
import io.micronaut.core.convert.ArgumentConversionContext;
import io.micronaut.core.type.Argument;
import io.micronaut.inject.BeanDefinition;
import io.micronaut.mqtt.annotation.MqttSubscriber;
import io.micronaut.mqtt.annotation.Topic;
import io.micronaut.mqtt.annotation.v5.MqttPublisher;
import io.micronaut.mqtt.bind.MqttBinderRegistry;
import io.micronaut.mqtt.bind.MqttBindingContext;
import io.micronaut.mqtt.bind.TypedMqttBinder;
import io.micronaut.mqtt.exception.MqttSubscriberExceptionHandler;
import io.micronaut.mqtt.hivemq.intercept.MqttSubscriberAdvice;
import io.micronaut.mqtt.hivemq.v5.intercept.Mqtt5IntroductionAdvice;
import io.micronaut.mqtt.intercept.AbstractMqttSubscriberAdvice;
import io.micronaut.mqtt.serdes.MqttPayloadSerDes;
import io.micronaut.mqtt.serdes.MqttPayloadSerDesRegistry;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The development reloader against a broker, with the HiveMQ client: what each change recreates, and that the
 * subscriptions deliver again, exactly once, on top of the new beans. Outside development mode the same beans and the
 * same events change nothing.
 */
class MqttReloaderTest {

    static final String TOPIC = "dev/reload";
    static final String GREETING_TOPIC = "dev/reload/greeting";
    static final String PROTOTYPE_TOPIC = "dev/reload/prototype";
    private static final String SPEC = "MqttReloaderTest";
    private static final String NO_SUBSCRIBERS = "MqttReloaderTest.noSubscribers";
    private static final String RELOADER = "io.micronaut.mqtt.intercept.DevelopmentMqttReloader";

    private ApplicationContext context;
    private Mqtt5BlockingClient publisher;

    @BeforeEach
    void connectPublisher() {
        // messages are published by a client of the test: the publisher advice of the application is recreated by
        // some of the changes, and a second call of a publisher method loses its payload (see send)
        publisher = MqttClient.builder()
            .useMqttVersion5()
            .identifier("publisher-" + UUID.randomUUID())
            .serverHost(HiveMQBroker.host())
            .serverPort(HiveMQBroker.port())
            .buildBlocking();
        publisher.connect();
    }

    @AfterEach
    void stop() {
        if (context != null) {
            context.close();
        }
        publisher.disconnect();
    }

    /**
     * Publishes through a client of the test. The application's {@link ReloadPublisher} is not used for that: with
     * the HiveMQ client, the second call of a publisher method publishes an empty payload, as the publisher state
     * caches the argument binders by the identity of the arguments of the first invocation.
     */
    private void send(String value) {
        send(TOPIC, value);
    }

    private void send(String topic, String value) {
        publisher.publishWith().topic(topic).qos(MqttQos.AT_LEAST_ONCE).payload(value.getBytes(StandardCharsets.UTF_8)).send();
    }

    @Test
    void anInPlaceChangeOfASubscriberClassResubscribesOnANewSubscriberAndARestartOrAnUnrelatedChangeDoesNot() throws Exception {
        devContext(true);
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        ReloadSubscriber subscriber = context.getBean(ReloadSubscriber.class);
        assertTrue(context.containsBean(reloader()), "the reloader exists in development mode");
        sendAndAwait(subscriber, "one");

        // the application restarts: the new context subscribes again
        context.publishEvent(classChange(Set.of(ReloadSubscriber.class.getClassLoader()), List.of(), ReloadStrategy.RESTART));
        assertSame(advice, context.getBean(MqttSubscriberAdvice.class));

        // a class that is not a subscriber is redefined in place
        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(MqttReloaderTest.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));
        assertSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertSame(subscriber, context.getBean(ReloadSubscriber.class));

        // the subscriber class is redefined in place
        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(ReloadSubscriber.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));
        ReloadSubscriber recreated = context.getBean(ReloadSubscriber.class);
        assertNotSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertNotSame(subscriber, recreated);

        assertDeliveredOnce(recreated, 4);
        assertEquals(List.of("one"), subscriber.received, "the subscription of the previous subscriber was removed");
    }

    @Test
    void aSerDesChangeOrARetiredClassloaderRecreatesTheRegistriesThePublisherAdviceAndThePublishersAndResubscribes() throws Exception {
        devContext(true);
        ReloadPublisher publisher = context.getBean(ReloadPublisher.class);
        MqttPayloadSerDesRegistry serDes = context.getBean(MqttPayloadSerDesRegistry.class);
        MqttBinderRegistry binders = context.getBean(MqttBinderRegistry.class);
        Mqtt5IntroductionAdvice publishers = context.getBean(Mqtt5IntroductionAdvice.class);
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        ReloadSubscriber subscriber = context.getBean(ReloadSubscriber.class);

        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(LocaleSerDes.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));
        assertNotSame(serDes, context.getBean(MqttPayloadSerDesRegistry.class));
        assertNotSame(binders, context.getBean(MqttBinderRegistry.class));
        assertNotSame(publishers, context.getBean(Mqtt5IntroductionAdvice.class));
        assertNotSame(publisher, context.getBean(ReloadPublisher.class));
        assertNotSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertSame(subscriber, context.getBean(ReloadSubscriber.class), "the subscriber bean is unchanged");
        assertDeliveredOnce(subscriber, 2);

        serDes = context.getBean(MqttPayloadSerDesRegistry.class);
        advice = context.getBean(MqttSubscriberAdvice.class);
        context.publishEvent(classChange(Set.of(ReloadSubscriber.class.getClassLoader()), List.of(), ReloadStrategy.RELOAD));
        assertNotSame(serDes, context.getBean(MqttPayloadSerDesRegistry.class));
        assertNotSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertDeliveredOnce(subscriber, 2);
    }

    @Test
    void anInPlaceChangeOfAFactoryThatProducesASerDesRecreatesTheSerDesItProducedAndTheRegistries() throws Exception {
        SerDesFactory.prefix = "before";
        devContext(true);
        MqttPayloadSerDesRegistry serDes = context.getBean(MqttPayloadSerDesRegistry.class);
        GreetingSerDes produced = context.getBean(GreetingSerDes.class);
        GreetingSubscriber greetings = context.getBean(GreetingSubscriber.class);
        awaitGreeting(greetings, "one", "before:one");

        // the factory method is edited in place to build the serializer with other settings
        SerDesFactory.prefix = "after";
        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(SerDesFactory.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));

        assertNotSame(produced, context.getBean(GreetingSerDes.class), "the serializer the factory produced is built again");
        assertNotSame(serDes, context.getBean(MqttPayloadSerDesRegistry.class));
        assertSame(greetings, context.getBean(GreetingSubscriber.class), "the subscriber bean is unchanged");
        // the next message is deserialized by the serializer built by the new code
        awaitGreeting(greetings, "two", "after:two");
        assertFalse(greetings.received.contains("before:two"), "the serializer built before the change is not used: " + greetings.received);
        assertDeliveredOnce(context.getBean(ReloadSubscriber.class), 2);
    }

    @Test
    void anInPlaceChangeOfAFactoryThatProducesAPrototypeSerDesRecreatesTheRegistries() throws Exception {
        devContext(true);
        MqttPayloadSerDesRegistry serDes = context.getBean(MqttPayloadSerDesRegistry.class);
        // the context holds no prototype: the change is found from the definition the registry was built from
        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(PrototypeSerDesFactory.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));
        assertNotSame(serDes, context.getBean(MqttPayloadSerDesRegistry.class));
        assertDeliveredOnce(context.getBean(ReloadSubscriber.class), 2);
    }

    @Test
    void anInPlaceChangeOfTheSuperclassOfAPrototypeSubscriberResubscribesOnANewInstance() throws Exception {
        PrototypeSubscriberBase.RECEIVED.clear();
        devContext(true);
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        String before = awaitPrototypeReceives("one");

        // the unannotated superclass of the prototype subscriber, whose construction-time state it holds, changes
        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(PrototypeSubscriberBase.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));

        assertNotSame(advice, context.getBean(MqttSubscriberAdvice.class), "the subscriptions restart for a prototype subscriber the context does not hold");
        String after = awaitPrototypeReceives("two");
        assertNotEquals(instance(before), instance(after), "the new subscription delivers to a new prototype instance");
        assertFalse(PrototypeSubscriberBase.RECEIVED.contains(instance(before) + ":two"), "the retired instance received nothing: " + PrototypeSubscriberBase.RECEIVED);
    }

    @Test
    void theFirstSubscriberDefinitionRegisteredInAnApplicationWithoutSubscribersSubscribes() throws Exception {
        Map<String, Object> properties = properties();
        properties.put("spec.name", NO_SUBSCRIBERS);
        properties.put("micronaut.dev.enabled", "true");
        context = ApplicationContext.builder()
            .properties(properties)
            .start();
        assertTrue(context.containsBean(reloader()));
        assertTrue(context.getActiveBeanRegistrations(MqttSubscriberAdvice.class).isEmpty(), "without a Topic method the context creates no subscriber advice");

        // a definition whose conditions fail subscribes nothing
        ((DefaultBeanContext) context).notifyDefinitionChange(List.of(), List.of(lateSubscriberDefinition()));
        assertTrue(context.getActiveBeanRegistrations(MqttSubscriberAdvice.class).isEmpty(), "a disabled subscriber creates no subscriber advice");

        // the launcher registers the definition of a subscriber added while the application runs
        LateSubscriber.added = true;
        try {
            BeanDefinition<LateSubscriber> definition = lateSubscriberDefinition();
            ((DefaultBeanContext) context).notifyDefinitionChange(List.of(), List.of(definition));

            assertEquals(1, context.getActiveBeanRegistrations(MqttSubscriberAdvice.class).size(), "the subscriber advice is created");
            // as at startup, every enabled subscriber advice is given the methods
            assertEquals(List.of(TOPIC), context.getBean(RecordingSubscriberAdvice.class).subscribed, "the second subscriber advice is given the methods");
            LateSubscriber subscriber = context.getBean(definition);
            waitForSubscription(subscriber.received);
            assertDeliveredOnce(subscriber.received, 2);
        } finally {
            LateSubscriber.added = false;
        }
    }

    @Test
    void aSubscriberDefinitionRegisteredWhileRunningResubscribes() throws Exception {
        devContext(true);
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        BeanDefinition<ReloadSubscriber> definition = context.getBeanDefinition(ReloadSubscriber.class);

        // the launcher swaps the definition of the subscriber for another of the same class
        ((DefaultBeanContext) context).notifyDefinitionChange(List.of(definition), List.of(definition));

        assertNotSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertDeliveredOnce(context.getBean(ReloadSubscriber.class), 4);
    }

    @Test
    void aDefinitionOfABeanThatIsBothASerDesAndABinderResubscribesOnce() throws Exception {
        devContext(true);
        BeanDefinition<LocaleSerDes> definition = context.getBeanDefinition(LocaleSerDes.class);
        int created = AdviceCreations.COUNT.get();

        ((DefaultBeanContext) context).notifyDefinitionChange(List.of(definition), List.of(definition));

        assertEquals(created + 1, AdviceCreations.COUNT.get(), "the subscriber advice was created again exactly once");
        assertDeliveredOnce(context.getBean(ReloadSubscriber.class), 2);
    }

    @Test
    void aContextThatDoesNotTrackBeanDependenciesKeepsTheSubscriptions() throws Exception {
        devContext(false);
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        ReloadSubscriber subscriber = context.getBean(ReloadSubscriber.class);
        assertTrue(context.containsBean(reloader()));

        context.publishEvent(classChange(Set.of(), List.of(new ClassChange(ReloadSubscriber.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));

        assertSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertSame(subscriber, context.getBean(ReloadSubscriber.class));
        assertDeliveredOnce(subscriber, 2);
    }

    @Test
    void outsideDevelopmentModeThereIsNoReloaderAndTheSameBeansKeepTheirSubscriptionsThroughClassChanges() throws Exception {
        context = ApplicationContext.builder()
            .properties(properties())
            .start();
        assertFalse(context.containsBean(reloader()));
        MqttSubscriberAdvice advice = context.getBean(MqttSubscriberAdvice.class);
        assertNull(trackedDefinitions(advice), "outside development mode the advice records no subscriber definition");
        MqttPayloadSerDesRegistry serDes = context.getBean(MqttPayloadSerDesRegistry.class);
        ReloadSubscriber subscriber = context.getBean(ReloadSubscriber.class);
        waitForSubscription(subscriber);

        context.publishEvent(classChange(Set.of(ReloadSubscriber.class.getClassLoader()),
            List.of(new ClassChange(ReloadSubscriber.class.getName(), ClassChange.Kind.MODIFIED)), ReloadStrategy.RELOAD));

        assertSame(advice, context.getBean(MqttSubscriberAdvice.class));
        assertSame(serDes, context.getBean(MqttPayloadSerDesRegistry.class));
        assertSame(subscriber, context.getBean(ReloadSubscriber.class));
        assertDeliveredOnce(subscriber, 2);
    }

    private void devContext(boolean track) throws InterruptedException {
        Map<String, Object> properties = properties();
        properties.put("micronaut.dev.enabled", "true");
        context = ApplicationContext.builder()
            .properties(properties)
            .beanDependencyTrackingEnabled(track)
            .start();
        waitForSubscription(context.getBean(ReloadSubscriber.class));
    }

    private static Map<String, Object> properties() {
        Map<String, Object> properties = new HashMap<>();
        properties.put("mqtt.client.server-uri", HiveMQBroker.serverUri());
        properties.put("mqtt.client.client-id", "reloader-" + UUID.randomUUID());
        properties.put("spec.name", SPEC);
        return properties;
    }

    /**
     * The subscription is acknowledged asynchronously: publishes until the subscriber receives one.
     */
    private void waitForSubscription(ReloadSubscriber subscriber) throws InterruptedException {
        waitForSubscription(subscriber.received);
    }

    private void waitForSubscription(List<String> received) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (received.stream().noneMatch(value -> value.startsWith("ready"))) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Timed out waiting for the subscription");
            }
            send("ready");
            Thread.sleep(200);
        }
        received.clear();
    }

    /**
     * Publishes a value to the prototype subscriber until an instance receives it.
     *
     * @return What the instance recorded: its number, a colon and the value
     */
    private String awaitPrototypeReceives(String value) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (true) {
            for (String received : PrototypeSubscriberBase.RECEIVED) {
                if (received.endsWith(":" + value)) {
                    return received;
                }
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Timed out waiting for the prototype subscriber to receive " + value + ": " + PrototypeSubscriberBase.RECEIVED);
            }
            send(PROTOTYPE_TOPIC, value);
            Thread.sleep(200);
        }
    }

    private static String instance(String received) {
        return received.substring(0, received.indexOf(':'));
    }

    /**
     * Publishes a greeting until the subscriber receives it as expected: the subscription is acknowledged
     * asynchronously, and is restarted by some of the changes.
     */
    private void awaitGreeting(GreetingSubscriber subscriber, String text, String expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!subscriber.received.contains(expected)) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Timed out waiting for " + expected + ": " + subscriber.received);
            }
            send(GREETING_TOPIC, text);
            Thread.sleep(200);
        }
    }

    private void sendAndAwait(ReloadSubscriber subscriber, String value) throws InterruptedException {
        send(value);
        awaitTrue(subscriber + " receives " + value, () -> subscriber.received.contains(value));
    }

    /**
     * Publishes the given number of messages once the new subscription is in place, and checks that each reaches the
     * subscriber once: a subscription of a previous subscriber advice left on the client would deliver it twice.
     */
    private void assertDeliveredOnce(ReloadSubscriber subscriber, int count) throws InterruptedException {
        waitForSubscription(subscriber);
        assertDeliveredOnce(subscriber.received, count);
    }

    private void assertDeliveredOnce(List<String> received, int count) throws InterruptedException {
        List<String> sent = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String value = "message-" + UUID.randomUUID();
            sent.add(value);
            send(value);
        }
        awaitTrue("the subscriber receives " + sent, () -> received.containsAll(sent));
        Thread.sleep(500);
        for (String value : sent) {
            assertEquals(1, received.stream().filter(value::equals).count(), value + " was delivered once: " + received);
        }
    }

    private ClassChangeEvent classChange(Set<ClassLoader> retired, List<ClassChange> changes, ReloadStrategy strategy) {
        return new ClassChangeEvent(this, retired, MqttReloaderTest.class.getClassLoader(), changes, strategy);
    }

    private static Class<?> reloader() throws ClassNotFoundException {
        return Class.forName(RELOADER);
    }

    /**
     * The subscriber definitions the advice records for the development reloader, null when it records none.
     */
    private static Object trackedDefinitions(AbstractMqttSubscriberAdvice<?> advice) throws ReflectiveOperationException {
        Field field = AbstractMqttSubscriberAdvice.class.getDeclaredField("processedDefinitions");
        field.setAccessible(true);
        return field.get(advice);
    }

    /**
     * A new instance of the compiled definition of {@link LateSubscriber}, which evaluates its conditions afresh, as
     * the launcher registers the definition of a class added while the application runs.
     */
    @SuppressWarnings("unchecked")
    private static BeanDefinition<LateSubscriber> lateSubscriberDefinition() throws ReflectiveOperationException {
        Class<?> type = Class.forName(MqttReloaderTest.class.getPackageName() + ".$MqttReloaderTest$LateSubscriber$Definition");
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return (BeanDefinition<LateSubscriber>) constructor.newInstance();
    }

    static void awaitTrue(String what, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Timed out waiting until " + what);
            }
            Thread.sleep(50);
        }
    }

    @MqttSubscriber
    @Requires(property = "spec.name", value = SPEC)
    static class ReloadSubscriber {
        final List<String> received = new CopyOnWriteArrayList<>();

        @Topic(TOPIC)
        void receive(String value) {
            received.add(value);
        }
    }

    @MqttPublisher
    @Requires(property = "spec.name", value = SPEC)
    interface ReloadPublisher {
        @Topic(TOPIC)
        void send(String value);
    }

    @Singleton
    @Requires(property = "spec.name", value = SPEC)
    static class LocaleSerDes implements MqttPayloadSerDes<Locale>, TypedMqttBinder<MqttBindingContext<?>, Locale> {
        @Override
        public Locale deserialize(byte[] payload, Argument<Locale> argument) {
            return payload == null ? null : Locale.forLanguageTag(new String(payload, StandardCharsets.UTF_8));
        }

        @Override
        public byte[] serialize(Locale data) {
            return data == null ? null : data.toLanguageTag().getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public boolean supports(Argument<Locale> type) {
            return type.getType() == Locale.class;
        }

        @Override
        public Argument<Locale> getArgumentType() {
            return Argument.of(Locale.class);
        }

        @Override
        public void bindTo(MqttBindingContext<?> context, Locale value, Argument<Locale> argument) {
            // the test only checks that a change of this binder restarts the subscriptions: it binds nothing
        }

        @Override
        public Optional<Locale> bindFrom(MqttBindingContext<?> context, ArgumentConversionContext<Locale> conversionContext) {
            return Optional.empty();
        }
    }

    /**
     * A subscriber of the payloads {@link GreetingSerDes} deserializes.
     */
    @MqttSubscriber
    @Requires(property = "spec.name", value = SPEC)
    static class GreetingSubscriber {
        final List<String> received = new CopyOnWriteArrayList<>();

        @Topic(GREETING_TOPIC)
        void receive(Greeting greeting) {
            received.add(greeting.text());
        }
    }

    /**
     * A subscriber that is disabled when the context starts: its definition is registered while it runs, as the
     * launcher registers that of a class added while the application runs.
     */
    @MqttSubscriber
    @Requires(property = "spec.name", value = NO_SUBSCRIBERS)
    @Requires(condition = LateSubscriber.Added.class)
    static class LateSubscriber {
        /**
         * Whether the class stands for one added while the application runs.
         */
        static volatile boolean added;

        final List<String> received = new CopyOnWriteArrayList<>();

        @Topic(TOPIC)
        void receive(String value) {
            received.add(value);
        }

        /**
         * Enables the subscriber once it stands for an added class.
         */
        static final class Added implements Condition {
            @Override
            public boolean matches(ConditionContext context) {
                return added;
            }
        }
    }

    record Greeting(String text) {
    }

    record Ping(String text) {
    }

    /**
     * The unannotated superclass of {@link PrototypeSubscriber}, which numbers each instance as it is built.
     */
    static class PrototypeSubscriberBase {
        static final AtomicInteger CREATED = new AtomicInteger();
        static final List<String> RECEIVED = new CopyOnWriteArrayList<>();

        final int instance = CREATED.incrementAndGet();
    }

    /**
     * A prototype subscriber, which the context does not hold, recording what each instance receives.
     */
    @MqttSubscriber
    @Prototype
    @Requires(property = "spec.name", value = SPEC)
    static class PrototypeSubscriber extends PrototypeSubscriberBase {
        @Topic(PROTOTYPE_TOPIC)
        void receive(String value) {
            RECEIVED.add(instance + ":" + value);
        }
    }

    /**
     * A second subscriber advice, as a second client module provides one, recording the topics it is given.
     */
    @Singleton
    @Requires(property = "spec.name", value = NO_SUBSCRIBERS)
    static class RecordingSubscriberAdvice extends AbstractMqttSubscriberAdvice<Object> {
        final List<String> subscribed = new CopyOnWriteArrayList<>();

        RecordingSubscriberAdvice(BeanContext beanContext, MqttBinderRegistry binderRegistry, MqttSubscriberExceptionHandler exceptionHandler) {
            super(beanContext, binderRegistry, exceptionHandler);
        }

        @Override
        public void subscribe(String[] topics, int[] qos, Consumer<MqttBindingContext<Object>> callback) {
            subscribed.addAll(List.of(topics));
        }

        @Override
        public void unsubscribe(Set<String> topics) {
            // it subscribed nothing on a client
        }
    }

    @Factory
    @Requires(property = "spec.name", value = SPEC)
    static class PrototypeSerDesFactory {
        @Prototype
        MqttPayloadSerDes<Ping> pingSerDes() {
            return new MqttPayloadSerDes<>() {
                @Override
                public Ping deserialize(byte[] payload, Argument<Ping> argument) {
                    return payload == null ? null : new Ping(new String(payload, StandardCharsets.UTF_8));
                }

                @Override
                public byte[] serialize(Ping data) {
                    return data == null ? null : data.text().getBytes(StandardCharsets.UTF_8);
                }

                @Override
                public boolean supports(Argument<Ping> type) {
                    return type.getType() == Ping.class;
                }
            };
        }
    }

    @Factory
    @Requires(property = "spec.name", value = SPEC)
    static class SerDesFactory {
        /**
         * What the factory method builds the serializer with: a test changes it to stand for an edit of the method.
         */
        static volatile String prefix = "before";

        @Singleton
        GreetingSerDes greetingSerDes() {
            return new GreetingSerDes(prefix);
        }
    }

    /**
     * Deserializes a greeting with the prefix it was built with.
     */
    static class GreetingSerDes implements MqttPayloadSerDes<Greeting> {
        private final String prefix;

        GreetingSerDes(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Greeting deserialize(byte[] payload, Argument<Greeting> argument) {
            return payload == null ? null : new Greeting(prefix + ":" + new String(payload, StandardCharsets.UTF_8));
        }

        @Override
        public byte[] serialize(Greeting data) {
            return data == null ? null : data.text().getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public boolean supports(Argument<Greeting> type) {
            return type.getType() == Greeting.class;
        }
    }

    @Singleton
    @Requires(property = "spec.name", value = SPEC)
    static class AdviceCreations implements BeanCreatedEventListener<MqttSubscriberAdvice> {
        static final AtomicInteger COUNT = new AtomicInteger();

        @Override
        public MqttSubscriberAdvice onCreated(BeanCreatedEvent<MqttSubscriberAdvice> event) {
            COUNT.incrementAndGet();
            return event.getBean();
        }
    }
}
