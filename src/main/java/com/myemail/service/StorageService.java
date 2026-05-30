package com.myemail.service;

import com.myemail.model.User;
import com.myemail.repository.AttachmentRepository;
import com.myemail.repository.EmailRepository;
import com.myemail.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.*;

@Service
public class StorageService {

    private final UserRepository userRepo;
    private final EmailRepository emailRepo;
    private final AttachmentRepository attachmentRepo;

    public StorageService(UserRepository userRepo, EmailRepository emailRepo,
                          AttachmentRepository attachmentRepo) {
        this.userRepo = userRepo;
        this.emailRepo = emailRepo;
        this.attachmentRepo = attachmentRepo;
    }

    public Map<String, Object> getGlobalStorageInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        long totalEmails = emailRepo.count();
        long totalEmailSize = emailRepo.getTotalSizeAll();
        long totalAttachmentSize = attachmentRepo.getTotalAttachmentSize();

        info.put("totalEmails", totalEmails);
        info.put("totalEmailSize", totalEmailSize);
        info.put("totalAttachmentSize", totalAttachmentSize);
        info.put("totalStorage", totalEmailSize + totalAttachmentSize);

        long diskFree = new File(".").getFreeSpace();
        long diskTotal = new File(".").getTotalSpace();
        info.put("diskFree", diskFree);
        info.put("diskTotal", diskTotal);
        info.put("diskUsagePercent", String.format("%.1f", (1 - (double) diskFree / diskTotal) * 100) + "%");

        return info;
    }

    public List<Map<String, Object>> getUserStorageInfo() {
        List<Map<String, Object>> list = new ArrayList<>();
        List<User> users = userRepo.findAll();
        for (User user : users) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("userId", user.getId());
            info.put("username", user.getUsername());
            info.put("email", user.getEmailAddr());
            info.put("quota", user.getQuota());

            Long emailSize = emailRepo.getTotalSizeByOwnerId(user.getId());
            Long attachmentSize = attachmentRepo.getTotalAttachmentSizeByOwnerId(user.getId());
            long used = (emailSize != null ? emailSize : 0) + (attachmentSize != null ? attachmentSize : 0);
            info.put("storageUsed", used);
            info.put("usagePercent", user.getQuota() > 0 ?
                    String.format("%.1f", (double) used / user.getQuota() * 100) + "%" : "0%");

            long emailCount = emailRepo.countByOwnerIdAndFolderAndIsDeletedFalse(user.getId(), "INBOX");
            emailCount += emailRepo.countByOwnerIdAndFolderAndIsDeletedFalse(user.getId(), "SENT");
            info.put("emailCount", emailCount);

            list.add(info);
        }
        return list;
    }
}
