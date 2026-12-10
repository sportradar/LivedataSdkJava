package com.sportradar.livedata.sdk.di;

import org.junit.jupiter.api.Test;

import jakarta.xml.bind.JAXBContext;

import static org.assertj.core.api.Assertions.assertThat;


/**
 * Contains unit tests for the
 */
class JaxbContextProviderTest {

    private final JaxbContextProvider provider = new JaxbContextProvider();

    @Test
    void jaxbContextIsConstructed() {
        JAXBContext context = provider.get();
        assertThat(context).isNotNull();
    }
}
