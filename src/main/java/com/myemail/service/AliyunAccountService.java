package com.myemail.service;

import com.myemail.model.AliyunAccount;
import com.myemail.repository.AliyunAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AliyunAccountService {

    private final AliyunAccountRepository repo;

    public AliyunAccountService(AliyunAccountRepository repo) {
        this.repo = repo;
    }

    public List<AliyunAccount> getAllAccounts() {
        return repo.findAll();
    }

    public AliyunAccount getAccountById(Long id) {
        return repo.findById(id).orElseThrow(() -> new RuntimeException("Aliyun account not found"));
    }

    @Transactional
    public AliyunAccount createAccount(String name, String accessKey, String accessSecret, String region, Boolean isDefault) {
        AliyunAccount account = new AliyunAccount();
        account.setName(name);
        account.setAccessKey(accessKey);
        account.setAccessSecret(accessSecret);
        account.setRegion(region != null ? region : "cn-hangzhou");
        if (Boolean.TRUE.equals(isDefault)) {
            repo.findByIsDefaultTrue().ifPresent(a -> a.setIsDefault(false));
            account.setIsDefault(true);
        } else {
            account.setIsDefault(false);
        }
        return repo.save(account);
    }

    @Transactional
    public AliyunAccount updateAccount(Long id, String name, String accessKey,
                                       String accessSecret, String region, Boolean isDefault) {
        AliyunAccount account = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Aliyun account not found"));
        if (name != null) account.setName(name);
        if (accessKey != null) account.setAccessKey(accessKey);
        if (accessSecret != null) account.setAccessSecret(accessSecret);
        if (region != null) account.setRegion(region);
        if (Boolean.TRUE.equals(isDefault)) {
            repo.findByIsDefaultTrue().ifPresent(a -> a.setIsDefault(false));
            account.setIsDefault(true);
        }
        return repo.save(account);
    }

    @Transactional
    public void deleteAccount(Long id) {
        repo.deleteById(id);
    }

    public AliyunAccount getDefaultAccount() {
        return repo.findByIsDefaultTrue().orElse(null);
    }
}
