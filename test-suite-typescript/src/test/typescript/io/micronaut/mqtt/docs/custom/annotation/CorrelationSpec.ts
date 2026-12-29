import { Property } from "java:io.micronaut.context.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../../Eventually";
import { ProductClient } from "./ProductClient";
import { ProductListener } from "./ProductListener";

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "CorrelationSpec" })
export class CorrelationSpec {
    @Inject private readonly productClient!: ProductClient;

    @Inject private readonly productListener!: ProductListener;

    @Test
    async testUsingACustomAnnotationBinder(): Promise<void> {
        const { productClient, productListener } = this;
        const correlation = new TextEncoder();
        // tag::producer[]
        await productClient.send(correlation.encode("a"));
        await productClient.send(correlation.encode("b"));
        await productClient.send(correlation.encode("c"));
        // end::producer[]

        await eventually(() => productListener.messages.size === 3);
        Assertions.assertEquals("a,b,c", [...productListener.messages].sort().join());
    }
}
