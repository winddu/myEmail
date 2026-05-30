package com.myemail.model;

import jakarta.persistence.*;

@Entity
@Table(name = "attachments")
public class Attachment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "email_id", nullable = false)
    private Email email;

    @Column(nullable = false, length = 512)
    private String filename;

    @Column(name = "stored_path", length = 1024)
    private String storedPath;

    @Column(name = "mime_type", length = 128)
    private String mimeType;

    @Column(nullable = false)
    private Long size = 0L;

    @Column(name = "content_id", length = 256)
    private String contentId;

    @Column(name = "is_inline")
    private Boolean isInline = false;

    @Column(name = "disposition", length = 32)
    private String disposition;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Email getEmail() { return email; }
    public void setEmail(Email email) { this.email = email; }
    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }
    public String getStoredPath() { return storedPath; }
    public void setStoredPath(String storedPath) { this.storedPath = storedPath; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public Long getSize() { return size; }
    public void setSize(Long size) { this.size = size; }
    public String getContentId() { return contentId; }
    public void setContentId(String contentId) { this.contentId = contentId; }
    public Boolean getIsInline() { return isInline; }
    public void setIsInline(Boolean isInline) { this.isInline = isInline; }
    public String getDisposition() { return disposition; }
    public void setDisposition(String disposition) { this.disposition = disposition; }
}
