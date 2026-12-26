package io.micronaut.mqtt.docs.custom.annotation

// tag::imports[]
import io.micronaut.core.bind.annotation.Bindable

import scala.annotation.StaticAnnotation
// end::imports[]

// tag::clazz[]
@Bindable // <1>
class Correlation extends StaticAnnotation, java.lang.annotation.Annotation:

  override def annotationType(): Class[? <: java.lang.annotation.Annotation] = classOf[Correlation]
// end::clazz[]
