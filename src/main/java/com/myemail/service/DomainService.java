package com.myemail.service;

import com.myemail.model.AliyunAccount;
import com.myemail.model.Domain;
import com.myemail.repository.AliyunAccountRepository;
import com.myemail.repository.DomainRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DomainService {

    private final DomainRepository domainRepo;
    private final AliyunAccountRepository aliyunAccountRepo;

    public DomainService(DomainRepository domainRepo, AliyunAccountRepository aliyunAccountRepo) {
        this.domainRepo = domainRepo;
        this.aliyunAccountRepo = aliyunAccountRepo;
    }

    public List<Domain> getAllDomains() {
        return domainRepo.findAll();
    }

    public Domain getDomainById(Long id) {
        return domainRepo.findById(id).orElseThrow(() -> new RuntimeException("Domain not found"));
    }

    public Domain getDomainByName(String name) {
        return domainRepo.findByDomainName(name).orElseThrow(() -> new RuntimeException("Domain not found"));
    }

    @Transactional
    public Domain createDomain(String domainName, Long aliyunAccountId) {
        if (domainRepo.existsByDomainName(domainName)) {
            throw new RuntimeException("Domain already exists");
        }
        Domain domain = new Domain();
        domain.setDomainName(domainName);
        if (aliyunAccountId != null) {
            AliyunAccount account = aliyunAccountRepo.findById(aliyunAccountId)
                    .orElseThrow(() -> new RuntimeException("Aliyun account not found"));
            domain.setAliyunAccount(account);
        }
        return domainRepo.save(domain);
    }

    @Transactional
    public Domain updateDomain(Long id, String domainName, Long aliyunAccountId) {
        Domain domain = domainRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Domain not found"));
        if (domainName != null) {
            if (!domainName.equals(domain.getDomainName()) && domainRepo.existsByDomainName(domainName)) {
                throw new RuntimeException("Domain name already exists");
            }
            domain.setDomainName(domainName);
        }
        if (aliyunAccountId != null) {
            AliyunAccount account = aliyunAccountRepo.findById(aliyunAccountId)
                    .orElseThrow(() -> new RuntimeException("Aliyun account not found"));
            domain.setAliyunAccount(account);
        } else {
            domain.setAliyunAccount(null);
        }
        return domainRepo.save(domain);
    }

    @Transactional
    public void deleteDomain(Long id) {
        domainRepo.deleteById(id);
    }

    public List<Domain> getDomainsByAliyunAccount(Long accountId) {
        return domainRepo.findByAliyunAccountId(accountId);
    }
}
