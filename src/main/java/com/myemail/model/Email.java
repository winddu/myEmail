package com.myemail.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "emails", indexes = {
    @Index(name = "idx_owner_folder", columnList = "owner_id, folder"),
    @Index(name = "idx_message_id", columnList = "message_id"),
    @Index(name = "idx_uid", columnList = "owner_id, uid")
})
public class Email {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mail_from", length = 256)
    private String mailFrom;

    @Column(name = "mail_from_domain", length = 256)
    private String mailFromDomain;

    @Column(name = "rcpt_to", length = 256)
    private String rcptTo;

    @Column(name = "rcpt_to_domain", length = 256)
    private String rcptToDomain;

    @Column(length = 512)
    private String subject;

    @Column(name = "body_text", columnDefinition = "CLOB")
    private String bodyText;

    @Column(name = "body_html", columnDefinition = "CLOB")
    private String bodyHtml;

    @Column(name = "message_id", length = 256)
    private String messageId;

    @Column(name = "in_reply_to", length = 256)
    private String inReplyTo;

    @Column(columnDefinition = "CLOB")
    private String references;

    @Column(nullable = false, length = 32)
    private String folder = "INBOX";

    @Column(name = "is_read")
    private Boolean isRead = false;

    @Column(name = "is_flagged")
    private Boolean isFlagged = false;

    @Column(length = 256)
    private String flags;

    @Column(name = "received_date")
    private LocalDateTime receivedDate;

    @Column(name = "sent_date")
    private LocalDateTime sentDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id")
    private Domain domain;

    @Column(nullable = false)
    private Long size = 0L;

    @Column(name = "raw_data", columnDefinition = "BLOB")
    private byte[] rawData;

    @Column(nullable = false)
    private Integer uid = 0;

    @Column(name = "is_deleted")
    private Boolean isDeleted = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (receivedDate == null) receivedDate = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMailFrom() { return mailFrom; }
    public void setMailFrom(String mailFrom) { this.mailFrom = mailFrom; }
    public String getMailFromDomain() { return mailFromDomain; }
    public void setMailFromDomain(String mailFromDomain) { this.mailFromDomain = mailFromDomain; }
    public String getRcptTo() { return rcptTo; }
    public void setRcptTo(String rcptTo) { this.rcptTo = rcptTo; }
    public String getRcptToDomain() { return rcptToDomain; }
    public void setRcptToDomain(String rcptToDomain) { this.rcptToDomain = rcptToDomain; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBodyText() { return bodyText; }
    public void setBodyText(String bodyText) { this.bodyText = bodyText; }
    public String getBodyHtml() { return bodyHtml; }
    public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }
    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
    public String getInReplyTo() { return inReplyTo; }
    public void setInReplyTo(String inReplyTo) { this.inReplyTo = inReplyTo; }
    public String getReferences() { return references; }
    public void setReferences(String references) { this.references = references; }
    public String getFolder() { return folder; }
    public void setFolder(String folder) { this.folder = folder; }
    public Boolean getIsRead() { return isRead; }
    public void setIsRead(Boolean isRead) { this.isRead = isRead; }
    public Boolean getIsFlagged() { return isFlagged; }
    public void setIsFlagged(Boolean isFlagged) { this.isFlagged = isFlagged; }
    public String getFlags() { return flags; }
    public void setFlags(String flags) { this.flags = flags; }
    public LocalDateTime getReceivedDate() { return receivedDate; }
    public void setReceivedDate(LocalDateTime receivedDate) { this.receivedDate = receivedDate; }
    public LocalDateTime getSentDate() { return sentDate; }
    public void setSentDate(LocalDateTime sentDate) { this.sentDate = sentDate; }
    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }
    public Domain getDomain() { return domain; }
    public void setDomain(Domain domain) { this.domain = domain; }
    public Long getSize() { return size; }
    public void setSize(Long size) { this.size = size; }
    public byte[] getRawData() { return rawData; }
    public void setRawData(byte[] rawData) { this.rawData = rawData; }
    public Integer getUid() { return uid; }
    public void setUid(Integer uid) { this.uid = uid; }
    public Boolean getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Boolean isDeleted) { this.isDeleted = isDeleted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
