package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class FeeCalculatorTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final FeeCalculator feeCalculator =
            new FeeCalculator(jdbcTemplate);

    @Test
    void shouldCalculateElectricityAndWaterFixedFees() {
        givenNoStoredConfiguration();

        assertEquals(new BigDecimal("2.50"),
                feeCalculator.calculateFee(
                        "ELECTROCO", new BigDecimal("100")));
        assertEquals(new BigDecimal("2.50"),
                feeCalculator.calculateFee(
                        "AQUACO", new BigDecimal("100")));
    }

    @Test
    void shouldCalculateMobilePercentageWithMinimumAndRounding() {
        givenNoStoredConfiguration();

        assertEquals(new BigDecimal("1.00"),
                feeCalculator.calculateFee(
                        "TOPUPNET", new BigDecimal("10.00")));
        assertEquals(new BigDecimal("1.50"),
                feeCalculator.calculateFee(
                        "TOPUPNET", new BigDecimal("100.00")));
    }

    @Test
    void shouldCalculateInternetFeeOnBothSidesOfThreshold() {
        givenNoStoredConfiguration();

        assertEquals(new BigDecimal("2.00"),
                feeCalculator.calculateFee(
                        "INTERNET", new BigDecimal("200.00")));
        assertEquals(new BigDecimal("4.00"),
                feeCalculator.calculateFee(
                        "INTERNET", new BigDecimal("200.01")));
    }

    @Test
    void shouldRejectInvalidAmount() {
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> feeCalculator.calculateFee("TOPUPNET", null));
    }

    @Test
    void shouldRejectUnknownBillerInsteadOfWaivingItsFee() {
        givenNoStoredConfiguration();

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> feeCalculator.calculateFee(
                "UNKNOWN", new BigDecimal("100.00")));
    }

    @Test
    void shouldCalculateFromConfiguredFixedFee() throws Exception {
        givenConfiguration("FIXED");
        ResultSet row = configuredRow("FIXED");
        when(row.getBigDecimal("fixed_amount"))
                .thenReturn(new BigDecimal("3.25"));
        mapConfiguredRow(row);

        assertEquals(new BigDecimal("3.25"),
                feeCalculator.calculateFee(
                        "ELECTROCO", new BigDecimal("30.00")));
    }

    @Test
    void shouldCalculateFromConfiguredPercentageAndMinimum()
            throws Exception {
        givenConfiguration("PERCENTAGE");
        ResultSet row = configuredRow("PERCENTAGE");
        when(row.getBigDecimal("percentage"))
                .thenReturn(new BigDecimal("0.015"));
        when(row.getBigDecimal("minimum_amount"))
                .thenReturn(new BigDecimal("1.00"));
        mapConfiguredRow(row);

        assertEquals(new BigDecimal("1.50"),
                feeCalculator.calculateFee(
                        "TOPUPNET", new BigDecimal("100.00")));
    }

    @Test
    void shouldCalculateConfiguredTierFeesAndPromotion()
            throws Exception {
        givenConfiguration("TIERED");
        ResultSet row = configuredRow("TIERED");
        when(row.getBigDecimal("threshold_amount"))
                .thenReturn(new BigDecimal("200.00"));
        when(row.getBigDecimal("below_threshold_fee"))
                .thenReturn(new BigDecimal("2.00"));
        when(row.getBigDecimal("above_threshold_fee"))
                .thenReturn(new BigDecimal("4.00"));
        mapConfiguredRow(row);
        assertEquals(new BigDecimal("2.00"),
                feeCalculator.calculateFee(
                        "INTERNET", new BigDecimal("200.00")));
        assertEquals(new BigDecimal("4.00"),
                feeCalculator.calculateFee(
                        "INTERNET", new BigDecimal("201.00")));

        givenConfiguration("FIXED");
        ResultSet promotionRow = configuredRow("FIXED");
        when(promotionRow.getTimestamp("promotion_start"))
                .thenReturn(Timestamp.valueOf(
                        LocalDateTime.now().minusMinutes(1)));
        when(promotionRow.getTimestamp("promotion_end"))
                .thenReturn(Timestamp.valueOf(
                        LocalDateTime.now().plusMinutes(1)));
        mapConfiguredRow(promotionRow);
        assertEquals(BigDecimal.ZERO,
                feeCalculator.calculateFee(
                        "ELECTROCO", new BigDecimal("10.00")));
    }

    @Test
    void shouldUpdateFeeAndPromotionConfiguration() {
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenReturn(1);

        feeCalculator.updateFee(
                "ELECTROCO", new BigDecimal("3.00"), null, null, "ADMIN");
        feeCalculator.setPromotion(
                "ELECTROCO",
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(1),
                "ADMIN");

        verify(jdbcTemplate, org.mockito.Mockito.times(4))
                .update(anyString(), any(Object[].class));
    }

    @Test
    void shouldRejectPromotionWithInvalidDateRange() {
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> feeCalculator.setPromotion(
                        "ELECTROCO",
                        LocalDateTime.now(),
                        LocalDateTime.now(),
                        "ADMIN"));
    }

    @SuppressWarnings("unchecked")
    private void givenNoStoredConfiguration() {
        when(jdbcTemplate.queryForObject(
                anyString(), any(RowMapper.class), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));
    }

    private void givenConfiguration(String feeType) {
        when(jdbcTemplate.queryForObject(
                anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<BigDecimal> mapper =
                            invocation.getArgument(1);
                    return mapper.mapRow(configuredRow(feeType), 0);
                });
    }

    private ResultSet configuredRow(String feeType) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getTimestamp("promotion_start")).thenReturn(null);
        when(row.getTimestamp("promotion_end")).thenReturn(null);
        when(row.getString("fee_type")).thenReturn(feeType);
        return row;
    }

    @SuppressWarnings("unchecked")
    private void mapConfiguredRow(ResultSet row) {
        when(jdbcTemplate.queryForObject(
                anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<BigDecimal> mapper =
                            invocation.getArgument(1);
                    return mapper.mapRow(row, 0);
                });
    }
}
