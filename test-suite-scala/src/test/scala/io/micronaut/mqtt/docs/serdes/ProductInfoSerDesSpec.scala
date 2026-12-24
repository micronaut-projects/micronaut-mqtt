package io.micronaut.mqtt.docs.serdes

import io.micronaut.core.`type`.Argument
import io.micronaut.mqtt.docs.MqttTest
import io.micronaut.mqtt.serdes.MqttPayloadSerDesRegistry
import org.junit.jupiter.api.Assertions.{assertEquals, assertSame, assertTrue}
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
      assertEquals(Seq("10|true|small", "20|true|medium", "30|false"), received.map(_.body))

      val serDes = context.getBean(classOf[ProductInfoSerDes])
      assertEquals(
        Seq(ProductInfo(Some("small"), 10L, true), ProductInfo(Some("medium"), 20L, true), ProductInfo(None, 30L, false)),
        received.map(message => serDes.deserialize(message.message.getPayload, Argument.of(classOf[ProductInfo])))
      )
    }
  }

  @Test
  def testOnlyTheProductTypeUsesTheCustomSerDes(): Unit = withApplication { context =>
    val registry = context.getBean(classOf[MqttPayloadSerDesRegistry])
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    assertSame(serDes, registry.findSerdes(Argument.of(classOf[ProductInfo])).get)
    assertTrue(registry.findSerdes(Argument.of(classOf[Object])).filter(_ == serDes).isEmpty)
  }

  @Test
  def testSizesAreKeptAsTheyAre(): Unit = withApplication { context =>
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    for size <- List(None, Some(""), Some("null"), Some("a|b")) do
      val productInfo = ProductInfo(size, 10L, true)
      assertEquals(productInfo, serDes.deserialize(serDes.serialize(productInfo), Argument.of(classOf[ProductInfo])))
  }
