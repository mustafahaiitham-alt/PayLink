package com.paylink.service;

import com.paylink.entity.Biller;
import com.paylink.entity.BillerService;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class BillerCatalogService {

    private final JdbcTemplate jdbcTemplate;

    public BillerCatalogService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Biller> listBillers() {
        return jdbcTemplate.query(
                "SELECT * FROM billers ORDER BY name",
                (rs, rowNum) -> {
                    Biller biller = new Biller();
                    biller.setId(rs.getLong("id"));
                    biller.setCode(rs.getString("code"));
                    biller.setName(rs.getString("name"));
                    biller.setAdapterType(rs.getString("adapter_type"));
                    biller.setBaseUrl(rs.getString("base_url"));
                    biller.setStatus(rs.getString("status"));
                    biller.setCreatedAt(rs.getTimestamp("created_at")
                            .toLocalDateTime());
                    biller.setUpdatedAt(rs.getTimestamp("updated_at")
                            .toLocalDateTime());
                    return biller;
                });
    }

    public Biller addBiller(String code, String name, String adapterType,
                            String baseUrl, String performedBy) {
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        Biller biller = jdbcTemplate.queryForObject(
                "INSERT INTO billers "
                        + "(code, name, adapter_type, base_url) "
                        + "VALUES (?, ?, ?, ?) "
                        + "RETURNING id, code, name, adapter_type, base_url, "
                        + "status, created_at, updated_at",
                (rs, rowNum) -> {
                    Biller result = new Biller();
                    result.setId(rs.getLong("id"));
                    result.setCode(rs.getString("code"));
                    result.setName(rs.getString("name"));
                    result.setAdapterType(rs.getString("adapter_type"));
                    result.setBaseUrl(rs.getString("base_url"));
                    result.setStatus(rs.getString("status"));
                    result.setCreatedAt(rs.getTimestamp("created_at")
                            .toLocalDateTime());
                    result.setUpdatedAt(rs.getTimestamp("updated_at")
                            .toLocalDateTime());
                    return result;
                },
                normalized, name, adapterType, baseUrl);
        audit("ADD_BILLER", String.valueOf(biller.getId()),
                "Added biller " + biller.getCode(), performedBy);
        return biller;
    }

    public Biller updateBiller(Long id, String name, String adapterType,
                               String baseUrl, String status,
                               String performedBy) {
        jdbcTemplate.update(
                "UPDATE billers SET name = ?, adapter_type = ?, "
                        + "base_url = ?, status = ?, "
                        + "updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                name, adapterType, baseUrl, status, id);
        audit("UPDATE_BILLER", String.valueOf(id),
                "Updated biller " + id, performedBy);
        return jdbcTemplate.queryForObject(
                "SELECT * FROM billers WHERE id = ?",
                (rs, rowNum) -> {
                    Biller biller = new Biller();
                    biller.setId(rs.getLong("id"));
                    biller.setCode(rs.getString("code"));
                    biller.setName(rs.getString("name"));
                    biller.setAdapterType(rs.getString("adapter_type"));
                    biller.setBaseUrl(rs.getString("base_url"));
                    biller.setStatus(rs.getString("status"));
                    biller.setCreatedAt(rs.getTimestamp("created_at")
                            .toLocalDateTime());
                    biller.setUpdatedAt(rs.getTimestamp("updated_at")
                            .toLocalDateTime());
                    return biller;
                },
                id);
    }

    public List<BillerService> listServices(String billerCode) {
        return jdbcTemplate.query(
                "SELECT bs.* FROM biller_services bs "
                        + "JOIN billers b ON b.id = bs.biller_id "
                        + "WHERE b.code = ? AND bs.status = 'ACTIVE'",
                (rs, rowNum) -> mapService(rs),
                billerCode.toUpperCase(Locale.ROOT));
    }

    public BillerService addService(String billerCode, String code,
                                    String name, String requiredFields,
                                    String performedBy) {
        if (billerCode == null || billerCode.isBlank()
                || code == null || code.isBlank()
                || name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Biller code, service code, and name are required");
        }
        Long billerId = jdbcTemplate.queryForObject(
                "SELECT id FROM billers WHERE code = ? AND status = 'ACTIVE'",
                Long.class,
                billerCode.trim().toUpperCase(Locale.ROOT));
        if (billerId == null) {
            throw new IllegalArgumentException("Active biller not found");
        }
        BillerService service = jdbcTemplate.queryForObject(
                "INSERT INTO biller_services "
                        + "(biller_id, code, name, required_fields) "
                        + "VALUES (?, ?, ?, ?) "
                        + "RETURNING id, biller_id, code, name, "
                        + "required_fields, status, created_at",
                (rs, rowNum) -> mapService(rs),
                billerId, code.trim().toUpperCase(Locale.ROOT),
                name, requiredFields);
        audit("ADD_SERVICE", String.valueOf(service.getId()),
                "Added service " + service.getCode()
                        + " to biller " + billerCode,
                performedBy);
        return service;
    }

    public BillerService updateService(Long serviceId, String name,
                                       String requiredFields, String status,
                                       String performedBy) {
        if (serviceId == null || name == null || name.isBlank()
                || status == null
                || !("ACTIVE".equalsIgnoreCase(status)
                        || "DISABLED".equalsIgnoreCase(status))) {
            throw new IllegalArgumentException(
                    "Service ID, name, and a valid status are required");
        }
        int updated = jdbcTemplate.update(
                "UPDATE biller_services SET name = ?, required_fields = ?, "
                        + "status = ? WHERE id = ?",
                name, requiredFields, status.toUpperCase(Locale.ROOT),
                serviceId);
        if (updated == 0) {
            throw new IllegalArgumentException("Biller service not found");
        }
        audit("UPDATE_SERVICE", String.valueOf(serviceId),
                "Updated biller service " + serviceId,
                performedBy);
        return jdbcTemplate.queryForObject(
                "SELECT * FROM biller_services WHERE id = ?",
                (rs, rowNum) -> mapService(rs),
                serviceId);
    }

    private BillerService mapService(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        BillerService service = new BillerService();
        service.setId(rs.getLong("id"));
        service.setBillerId(rs.getLong("biller_id"));
        service.setCode(rs.getString("code"));
        service.setName(rs.getString("name"));
        service.setRequiredFields(rs.getString("required_fields"));
        service.setStatus(rs.getString("status"));
        service.setCreatedAt(rs.getTimestamp("created_at")
                .toLocalDateTime());
        return service;
    }

    private void audit(String action, String entityId,
                       String details, String performedBy) {
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, performed_by) "
                        + "VALUES (?, 'BILLER', ?, ?, ?)",
                action, entityId, details, performedBy);
    }
}
