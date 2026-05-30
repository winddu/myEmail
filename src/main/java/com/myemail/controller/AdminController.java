package com.myemail.controller;

import com.myemail.dto.SendEmailRequest;
import com.myemail.model.*;
import com.myemail.security.UserPrincipal;
import com.myemail.service.*;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService userService;
    private final DomainService domainService;
    private final AliyunAccountService aliyunAccountService;
    private final AliyunDnsService aliyunDnsService;
    private final EmailService emailService;
    private final StorageService storageService;

    public AdminController(UserService userService, DomainService domainService,
                           AliyunAccountService aliyunAccountService, AliyunDnsService aliyunDnsService,
                           EmailService emailService, StorageService storageService) {
        this.userService = userService;
        this.domainService = domainService;
        this.aliyunAccountService = aliyunAccountService;
        this.aliyunDnsService = aliyunDnsService;
        this.emailService = emailService;
        this.storageService = storageService;
    }

    // ===== User Management =====
    @GetMapping("/users")
    public List<User> listUsers() {
        return userService.getAllUsers();
    }

    @PostMapping("/users")
    public ResponseEntity<?> createUser(@RequestBody Map<String, Object> body) {
        try {
            User user = userService.createUser(
                    (String) body.get("username"),
                    (String) body.get("password"),
                    (String) body.get("displayName"),
                    (String) body.getOrDefault("role", "USER"),
                    body.get("domainId") != null ? Long.valueOf(body.get("domainId").toString()) : null,
                    body.get("quota") != null ? Long.valueOf(body.get("quota").toString()) : null
            );
            return ResponseEntity.ok(user);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            User user = userService.updateUser(id,
                    (String) body.get("displayName"),
                    (String) body.get("password"),
                    body.get("domainId") != null ? Long.valueOf(body.get("domainId").toString()) : null,
                    body.get("quota") != null ? Long.valueOf(body.get("quota").toString()) : null,
                    (String) body.get("status"));
            return ResponseEntity.ok(user);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        try {
            userService.deleteUser(id);
            return ResponseEntity.ok(Map.of("message", "User disabled successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ===== Domain Management =====
    @GetMapping("/domains")
    public List<Domain> listDomains() {
        return domainService.getAllDomains();
    }

    @PostMapping("/domains")
    public ResponseEntity<?> createDomain(@RequestBody Map<String, Object> body) {
        try {
            Domain domain = domainService.createDomain(
                    (String) body.get("domainName"),
                    body.get("aliyunAccountId") != null ? Long.valueOf(body.get("aliyunAccountId").toString()) : null
            );
            return ResponseEntity.ok(domain);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/domains/{id}")
    public ResponseEntity<?> updateDomain(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            Domain domain = domainService.updateDomain(id,
                    (String) body.get("domainName"),
                    body.get("aliyunAccountId") != null ? Long.valueOf(body.get("aliyunAccountId").toString()) : null
            );
            return ResponseEntity.ok(domain);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/domains/{id}")
    public ResponseEntity<?> deleteDomain(@PathVariable Long id) {
        try {
            domainService.deleteDomain(id);
            return ResponseEntity.ok(Map.of("message", "Domain deleted"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/domains/{id}/dns-configure")
    public ResponseEntity<?> autoConfigureDns(@PathVariable Long id) {
        try {
            aliyunDnsService.autoConfigureDns(id);
            return ResponseEntity.ok(Map.of("message", "DNS configured successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/domains/{id}/dns-records")
    public ResponseEntity<?> getDnsRecords(@PathVariable Long id) {
        try {
            var records = aliyunDnsService.getDnsRecords(id);
            return ResponseEntity.ok(records);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/domains/{id}/verify")
    public ResponseEntity<?> verifyDomain(@PathVariable Long id) {
        boolean verified = aliyunDnsService.verifyDomain(id);
        return ResponseEntity.ok(Map.of("verified", verified));
    }

    // ===== Aliyun Account Management =====
    @GetMapping("/aliyun-accounts")
    public List<AliyunAccount> listAliyunAccounts() {
        return aliyunAccountService.getAllAccounts();
    }

    @PostMapping("/aliyun-accounts")
    public ResponseEntity<?> createAliyunAccount(@RequestBody Map<String, Object> body) {
        try {
            AliyunAccount account = aliyunAccountService.createAccount(
                    (String) body.get("name"),
                    (String) body.get("accessKey"),
                    (String) body.get("accessSecret"),
                    (String) body.getOrDefault("region", "cn-hangzhou"),
                    body.get("isDefault") != null && Boolean.parseBoolean(body.get("isDefault").toString())
            );
            return ResponseEntity.ok(account);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/aliyun-accounts/{id}")
    public ResponseEntity<?> updateAliyunAccount(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            AliyunAccount account = aliyunAccountService.updateAccount(id,
                    (String) body.get("name"),
                    (String) body.get("accessKey"),
                    (String) body.get("accessSecret"),
                    (String) body.getOrDefault("region", "cn-hangzhou"),
                    body.get("isDefault") != null && Boolean.parseBoolean(body.get("isDefault").toString())
            );
            return ResponseEntity.ok(account);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/aliyun-accounts/{id}")
    public ResponseEntity<?> deleteAliyunAccount(@PathVariable Long id) {
        try {
            aliyunAccountService.deleteAccount(id);
            return ResponseEntity.ok(Map.of("message", "Account deleted"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ===== Email & Attachment Management =====
    @GetMapping("/emails")
    public List<Email> listAllEmails() {
        return emailService.getAllEmails();
    }

    @GetMapping("/emails/{id}")
    public ResponseEntity<?> getEmailDetail(@PathVariable Long id) {
        var email = emailService.getEmailById(-1L, id);
        if (email.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        var attachments = emailService.getAttachmentsByEmail(id);
        return ResponseEntity.ok(Map.of("email", email.get(), "attachments", attachments));
    }

    @DeleteMapping("/emails/{id}")
    public ResponseEntity<?> deleteEmail(@PathVariable Long id) {
        try {
            emailService.adminDeleteEmail(id);
            return ResponseEntity.ok(Map.of("message", "Email deleted"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ===== Storage =====
    @GetMapping("/storage")
    public Map<String, Object> getStorageInfo() {
        return storageService.getGlobalStorageInfo();
    }

    @GetMapping("/storage/users")
    public List<Map<String, Object>> getUserStorage() {
        return storageService.getUserStorageInfo();
    }
}
