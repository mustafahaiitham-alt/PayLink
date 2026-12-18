package com.paylink.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AdminReportService {

    private final JdbcTemplate jdbcTemplate;

    public AdminReportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> getDailyTotals() {
        Map<String, Object> result = new HashMap<>();
        result.put("totals", jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS payments, "
                        + "COALESCE(SUM(fee), 0) AS fees_earned, "
                        + "COUNT(*) FILTER (WHERE status IN "
                        + "('FAILED', 'REFUNDED', 'REJECTED')) AS failures "
                        + "FROM payments WHERE created_at::date = CURRENT_DATE"));
        result.put("commissions_paid", jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(commission_amount), 0) "
                        + "FROM agent_commissions "
                        + "WHERE created_at::date = CURRENT_DATE",
                java.math.BigDecimal.class));
        List<Map<String, Object>> failuresByBiller =
                jdbcTemplate.queryForList(
                        "SELECT biller_code, COUNT(*) AS failures "
                                + "FROM payments WHERE created_at::date = "
                                + "CURRENT_DATE AND status IN "
                                + "('FAILED', 'REFUNDED', 'REJECTED') "
                                + "GROUP BY biller_code ORDER BY biller_code");
        result.put("failures_by_biller", failuresByBiller);
        return result;
    }
}
