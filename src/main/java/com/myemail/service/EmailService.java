package com.myemail.service;

import com.myemail.model.Attachment;
import com.myemail.model.Email;
import com.myemail.model.User;
import com.myemail.repository.AttachmentRepository;
import com.myemail.repository.EmailRepository;
import com.myemail.repository.UserRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
public class EmailService {

    private final EmailRepository emailRepo;
    private final AttachmentRepository attachmentRepo;
    private final UserRepository userRepo;
    private final AliyunAccountService aliyunAccountService;

    public EmailService(EmailRepository emailRepo, AttachmentRepository attachmentRepo,
                        UserRepository userRepo, AliyunAccountService aliyunAccountService) {
        this.emailRepo = emailRepo;
        this.attachmentRepo = attachmentRepo;
        this.userRepo = userRepo;
        this.aliyunAccountService = aliyunAccountService;
    }

    @Transactional
    public Email sendEmail(Long userId, String to, String subject, String bodyText,
                           String bodyHtml, List<MultipartFile> attachments) {
        User sender = userRepo.findById(userId)
                .orElseThrow(() -> new RuntimeException("Sender not found"));

        String fromAddr = sender.getEmailAddr();

        Email email = new Email();
        email.setMailFrom(fromAddr);
        email.setMailFromDomain(sender.getDomain().getDomainName());
        email.setRcptTo(to);
        String toDomain = to.contains("@") ? to.substring(to.indexOf('@') + 1) : "";
        email.setRcptToDomain(toDomain);
        email.setSubject(subject != null ? subject : "(No Subject)");
        email.setBodyText(bodyText);
        email.setBodyHtml(bodyHtml);
        email.setMessageId(generateMessageId(fromAddr));
        email.setFolder("SENT");
        email.setOwner(sender);
        email.setDomain(sender.getDomain());
        email.setSentDate(LocalDateTime.now());
        email.setUid(getNextUid(userId));

        StringBuilder rawBuilder = new StringBuilder();
        rawBuilder.append("From: ").append(fromAddr).append("\r\n");
        rawBuilder.append("To: ").append(to).append("\r\n");
        rawBuilder.append("Subject: ").append(subject != null ? subject : "").append("\r\n");
        rawBuilder.append("Message-ID: <").append(email.getMessageId()).append(">\r\n");
        rawBuilder.append("Date: ").append(new Date()).append("\r\n");
        rawBuilder.append("MIME-Version: 1.0\r\n");
        rawBuilder.append("\r\n");
        if (bodyText != null) rawBuilder.append(bodyText);
        email.setRawData(rawBuilder.toString().getBytes(StandardCharsets.UTF_8));
        email.setSize((long) rawBuilder.length());

        email = emailRepo.save(email);

        if (attachments != null && !attachments.isEmpty()) {
            for (MultipartFile file : attachments) {
                if (!file.isEmpty()) {
                    saveAttachment(email, file);
                }
            }
        }

        deliverToLocalRecipient(to, sender, email);

        return email;
    }

    private void deliverToLocalRecipient(String toEmail, User sender, Email sentEmail) {
        userRepo.findByEmailAddr(toEmail).ifPresent(recipient -> {
            Email inboxEmail = new Email();
            inboxEmail.setMailFrom(sentEmail.getMailFrom());
            inboxEmail.setMailFromDomain(sentEmail.getMailFromDomain());
            inboxEmail.setRcptTo(toEmail);
            inboxEmail.setRcptToDomain(sentEmail.getRcptToDomain());
            inboxEmail.setSubject(sentEmail.getSubject());
            inboxEmail.setBodyText(sentEmail.getBodyText());
            inboxEmail.setBodyHtml(sentEmail.getBodyHtml());
            inboxEmail.setMessageId(sentEmail.getMessageId());
            inboxEmail.setFolder("INBOX");
            inboxEmail.setOwner(recipient);
            inboxEmail.setDomain(recipient.getDomain());
            inboxEmail.setReceivedDate(LocalDateTime.now());
            inboxEmail.setUid(getNextUid(recipient.getId()));
            inboxEmail.setRawData(sentEmail.getRawData());
            inboxEmail.setSize(sentEmail.getSize());
            emailRepo.save(inboxEmail);
        });
    }

    public void receiveExternalEmail(String from, String to, String subject,
                                     String bodyText, String bodyHtml, byte[] rawData) {
        userRepo.findByEmailAddr(to).ifPresent(recipient -> {
            String toDomain = to.contains("@") ? to.substring(to.indexOf('@') + 1) : "";
            String fromDomain = from.contains("@") ? from.substring(from.indexOf('@') + 1) : "";

            Email email = new Email();
            email.setMailFrom(from);
            email.setMailFromDomain(fromDomain);
            email.setRcptTo(to);
            email.setRcptToDomain(toDomain);
            email.setSubject(subject);
            email.setBodyText(bodyText);
            email.setBodyHtml(bodyHtml);
            email.setMessageId(generateMessageId(from));
            email.setFolder("INBOX");
            email.setOwner(recipient);
            email.setDomain(recipient.getDomain());
            email.setReceivedDate(LocalDateTime.now());
            email.setUid(getNextUid(recipient.getId()));
            email.setRawData(rawData);
            email.setSize(rawData != null ? (long) rawData.length : 0L);
            emailRepo.save(email);
        });
    }

    public Page<Email> getUserEmails(Long userId, String folder, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return emailRepo.findByOwnerIdAndFolderAndIsDeletedFalseOrderByReceivedDateDesc(userId, folder, pageable);
    }

    public List<Email> getUserEmailsAll(Long userId, String folder) {
        return emailRepo.findByOwnerIdAndFolderAndIsDeletedFalseOrderByReceivedDateDesc(userId, folder);
    }

    public Optional<Email> getEmailById(Long userId, Long emailId) {
        if (userId == -1L) {
            return emailRepo.findById(emailId);
        }
        return emailRepo.findByIdAndOwnerId(emailId, userId);
    }

    @Transactional
    public void moveToFolder(Long userId, Long emailId, String folder) {
        Email email = emailRepo.findByIdAndOwnerId(emailId, userId)
                .orElseThrow(() -> new RuntimeException("Email not found"));
        email.setFolder(folder);
        emailRepo.save(email);
    }

    @Transactional
    public void deleteEmail(Long userId, Long emailId) {
        Email email = emailRepo.findByIdAndOwnerId(emailId, userId)
                .orElseThrow(() -> new RuntimeException("Email not found"));
        email.setIsDeleted(true);
        emailRepo.save(email);
    }

    @Transactional
    public void adminDeleteEmail(Long emailId) {
        Email email = emailRepo.findById(emailId)
                .orElseThrow(() -> new RuntimeException("Email not found"));
        email.setIsDeleted(true);
        emailRepo.save(email);
    }

    @Transactional
    public void markAsRead(Long userId, Long emailId, boolean isRead) {
        Email email = emailRepo.findByIdAndOwnerId(emailId, userId)
                .orElseThrow(() -> new RuntimeException("Email not found"));
        email.setIsRead(isRead);
        emailRepo.save(email);
    }

    @Transactional
    public void toggleFlag(Long userId, Long emailId, boolean flagged) {
        Email email = emailRepo.findByIdAndOwnerId(emailId, userId)
                .orElseThrow(() -> new RuntimeException("Email not found"));
        email.setIsFlagged(flagged);
        emailRepo.save(email);
    }

    public long getUnreadCount(Long userId) {
        return emailRepo.countByOwnerIdAndFolderAndIsDeletedFalse(userId, "INBOX");
    }

    public List<Email> getEmailsByUidRange(Long userId, String folder, Integer sinceUid) {
        return emailRepo.findByUidGreaterThan(userId, folder, sinceUid);
    }

    public Optional<Email> getEmailByUid(Long userId, Integer uid, String folder) {
        return emailRepo.findByUidAndFolder(userId, uid, folder);
    }

    public Integer getNextUid(Long userId) {
        Integer maxUid = emailRepo.getMaxUidByOwnerId(userId);
        return maxUid + 1;
    }

    public List<Email> getAllEmails() {
        return emailRepo.findAll();
    }

    public long getTotalEmails() {
        return emailRepo.count();
    }

    public long getTotalEmailSize() {
        Long size = emailRepo.getTotalSizeByOwnerId(null);
        return size != null ? size : 0L;
    }

    public long getTotalAttachmentSize() {
        return attachmentRepo.getTotalAttachmentSize();
    }

    public List<Attachment> getAttachmentsByEmail(Long emailId) {
        return attachmentRepo.findByEmailId(emailId);
    }

    public Optional<Attachment> getAttachmentById(Long attachmentId) {
        return attachmentRepo.findById(attachmentId);
    }

    private void saveAttachment(Email email, MultipartFile file) {
        try {
            String storageDir = "./storage/attachments/" + email.getId();
            new File(storageDir).mkdirs();
            String filename = System.currentTimeMillis() + "_" + file.getOriginalFilename();
            String filepath = storageDir + "/" + filename;

            try (FileOutputStream fos = new FileOutputStream(filepath)) {
                fos.write(file.getBytes());
            }

            Attachment attachment = new Attachment();
            attachment.setEmail(email);
            attachment.setFilename(file.getOriginalFilename());
            attachment.setStoredPath(filepath);
            attachment.setMimeType(file.getContentType());
            attachment.setSize(file.getSize());
            attachment.setDisposition("attachment");
            attachmentRepo.save(attachment);

            email.setSize(email.getSize() + file.getSize());
        } catch (Exception e) {
            throw new RuntimeException("Failed to save attachment", e);
        }
    }

    private String generateMessageId(String from) {
        return UUID.randomUUID().toString() + "@" +
                (from.contains("@") ? from.substring(from.indexOf('@') + 1) : "localhost");
    }
}
