package io.micronaut.mqtt.docs.publisher.qos

import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PublisherQosSpec extends MqttTest:

  @Test
  def testQos(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("static".getBytes)
      productClient.send("per execution".getBytes, 1)

      val received = Seq.fill(2)(receive())
      assertEquals(Set("static" -> 2, "per execution" -> 1), received.map(m => m.body -> m.message.getQos).toSet)
    }
  }
