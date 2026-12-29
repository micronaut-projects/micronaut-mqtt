package io.micronaut.mqtt.docs.consumer.acknowledge.`type`

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.messaging.Acknowledgement
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.atomic.AtomicInteger
// end::imports[]

@Requires(property = "spec.name", value = "AcknowledgeSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messageCount = AtomicInteger()

  @Topic("product")
  def receive(data: Array[Byte], acknowledgement: Acknowledgement): Unit = // <1>
    messageCount.incrementAndGet()
    acknowledgement.ack() // <2>
// end::clazz[]
