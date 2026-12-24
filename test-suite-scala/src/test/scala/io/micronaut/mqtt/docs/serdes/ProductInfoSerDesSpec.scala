package io.micronaut.mqtt.docs.serdes

import io.micronaut.core.`type`.Argument
import io.micronaut.mqtt.docs.MqttTest
import io.micronaut.mqtt.serdes.MqttPayloadSerDesRegistry
import org.junit.jupiter.api.Assertions.{assertEquals, assertNull, assertSame, assertThrows, assertTrue}
import org.junit.jupiter.api.Test

import java.nio.charset.StandardCharsets.UTF_8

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

  @Test
  def testOnlyTheProductTypeUsesTheCustomSerDes(): Unit = withApplication { context =>
    val registry = context.getBean(classOf[MqttPayloadSerDesRegistry])
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    assertSame(serDes, registry.findSerdes(Argument.of(classOf[ProductInfo])).get)
    assertTrue(registry.findSerdes(Argument.of(classOf[Object])).filter(_ == serDes).isEmpty)
  }

  @Test
  def testUsesTheFormatOfTheOtherLanguages(): Unit = withApplication { context =>
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    val bodies = Map("small|10|true" -> Some("small"), "null|10|true" -> None, "|10|true" -> Some(""))
    for (body, size) <- bodies do
      val productInfo = ProductInfo(size, 10L, true)
      assertEquals(body, String(serDes.serialize(productInfo), UTF_8))
      assertEquals(productInfo, serDes.deserialize(body.getBytes(UTF_8), Argument.of(classOf[ProductInfo])))
  }

  @Test
  def testRejectsSizesTheFormatCannotRepresent(): Unit = withApplication { context =>
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    for size <- List("null", "a|b") do
      assertThrows(classOf[IllegalArgumentException], () => serDes.serialize(ProductInfo(Some(size), 10L, true)))
  }

  @Test
  def testRejectsAFourthField(): Unit = withApplication { context =>
    val serDes = context.getBean(classOf[ProductInfoSerDes])
    assertNull(serDes.deserialize("small|10|true|".getBytes(UTF_8), Argument.of(classOf[ProductInfo])))
  }
