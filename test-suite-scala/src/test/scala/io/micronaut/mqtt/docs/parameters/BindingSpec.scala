package io.micronaut.mqtt.docs.parameters

import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BindingSpec extends MqttTest:

  @Test
  def testDynamicBinding(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("message body".getBytes)
      productClient.send("product/a", "message body2".getBytes)
      productClient.send("product/b", "message body2".getBytes)
      // end::producer[]

      val received = Seq.fill(3)(receive())
      assertEquals(
        Seq("product" -> "message body", "product/a" -> "message body2", "product/b" -> "message body2"),
        received.map(message => message.topic -> message.body)
      )
    }
  }
