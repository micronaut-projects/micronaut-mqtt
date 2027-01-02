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

import io.micronaut.mqtt.annotation.Topic;

import java.util.concurrent.CompletableFuture;

public interface AsyncSubscriberClient {

    @Topic("test/async/request")
    void request(String body);

    @Topic("test/async/reply")
    CompletableFuture<Void> reply(String body);

    @Topic(value = "test/async/pending", qos = 1)
    void pending(String body);

    @Topic(value = "test/async/pending", qos = 0)
    void pendingAtMostOnce(String body);

    @Topic(value = "test/async/manual", qos = 1)
    void manual(String body);
}
