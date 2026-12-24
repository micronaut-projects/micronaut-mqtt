package io.micronaut.mqtt.docs.custom.`type`

import io.micronaut.core.convert.ConversionContext
import io.micronaut.mqtt.docs.MqttTest
import io.micronaut.mqtt.v5.bind.MqttV5BindingContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProductInfoSpec extends MqttTest:

  @Test
  def testUsingACustomTypeBinder(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("body".getBytes, ProductInfo(Some("small"), 10L, true))
      productClient.send("body2".getBytes, ProductInfo(Some("medium"), 20L, true))
      productClient.send("body3".getBytes, ProductInfo(None, 30L, true))
      // end::producer[]

      val binder = context.getBean(classOf[ProductInfoTypeBinder])
      val received = Seq.fill(3) {
        binder.bindFrom(MqttV5BindingContext(null, receive().message), ConversionContext.of(classOf[ProductInfo])).get
      }
      assertEquals(
        Seq(ProductInfo(Some("small"), 10L, true), ProductInfo(Some("medium"), 20L, true), ProductInfo(None, 30L, true)),
        received
      )
    }
  }
