package com.myemail.model;

import jakarta.persistence.*;

@Entity
@Table(name = "global_config")
public class GlobalConfig {
    @Id
    private Long id = 1L;

    @Column(name = "smtp_relay_host", length = 256)
    private String smtpRelayHost;

    @Column(name = "smtp_relay_port")
    private Integer smtpRelayPort = 465;

    @Column(name = "imap_port")
    private Integer imapPort = 143;

    @Column(name = "smtp_port")
    private Integer smtpPort = 25;

    @Column(name = "storage_path", length = 1024)
    private String storagePath = "./storage/attachments";

    @Column(name = "max_attachment_size")
    private Long maxAttachmentSize = 52428800L;

    @Column(name = "web_port")
    private Integer webPort = 8080;

    @Column(name = "server_host", length = 256)
    private String serverHost;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSmtpRelayHost() { return smtpRelayHost; }
    public void setSmtpRelayHost(String smtpRelayHost) { this.smtpRelayHost = smtpRelayHost; }
    public Integer getSmtpRelayPort() { return smtpRelayPort; }
    public void setSmtpRelayPort(Integer smtpRelayPort) { this.smtpRelayPort = smtpRelayPort; }
    public Integer getImapPort() { return imapPort; }
    public void setImapPort(Integer imapPort) { this.imapPort = imapPort; }
    public Integer getSmtpPort() { return smtpPort; }
    public void setSmtpPort(Integer smtpPort) { this.smtpPort = smtpPort; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
    public Long getMaxAttachmentSize() { return maxAttachmentSize; }
    public void setMaxAttachmentSize(Long maxAttachmentSize) { this.maxAttachmentSize = maxAttachmentSize; }
    public Integer getWebPort() { return webPort; }
    public void setWebPort(Integer webPort) { this.webPort = webPort; }
    public String getServerHost() { return serverHost; }
    public void setServerHost(String serverHost) { this.serverHost = serverHost; }
}
