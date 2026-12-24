package io.micronaut.mqtt.docs.serdes

import io.micronaut.core.`type`.Argument
import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProductInfoSerDesSpec extends MqttTest:

  @Test
  def testUsingACustomSerDes(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send(ProductInfo(Some("small"), 10L, true))
      productClient.send(ProductInfo(Some("medium"), 20L, true))
      productClient.send(ProductInfo(None, 30L, false))
      // end::producer[]

      val received = Seq.fill(3)(receive())
      assertEquals(Seq("small|10|true", "medium|20|true", "null|30|false"), received.map(_.body))

      val serDes = context.getBean(classOf[ProductInfoSerDes])
      assertEquals(
        Seq(ProductInfo(Some("small"), 10L, true), ProductInfo(Some("medium"), 20L, true), ProductInfo(None, 30L, false)),
        received.map(message => serDes.deserialize(message.message.getPayload, Argument.of(classOf[ProductInfo])))
      )
    }
  }
