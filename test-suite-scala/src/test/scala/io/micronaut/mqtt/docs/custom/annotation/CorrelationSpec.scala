package io.micronaut.mqtt.docs.custom.annotation

import io.micronaut.core.convert.{ArgumentConversionContext, ConversionContext}
import io.micronaut.mqtt.docs.MqttTest
import io.micronaut.mqtt.v5.bind.MqttV5BindingContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CorrelationSpec extends MqttTest:

  @Test
  def testUsingACustomAnnotationBinder(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("a".getBytes)
      productClient.send("b".getBytes)
      productClient.send("c".getBytes)
      // end::producer[]

      val binder = context.getBean(classOf[CorrelationAnnotationBinder])
      val correlations = Seq.fill(3) {
        val bindingContext = MqttV5BindingContext(null, receive().message)
        val argument = ConversionContext.of(classOf[Array[Byte]]).asInstanceOf[ArgumentConversionContext[Object]]
        String(binder.bindFrom(bindingContext, argument).get.asInstanceOf[Array[Byte]])
      }
      assertEquals(Seq("a", "b", "c"), correlations)
    }
  }
