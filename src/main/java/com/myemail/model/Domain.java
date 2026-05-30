package com.myemail.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "domains")
public class Domain {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "domain_name", nullable = false, unique = true, length = 256)
    private String domainName;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "aliyun_account_id")
    private AliyunAccount aliyunAccount;

    @Column(name = "mx_configured")
    private Boolean mxConfigured = false;

    @Column(name = "spf_configured")
    private Boolean spfConfigured = false;

    @Column(name = "dkim_configured")
    private Boolean dkimConfigured = false;

    @Column(name = "dmarc_configured")
    private Boolean dmarcConfigured = false;

    private Boolean verified = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDomainName() { return domainName; }
    public void setDomainName(String domainName) { this.domainName = domainName; }
    public AliyunAccount getAliyunAccount() { return aliyunAccount; }
    public void setAliyunAccount(AliyunAccount aliyunAccount) { this.aliyunAccount = aliyunAccount; }
    public Boolean getMxConfigured() { return mxConfigured; }
    public void setMxConfigured(Boolean mxConfigured) { this.mxConfigured = mxConfigured; }
    public Boolean getSpfConfigured() { return spfConfigured; }
    public void setSpfConfigured(Boolean spfConfigured) { this.spfConfigured = spfConfigured; }
    public Boolean getDkimConfigured() { return dkimConfigured; }
    public void setDkimConfigured(Boolean dkimConfigured) { this.dkimConfigured = dkimConfigured; }
    public Boolean getDmarcConfigured() { return dmarcConfigured; }
    public void setDmarcConfigured(Boolean dmarcConfigured) { this.dmarcConfigured = dmarcConfigured; }
    public Boolean getVerified() { return verified; }
    public void setVerified(Boolean verified) { this.verified = verified; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
