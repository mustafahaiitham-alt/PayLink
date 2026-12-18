package com.paylink.entity;

import java.time.LocalDateTime;

public class BillerService {

    private Long id;
    private Long billerId;
    private String code;
    private String name;
    private String requiredFields;
    private String status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBillerId() { return billerId; }
    public void setBillerId(Long billerId) { this.billerId = billerId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRequiredFields() { return requiredFields; }
    public void setRequiredFields(String requiredFields) {
        this.requiredFields = requiredFields;
    }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
