package com.myemail.dto;

public class LoginResponse {
    private String token;
    private String username;
    private String role;
    private String emailAddr;

    public LoginResponse(String token, String username, String role, String emailAddr) {
        this.token = token;
        this.username = username;
        this.role = role;
        this.emailAddr = emailAddr;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getEmailAddr() { return emailAddr; }
    public void setEmailAddr(String emailAddr) { this.emailAddr = emailAddr; }
}
