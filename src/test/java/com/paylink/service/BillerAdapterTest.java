package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
        assertEquals("REST_JSON_V2",
                adapter.inquire("REF-1", Map.of()).get("protocol"));
    }

    @Test
    void shouldSignElectroCoV2RequestsInPiasters() {
        ElectroCoAdapter adapter = new ElectroCoAdapter();

        Map<String, Object> inquiry = adapter.inquire(
                "METER-1", Map.of("amount", "123.45"));
        Map<String, Object> payment = adapter.pay(
                "METER-1", new BigDecimal("123.45"), Map.of());

        assertEquals(2, inquiry.get("apiVersion"));
        assertEquals(12345L, inquiry.get("dueAmountPiasters"));
        assertEquals(12345L, payment.get("amountPiasters"));
        assertTrue(inquiry.get("signature").toString().matches("[0-9a-f]{64}"));
        assertTrue(payment.get("signature").toString().matches("[0-9a-f]{64}"));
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
