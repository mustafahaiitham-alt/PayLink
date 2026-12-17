
package com.paylink.entity;

import java.time.LocalDateTime;

public class Wallet {

    private Long id;
    private Long userId;
    private String accountType;
    private String status;
    private LocalDateTime createdAt;

    public Wallet() {
    }

    public Wallet(Long id, Long userId, String accountType,
                  String status, LocalDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.accountType = accountType;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
