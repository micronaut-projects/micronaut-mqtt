package io.micronaut.mqtt.docs.consumer.acknowledge.`type`

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "AcknowledgeSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product")
  def send(data: Array[Byte]): Unit
// end::clazz[]
