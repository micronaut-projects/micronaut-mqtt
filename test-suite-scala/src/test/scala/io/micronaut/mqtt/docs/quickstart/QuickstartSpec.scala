package io.micronaut.mqtt.docs.quickstart

import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QuickstartSpec extends MqttTest:

  @Test
  def testProductClient(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("quickstart".getBytes)
      // end::producer[]

      val received = receive()
      assertEquals("product", received.topic)
      assertEquals("quickstart", received.body)
    }
  }
