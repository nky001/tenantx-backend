package com.example.tenant.auth;

import com.example.tenant.user.LoginMethod;
import java.util.UUID;

public class UserInfo {
    private UUID id;
    private String email;
    private String name;
    private LoginMethod loginMethod;
    private UUID organizationId;
    private String role;

    public UserInfo(UUID id, String email, String name, LoginMethod loginMethod, UUID organizationId, String role) {
        this.id = id;
        this.email = email;
        this.name = name;
        this.loginMethod = loginMethod;
        this.organizationId = organizationId;
        this.role = role;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LoginMethod getLoginMethod() {
        return loginMethod;
    }

    public void setLoginMethod(LoginMethod loginMethod) {
        this.loginMethod = loginMethod;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}