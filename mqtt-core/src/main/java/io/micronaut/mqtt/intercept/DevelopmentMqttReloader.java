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
package io.micronaut.mqtt.intercept;

import io.micronaut.context.BeanContext;
import io.micronaut.context.BeanRegistration;
import io.micronaut.context.Qualifier;
import io.micronaut.context.WatchableBeanContext;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.env.DevelopmentActive;
import io.micronaut.context.event.BeanCreatedEvent;
import io.micronaut.context.event.BeanCreatedEventListener;
import io.micronaut.context.event.BeanPreDestroyEvent;
import io.micronaut.context.event.BeanPreDestroyEventListener;
import io.micronaut.context.reload.ClassChange;
import io.micronaut.context.reload.ClassChangeEvent;
import io.micronaut.context.reload.ReloadStrategy;
import io.micronaut.context.watch.BeanDefinitionChange;
import io.micronaut.context.watch.BeanDefinitionWatcher;
import io.micronaut.context.watch.ClassChangeWatcher;
import io.micronaut.core.annotation.AnnotationMetadata;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.order.Ordered;
import io.micronaut.inject.BeanDefinition;
import io.micronaut.inject.BeanType;
import io.micronaut.inject.ExecutableMethod;
import io.micronaut.mqtt.annotation.MqttSubscriber;
import io.micronaut.mqtt.annotation.Topic;
import io.micronaut.mqtt.bind.MqttBinder;
import io.micronaut.mqtt.bind.MqttBinderRegistry;
import io.micronaut.mqtt.serdes.MqttPayloadSerDes;
import io.micronaut.mqtt.serdes.MqttPayloadSerDesRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Keeps the MQTT subscriptions, publishers and payload serializers in step with the code in development mode. It
 * exists only in development mode, so nothing of it is on the path of a message received or published. It serves
 * every client module, Paho v3 and v5 and HiveMQ, as they share the subscriber and publisher advice.
 *
 * <ul>
 *     <li>A definition of a subscriber bean, with {@link MqttSubscriber} on the class or on a method, registered or
 *     removed, or a subscriber class changed in place, restarts the subscriptions: the changed subscriber beans are
 *     recreated, then the subscriber advice, which unsubscribes its topics as it is destroyed.</li>
 *     <li>A {@link MqttPayloadSerDes} or {@link MqttBinder} definition, or a publisher client (a
 *     {@code MqttPublisher} of either protocol version), registered or removed, a class of one of them, of a registry,
 *     or of a factory that produces one, changed in place, or a class change applied in place that retires a
 *     classloader, recreates the payload serializer registry, the binder registry and the publisher advice, whose
 *     publisher state is cached by method. A bean of these that a change applied in place builds, a serializer that
 *     a changed factory method produces for one, is recreated first, so that the registries are built from the new
 *     bean rather than from the one built by the previous code. The beans that received them, the publisher clients
 *     and the subscriber advice among them, are destroyed with them, as the dependency graph records, and the
 *     subscriptions are restarted.</li>
 *     <li>The first subscriber definition registered in an application that had none, whose subscriber advice the
 *     context therefore never created, creates the advice and gives it the {@code Topic} methods of the new
 *     definitions, so that it subscribes them.</li>
 *     <li>A class change applied in place that touches none of these recreates nothing.</li>
 * </ul>
 *
 * <p>The context creates a recreated subscriber advice, or one destroyed as a dependent of a recreated bean, again at
 * once, and gives it the {@code Topic} methods it gave it at startup, so that it subscribes again, on the same client,
 * on top of the new beans.</p>
 *
 * <p>The subscriber advice is {@link AutoCloseable}, but nothing calls its {@code close()} as it is destroyed. In
 * development mode, where the client can outlive the advice, in place or kept across a restart, this reloader closes it
 * as it is destroyed, so that a subscription of a retired subscriber is removed before the new advice subscribes
 * afresh, and nothing of the retired subscriber stays reachable from the client. Outside development mode the advice is
 * destroyed as before, with the context, after which the client disconnects.</p>
 *
 * <p>A change that restarts the application is ignored: the new context subscribes again, and the advice of the one it
 * replaces is closed as it stops. The subscriber advice has no way to unsubscribe the topics of one bean, so a change
 * of one subscriber restarts all of them. Each bean is recreated through {@link WatchableBeanContext#recreate(Object)};
 * a context that does not track bean dependencies recreates nothing, and the subscriptions stay as they are until a
 * restart.</p>
 *
 * <p>The watches run after those of other modules. The reloader holds the context only, never an MQTT bean: a bean
 * that received one is a dependent of it, which recreating it would destroy along with its watches.</p>
 *
 * @author graemerocher
 * @since 4.3.0
 */
@Internal
@Context
@DevelopmentActive
final class DevelopmentMqttReloader implements BeanCreatedEventListener<AbstractMqttSubscriberAdvice<?>>, BeanPreDestroyEventListener<AbstractMqttSubscriberAdvice<?>> {

    private static final Logger LOG = LoggerFactory.getLogger(DevelopmentMqttReloader.class);

    /**
     * The beans that cache what they were built from: the payload serializer and binder registries, which hold the
     * beans registered when they were created, and the publisher advice, which caches the publisher state by method.
     */
    private static final List<Class<?>> REGISTRIES = List.of(MqttPayloadSerDesRegistry.class, MqttBinderRegistry.class, AbstractMqttIntroductionAdvice.class);

    /**
     * The types of a class whose change makes the registries stale.
     */
    private static final List<Class<?>> REGISTERED_TYPES = List.of(MqttPayloadSerDes.class, MqttPayloadSerDesRegistry.class, MqttBinder.class, MqttBinderRegistry.class);

    /**
     * The stereotypes of a subscriber, on the class or a method.
     */
    private static final List<Class<? extends Annotation>> LISTENER_STEREOTYPES = List.of(MqttSubscriber.class);

    /**
     * The stereotypes of a publisher client, of either protocol version.
     */
    private static final List<Class<? extends Annotation>> CLIENTS = List.of(io.micronaut.mqtt.annotation.v3.MqttPublisher.class,
        io.micronaut.mqtt.annotation.v5.MqttPublisher.class);

    /**
     * The subscriber beans: a {@link MqttSubscriber} on the class, or on an executable method.
     */
    private static final Qualifier<Object> LISTENERS = new ListenerQualifier();

    /**
     * The beans the registries are built from: the payload serializers, the binders, their registries and the
     * publisher clients.
     */
    private static final Qualifier<Object> REGISTERED = new RegisteredQualifier();

    private final BeanContext beanContext;

    /**
     * @param beanContext The context, watched when it can be
     */
    DevelopmentMqttReloader(BeanContext beanContext) {
        this.beanContext = beanContext;
        if (beanContext instanceof WatchableBeanContext watchable) {
            watchable.definitions().qualifier(LISTENERS).watch(new ListenerDefinitionsWatcher());
            // one watch, so that a bean that is several of these, such as a serializer that is a binder too, restarts once
            watchable.definitions().qualifier(REGISTERED).watch(new RegistryDefinitionsWatcher());
            watchable.classChanges().watch(new ClassWatcher());
        }
    }

    /**
     * Has a subscriber advice record the subscriber definitions it is given, which a class changed in place is matched
     * against, a prototype subscriber included. It is created before the context gives it its methods. Outside
     * development mode this reloader does not exist, and the advice records nothing.
     *
     * @param event The event
     * @return The advice
     */
    @Override
    public AbstractMqttSubscriberAdvice<?> onCreated(BeanCreatedEvent<AbstractMqttSubscriberAdvice<?>> event) {
        AbstractMqttSubscriberAdvice<?> advice = event.getBean();
        advice.trackProcessedDefinitions();
        return advice;
    }

    /**
     * Unsubscribes the topics of a subscriber advice as it is destroyed, recreated in place or stopped with its
     * context, so that the client, which can outlive it, keeps no subscription of it.
     *
     * @param event The event
     * @return The advice
     */
    @Override
    public AbstractMqttSubscriberAdvice<?> onPreDestroy(BeanPreDestroyEvent<AbstractMqttSubscriberAdvice<?>> event) {
        AbstractMqttSubscriberAdvice<?> advice = event.getBean();
        try {
            advice.close();
        } catch (Exception e) {
            // the client modules wait for the broker to acknowledge the removal: a failure means the client may still
            // deliver to the retired subscriber, until a change under mqtt.client releases it
            LOG.warn("Failed to unsubscribe the topics of {}: the MQTT client may deliver messages to a retired subscriber until it is reconnected", advice, e);
        }
        return advice;
    }

    private void onClassChange(ClassChangeEvent change) {
        if (change.strategy() == ReloadStrategy.RESTART) {
            // the new context subscribes again, and the advice of the one it replaces is closed as it stops
            return;
        }
        if (!change.retiredLoaders().isEmpty()) {
            restartSubscriptions(true, List.of(), List.of(), "a reload retired a classloader");
            return;
        }
        List<String> listeners = new ArrayList<>();
        List<Object> registered = new ArrayList<>();
        boolean classesTouchRegistries = collectChangedClasses(change, listeners);
        boolean beansTouchRegistries = collectChangedBeans(change, listeners, registered);
        boolean registries = classesTouchRegistries || beansTouchRegistries;
        // a change that touches none of these needs nothing: a module that recreated a bean the subscriber advice
        // received destroyed the advice with it, and the context created it again and subscribed again
        if (registries || !listeners.isEmpty()) {
            restartSubscriptions(registries, listeners, registered, registries ? "a payload serializer, a binder or an MQTT publisher changed" : listeners + " changed");
        }
    }

    /**
     * Adds the changed classes that are subscribers, as the new classloader defines them.
     *
     * @param change The change
     * @param listeners The subscriber classes, added to
     * @return Whether a changed class is one the registries are built from, or an MQTT publisher
     */
    private static boolean collectChangedClasses(ClassChangeEvent change, List<String> listeners) {
        boolean registries = false;
        for (ClassChange classChange : change.changes()) {
            String className = classChange.className();
            Class<?> type = load(className, change.newLoader());
            if (isListener(type)) {
                listeners.add(className);
            }
            if (isRegisteredOrClient(type)) {
                registries = true;
            }
        }
        return registries;
    }

    /**
     * Adds the subscriber beans and the beans the registries are built from that the change touches, as their
     * definitions were when the context was compiled: a change applied in place leaves the definitions as they were.
     * The subscribers are the definitions the subscriber advice was given, the publisher clients the beans the context
     * holds, and the payload serializers, binders and registries the definitions of their types, so that no condition
     * of an unrelated definition is evaluated: the context caches a condition that fails, and evaluating one of an
     * unrelated bean whose {@code @Requires(beans = ...)} fails only until its bean is registered would disable it for
     * good. The definitions find a subscriber, serializer or binder that is not a singleton, such as a prototype, which
     * the recreated advice or registries receive afresh; a singleton serializer or binder is recreated first.
     *
     * @param change The change
     * @param listeners The subscriber classes, added to
     * @param registered The beans the registries are built from that the change built, added to
     * @return Whether a bean the change touches is one the registries are built from, or an MQTT publisher
     */
    private boolean collectChangedBeans(ClassChangeEvent change, List<String> listeners, List<Object> registered) {
        collectChangedListeners(change, listeners);
        boolean registries = collectChangedRegisteredBeans(change, registered);
        return registries || affectsRegisteredDefinition(change);
    }

    /**
     * Adds the subscribers that the change touches among the definitions the active subscriber advice was given, a
     * prototype subscriber included.
     *
     * @param change The change
     * @param listeners The subscriber classes, added to
     */
    @SuppressWarnings("rawtypes")
    private void collectChangedListeners(ClassChangeEvent change, List<String> listeners) {
        for (BeanRegistration<AbstractMqttSubscriberAdvice> registration : beanContext.getActiveBeanRegistrations(AbstractMqttSubscriberAdvice.class)) {
            AbstractMqttSubscriberAdvice<?> advice = registration.bean();
            for (BeanDefinition<?> definition : advice.processedDefinitions()) {
                String beanType = definition.getBeanType().getName();
                if (!listeners.contains(beanType) && change.affectsDefinition(definition)) {
                    listeners.add(beanType);
                }
            }
        }
    }

    /**
     * Adds the singletons the registries are built from, and the publisher clients, that the change touches.
     *
     * @param change The change
     * @param registered The beans, added to
     * @return Whether one was found
     */
    private boolean collectChangedRegisteredBeans(ClassChangeEvent change, List<Object> registered) {
        boolean found = false;
        for (BeanRegistration<?> registration : beanContext.getActiveBeanRegistrations(REGISTERED)) {
            if (change.affectsDefinition(registration.getBeanDefinition())) {
                found = true;
                add(registered, registration.bean());
            }
        }
        return found;
    }

    /**
     * Whether the change touches a definition of a payload serializer, a binder or a registry, one that is not a
     * singleton included.
     *
     * @param change The change
     * @return Whether it does
     */
    private boolean affectsRegisteredDefinition(ClassChangeEvent change) {
        for (Class<?> type : REGISTERED_TYPES) {
            for (BeanDefinition<?> definition : beanContext.getBeanDefinitions(type)) {
                if (change.affectsDefinition(definition)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Class<?> load(String className, ClassLoader loader) {
        try {
            return Class.forName(className, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            // removed, or not loadable on its own: nothing of the new generation is built from it
            return null;
        }
    }

    private static boolean isListener(Class<?> type) {
        if (type == null) {
            return false;
        }
        if (hasAnnotation(type.getAnnotations(), MqttSubscriber.class)) {
            return true;
        }
        try {
            for (Method method : type.getMethods()) {
                if (hasAnnotation(method.getAnnotations(), MqttSubscriber.class)) {
                    return true;
                }
            }
        } catch (LinkageError e) {
            // a method signature that does not resolve: the class cannot be a working subscriber
        }
        return false;
    }

    private static boolean isRegisteredOrClient(Class<?> type) {
        if (type == null) {
            return false;
        }
        for (Class<?> registeredType : REGISTERED_TYPES) {
            if (registeredType.isAssignableFrom(type)) {
                return true;
            }
        }
        for (Class<? extends Annotation> client : CLIENTS) {
            if (hasAnnotation(type.getAnnotations(), client)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether an annotation is present, or is the stereotype of one that is.
     */
    private static boolean hasAnnotation(Annotation[] annotations, Class<? extends Annotation> wanted) {
        for (Annotation annotation : annotations) {
            Class<? extends Annotation> annotationType = annotation.annotationType();
            if (annotationType == wanted || annotationType.isAnnotationPresent(wanted)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a bean is one the registries are built from: a payload serializer, a binder, a registry of them, or a
     * publisher client.
     */
    private static boolean isRegisteredBean(BeanType<?> candidate) {
        Class<?> beanType = candidate.getBeanType();
        for (Class<?> registeredType : REGISTERED_TYPES) {
            if (registeredType.isAssignableFrom(beanType)) {
                return true;
            }
        }
        AnnotationMetadata metadata = candidate.getAnnotationMetadata();
        for (Class<? extends Annotation> client : CLIENTS) {
            if (metadata.hasStereotype(client)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Recreates what changed and the subscriber advice, which unsubscribes its topics as it is destroyed. The context
     * creates the advice again at once and gives it the {@code Topic} methods, as at startup, so that it subscribes
     * again on top of the new beans. Nothing is created that was not created already, but for the subscriber beans
     * the advice resolves.
     *
     * @param registries Whether to recreate the payload serializer and binder registries and the publisher advice, and
     * the beans that received them
     * @param listeners The subscriber classes that changed, whose beans are recreated
     * @param registered The beans the registries are built from that changed, recreated before the registries
     * @param reason Why, for the log
     */
    private void restartSubscriptions(boolean registries, List<String> listeners, List<Object> registered, String reason) {
        if (!(beanContext instanceof WatchableBeanContext context)) {
            return;
        }
        // taken first: recreating one destroys the beans that received it, as the graph records them. The subscriber
        // beans go first, as the advice subscribes again as soon as it is recreated, on the subscriber beans it finds
        // then; it goes last, recreated already, and so skipped, when a registry it received was
        List<Object> beans = new ArrayList<>();
        if (!listeners.isEmpty()) {
            addListenerBeans(beans, listeners);
        }
        // a registry injects the singleton it was built from: the changed ones are replaced before it is
        for (Object bean : registered) {
            add(beans, bean);
        }
        if (registries) {
            addRegistryBeans(beans);
        }
        for (BeanRegistration<AbstractMqttSubscriberAdvice> registration : beanContext.getActiveBeanRegistrations(AbstractMqttSubscriberAdvice.class)) {
            add(beans, registration.bean());
        }
        if (beans.isEmpty()) {
            return;
        }
        LOG.debug("Restarting the MQTT subscriptions: {}", reason);
        for (Object bean : beans) {
            // false for a bean destroyed with one recreated before it, and for all of them in a context that does
            // not track bean dependencies: they are kept, and the subscriptions stay until a restart
            context.recreate(bean);
        }
    }

    /**
     * Takes the subscriber beans of the changed subscriber classes.
     *
     * @param beans The beans to recreate, added to
     * @param listeners The subscriber classes that changed
     */
    private void addListenerBeans(List<Object> beans, List<String> listeners) {
        Set<String> names = new HashSet<>(listeners);
        for (BeanRegistration<?> registration : beanContext.getActiveBeanRegistrations(LISTENERS)) {
            if (names.contains(registration.getBeanDefinition().getBeanType().getName())) {
                add(beans, registration.bean());
            }
        }
    }

    /**
     * Takes the payload serializer and binder registries and the publisher advice.
     *
     * @param beans The beans to recreate, added to
     */
    private void addRegistryBeans(List<Object> beans) {
        for (Class<?> type : REGISTRIES) {
            for (BeanRegistration<?> registration : beanContext.getActiveBeanRegistrations(type)) {
                add(beans, registration.bean());
            }
        }
    }

    private static void add(List<Object> beans, Object bean) {
        for (Object taken : beans) {
            if (taken == bean) {
                return;
            }
        }
        beans.add(bean);
    }

    /**
     * Creates the subscriber advice, which the context creates at startup only when a bean has a {@code Topic} method,
     * and gives it the {@code Topic} methods of the subscriber definitions registered, as the context gives it those
     * of the beans it has at startup. As at startup, every enabled subscriber advice is given each method. A later
     * change restarts the subscriptions as it would have. A definition whose conditions fail is skipped, as the
     * context skips it at startup: only the conditions of these subscriber definitions are evaluated.
     *
     * @param added The subscriber definitions registered
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void subscribeFirst(Collection<BeanDefinition<Object>> added) {
        List<TopicMethod> methods = topicMethods(added);
        if (methods.isEmpty()) {
            return;
        }
        Collection<AbstractMqttSubscriberAdvice> advices = beanContext.getBeansOfType(AbstractMqttSubscriberAdvice.class);
        if (advices.isEmpty()) {
            // no client module provides one
            return;
        }
        LOG.debug("Subscribing the first MQTT subscribers: {}", names(added));
        for (AbstractMqttSubscriberAdvice<?> advice : advices) {
            for (TopicMethod method : methods) {
                advice.process(method.definition(), method.method());
            }
        }
    }

    /**
     * The {@code Topic} methods of the enabled definitions.
     *
     * @param definitions The definitions
     * @return The methods
     */
    private List<TopicMethod> topicMethods(Collection<BeanDefinition<Object>> definitions) {
        List<TopicMethod> methods = new ArrayList<>();
        for (BeanDefinition<Object> definition : definitions) {
            if (!definition.isEnabled(beanContext)) {
                continue;
            }
            for (ExecutableMethod<Object, ?> method : definition.getExecutableMethods()) {
                if (method.hasStereotype(Topic.class)) {
                    methods.add(new TopicMethod(definition, method));
                }
            }
        }
        return methods;
    }

    private static List<String> names(Collection<? extends BeanDefinition<?>> definitions) {
        List<String> names = new ArrayList<>();
        for (BeanDefinition<?> definition : definitions) {
            names.add(definition.getBeanType().getName());
        }
        return names;
    }

    private static List<String> names(BeanDefinitionChange<?> change) {
        List<String> changed = new ArrayList<>();
        for (BeanDefinition<?> definition : change.removed()) {
            changed.add(definition.getBeanType().getName());
        }
        for (BeanDefinition<?> definition : change.added()) {
            changed.add(definition.getBeanType().getName());
        }
        return changed;
    }

    private static boolean ignored(BeanDefinitionChange<?> change) {
        return change.initial() || (change.added().isEmpty() && change.removed().isEmpty());
    }

    /**
     * Restarts the subscriptions when a subscriber definition is registered or removed. The first batch is what the
     * subscriber advice was given at startup.
     */
    private final class ListenerDefinitionsWatcher implements BeanDefinitionWatcher<Object>, Ordered {
        @Override
        public void onChange(BeanDefinitionChange<Object> change) {
            if (ignored(change)) {
                return;
            }
            if (beanContext.getActiveBeanRegistrations(AbstractMqttSubscriberAdvice.class).isEmpty()) {
                // the application started without a subscriber: the context never created the advice
                subscribeFirst(change.added());
            } else {
                restartSubscriptions(false, names(change), List.of(), "subscriber definitions changed");
            }
        }

        @Override
        public int getOrder() {
            return Ordered.LOWEST_PRECEDENCE;
        }
    }

    /**
     * Selects the subscriber beans, whether the stereotype is on the class or only on a method. The class metadata of
     * a bean is read first, which needs nothing loaded. The methods are read only for a bean that requires method
     * processing, as a bean whose methods the subscriber advice receives does; that skips the executable methods of
     * every other bean, and the class that holds them. A reference, which has no methods to read, is kept when it
     * requires method processing.
     */
    private static final class ListenerQualifier implements Qualifier<Object> {
        @Override
        public <B extends BeanType<Object>> Stream<B> reduce(Class<Object> beanType, Stream<B> candidates) {
            return candidates.filter(ListenerQualifier::isListenerBean);
        }

        @Override
        public boolean doesQualify(Class<Object> beanType, BeanType<Object> candidate) {
            return isListenerBean(candidate);
        }

        private static boolean isListenerBean(BeanType<?> candidate) {
            if (hasStereotype(candidate.getAnnotationMetadata())) {
                return true;
            }
            if (!candidate.requiresMethodProcessing()) {
                return false;
            }
            if (!(candidate instanceof BeanDefinition<?> definition)) {
                return true;
            }
            for (ExecutableMethod<?, ?> method : definition.getExecutableMethods()) {
                if (hasStereotype(method.getAnnotationMetadata())) {
                    return true;
                }
            }
            return false;
        }

        private static boolean hasStereotype(AnnotationMetadata metadata) {
            for (Class<? extends Annotation> stereotype : LISTENER_STEREOTYPES) {
                if (metadata.hasStereotype(stereotype)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public String toString() {
            return "subscribers";
        }
    }

    /**
     * Selects the beans the registries are built from: a payload serializer, a binder, a registry of them, or a
     * publisher client.
     */
    private static final class RegisteredQualifier implements Qualifier<Object> {
        @Override
        public <B extends BeanType<Object>> Stream<B> reduce(Class<Object> beanType, Stream<B> candidates) {
            return candidates.filter(DevelopmentMqttReloader::isRegisteredBean);
        }

        @Override
        public boolean doesQualify(Class<Object> beanType, BeanType<Object> candidate) {
            return isRegisteredBean(candidate);
        }

        @Override
        public String toString() {
            return "payload serializers, binders and publishers";
        }
    }

    /**
     * Recreates the registries when a payload serializer, binder, registry or publisher client definition is
     * registered or removed. The first batch is what they were built from.
     */
    private final class RegistryDefinitionsWatcher implements BeanDefinitionWatcher<Object>, Ordered {
        @Override
        public void onChange(BeanDefinitionChange<Object> change) {
            if (!ignored(change)) {
                restartSubscriptions(true, List.of(), List.of(), names(change) + " registered or removed");
            }
        }

        @Override
        public int getOrder() {
            return Ordered.LOWEST_PRECEDENCE;
        }
    }

    /**
     * Follows a class change applied in place.
     */
    private final class ClassWatcher implements ClassChangeWatcher, Ordered {
        @Override
        public void onChange(ClassChangeEvent change) {
            onClassChange(change);
        }

        @Override
        public int getOrder() {
            return Ordered.LOWEST_PRECEDENCE;
        }
    }

    /**
     * A {@code Topic} method and the definition it belongs to.
     *
     * @param definition The definition
     * @param method The method
     */
    private record TopicMethod(BeanDefinition<Object> definition, ExecutableMethod<Object, ?> method) {
    }

}
