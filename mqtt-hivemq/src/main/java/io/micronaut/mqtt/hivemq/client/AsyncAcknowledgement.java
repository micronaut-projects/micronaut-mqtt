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
package io.micronaut.mqtt.hivemq.client;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import io.micronaut.core.annotation.Internal;

import java.util.concurrent.CompletionStage;

/**
 * Acknowledges the messages of asynchronous subscribers.
 *
 * @since 4.3.0
 */
@Internal
public final class AsyncAcknowledgement {

    private AsyncAcknowledgement() {
    }

    /**
     * Acknowledges a message once its stage is complete, also if it failed. The broker isn't told about a QoS 0 message,
     * so there is no reason to keep that until the stage is complete, and it is acknowledged right away.
     *
     * @param qos         The QoS of the message
     * @param stage       The stage of the subscriber
     * @param acknowledge Acknowledges the message
     */
    public static void acknowledge(MqttQos qos, CompletionStage<?> stage, Runnable acknowledge) {
        if (qos == MqttQos.AT_MOST_ONCE) {
            acknowledge.run();
        } else {
            stage.whenComplete((result, failure) -> acknowledge.run());
        }
    }
}
