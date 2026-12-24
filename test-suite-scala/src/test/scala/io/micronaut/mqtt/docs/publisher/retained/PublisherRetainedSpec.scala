package io.micronaut.mqtt.docs.publisher.retained

import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PublisherRetainedSpec extends MqttTest:

  @Test
  def testRetained(): Unit = withApplication { context =>
    val productClient = context.getBean(classOf[ProductClient])
    try
      productClient.send("retained".getBytes)
      productClient.send("not retained".getBytes, false)

      // The broker keeps only the retained message for a new subscriber
      withSubscription(context) { receive =>
        val received = receive()
        assertEquals("retained", received.body)
        assertEquals(true, received.message.isRetained)
      }
    finally
      productClient.send(Array.empty[Byte], true) // an empty message removes the retained one
  }
