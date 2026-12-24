import { ApplicationContext } from "java:io.micronaut.context";
import { Property } from "java:io.micronaut.context.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../Eventually";
import { ProductClient } from "./ProductClient";
import { ProductListener } from "./ProductListener";

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "QuickstartSpec" })
export class QuickstartSpec {
    @Inject private readonly applicationContext!: ApplicationContext;

    @Inject private readonly productListener!: ProductListener;

    @Test
    async testProductClientAndListener(): Promise<void> {
        const { applicationContext, productListener } = this;
        // tag::producer[]
        const productClient = applicationContext.getBean(ProductClient);
        await productClient.send(new TextEncoder().encode("quickstart"));
        // end::producer[]

        await eventually(() => productListener.messageLengths.length === 1);
        Assertions.assertEquals("quickstart", productListener.messageLengths[0]);
    }
}
