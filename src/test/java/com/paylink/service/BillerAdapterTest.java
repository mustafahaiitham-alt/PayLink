package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class BillerAdapterTest {

    @Test
    void shouldSelectElectroCoAdapter() {
        BillerAdapterFactory factory = new BillerAdapterFactory(
                List.of(new ElectroCoAdapter(),
                        new AquaCoAdapter(),
                        new TopUpNetAdapter()));

        BillerAdapter adapter = factory.getAdapter("electroco");

        assertEquals("ELECTROCO", adapter.supports());
        assertEquals("REST_V2",
                adapter.inquire("REF-1", Map.of()).get("protocol"));
    }

    @Test
    void shouldUseAquaSoapXmlProtocol() {
        AquaCoAdapter adapter = new AquaCoAdapter();

        Map<String, Object> result = adapter.pay(
                "REF-2", new BigDecimal("80.00"), Map.of());

        assertEquals("SOAP_XML", result.get("protocol"));
        assertEquals("COMPLETED", result.get("outcome"));
    }

    @Test
    void shouldRejectUnknownBiller() {
        BillerAdapterFactory factory = new BillerAdapterFactory(
                List.of(new ElectroCoAdapter()));

        assertThrows(
                IllegalArgumentException.class,
                () -> factory.getAdapter("UNKNOWN"));
    }

    @Test
    void shouldUseTopUpRestJsonProtocol() {
        TopUpNetAdapter adapter = new TopUpNetAdapter();

        Map<String, Object> result = adapter.inquire(
                "REF-3", Map.of());

        assertEquals("REST_JSON", result.get("protocol"));
    }
}
