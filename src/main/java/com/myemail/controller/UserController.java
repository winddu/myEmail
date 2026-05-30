package com.myemail.controller;

import com.myemail.model.Attachment;
import com.myemail.model.Email;
import com.myemail.security.UserPrincipal;
import com.myemail.service.EmailService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final EmailService emailService;

    public UserController(EmailService emailService) {
        this.emailService = emailService;
    }

    @GetMapping("/emails")
    public Page<Email> listEmails(@AuthenticationPrincipal UserPrincipal principal,
                                  @RequestParam(defaultValue = "INBOX") String folder,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "50") int size) {
        return emailService.getUserEmails(principal.getUserId(), folder, page, size);
    }

    @GetMapping("/emails/{id}")
    public ResponseEntity<?> getEmail(@AuthenticationPrincipal UserPrincipal principal,
                                      @PathVariable Long id) {
        var email = emailService.getEmailById(principal.getUserId(), id);
        if (email.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        emailService.markAsRead(principal.getUserId(), id, true);
        var attachments = emailService.getAttachmentsByEmail(id);
        return ResponseEntity.ok(Map.of("email", email.get(), "attachments", attachments));
    }

    @PostMapping("/send")
    public ResponseEntity<?> sendEmail(@AuthenticationPrincipal UserPrincipal principal,
                                       @RequestParam("to") String to,
                                       @RequestParam(value = "subject", required = false) String subject,
                                       @RequestParam(value = "bodyText", required = false) String bodyText,
                                       @RequestParam(value = "bodyHtml", required = false) String bodyHtml,
                                       @RequestParam(value = "attachments", required = false) List<MultipartFile> attachments) {
        try {
            Email email = emailService.sendEmail(principal.getUserId(), to, subject, bodyText, bodyHtml, attachments);
            return ResponseEntity.ok(email);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/emails/{id}")
    public ResponseEntity<?> deleteEmail(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable Long id) {
        try {
            emailService.deleteEmail(principal.getUserId(), id);
            return ResponseEntity.ok(Map.of("message", "Email moved to trash"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/emails/{id}/move")
    public ResponseEntity<?> moveEmail(@AuthenticationPrincipal UserPrincipal principal,
                                       @PathVariable Long id,
                                       @RequestParam String folder) {
        try {
            emailService.moveToFolder(principal.getUserId(), id, folder);
            return ResponseEntity.ok(Map.of("message", "Email moved to " + folder));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/emails/{id}/read")
    public ResponseEntity<?> markRead(@AuthenticationPrincipal UserPrincipal principal,
                                      @PathVariable Long id,
                                      @RequestParam boolean read) {
        emailService.markAsRead(principal.getUserId(), id, read);
        return ResponseEntity.ok(Map.of("message", "OK"));
    }

    @PutMapping("/emails/{id}/flag")
    public ResponseEntity<?> toggleFlag(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable Long id,
                                        @RequestParam boolean flagged) {
        emailService.toggleFlag(principal.getUserId(), id, flagged);
        return ResponseEntity.ok(Map.of("message", "OK"));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<?> unreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        long count = emailService.getUnreadCount(principal.getUserId());
        return ResponseEntity.ok(Map.of("count", count));
    }

    @GetMapping("/attachments/{attachmentId}")
    public ResponseEntity<Resource> downloadAttachment(@PathVariable Long attachmentId) {
        var attachmentOpt = emailService.getAttachmentById(attachmentId);
        if (attachmentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Attachment attachment = attachmentOpt.get();
        File file = new File(attachment.getStoredPath());
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + attachment.getFilename() + "\"")
                .body(resource);
    }
}
