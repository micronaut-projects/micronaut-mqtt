package io.micronaut.mqtt.docs.quickstart

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "QuickstartSpec")
// tag::clazz[]
@MqttPublisher // <1>
trait ProductClient:

  @Topic("product") // <2>
  def send(data: Array[Byte]): Unit // <3>
// end::clazz[]
