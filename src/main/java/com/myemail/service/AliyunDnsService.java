package com.myemail.service;

import com.aliyuncs.DefaultAcsClient;
import com.aliyuncs.IAcsClient;
import com.aliyuncs.alidns.model.v20150109.*;
import com.aliyuncs.profile.DefaultProfile;
import com.myemail.model.AliyunAccount;
import com.myemail.model.Domain;
import com.myemail.repository.DomainRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AliyunDnsService {

    private final DomainRepository domainRepo;
    private final AliyunAccountService accountService;

    public AliyunDnsService(DomainRepository domainRepo, AliyunAccountService accountService) {
        this.domainRepo = domainRepo;
        this.accountService = accountService;
    }

    private IAcsClient createClient(AliyunAccount account) {
        DefaultProfile profile = DefaultProfile.getProfile(
                account.getRegion() != null ? account.getRegion() : "cn-hangzhou",
                account.getAccessKey(),
                account.getAccessSecret());
        return new DefaultAcsClient(profile);
    }

    @Transactional
    public void autoConfigureDns(Long domainId) {
        Domain domain = domainRepo.findById(domainId)
                .orElseThrow(() -> new RuntimeException("Domain not found"));
        AliyunAccount account = domain.getAliyunAccount();
        if (account == null) {
            account = accountService.getDefaultAccount();
        }
        if (account == null) {
            throw new RuntimeException("No Aliyun account configured for domain " + domain.getDomainName());
        }

        IAcsClient client = createClient(account);
        String domainName = domain.getDomainName();
        String serverIp = getServerPublicIp();

        try {
            // Add MX record
            addDnsRecord(client, domainName, "MX", "@", "10 mail." + domainName + ".", 600L);
            domain.setMxConfigured(true);

            // Add A record for mail subdomain
            addDnsRecord(client, domainName, "A", "mail", serverIp, 600L);

            // Add SPF record
            addDnsRecord(client, domainName, "TXT", "@", "v=spf1 mx include:spf." + domainName + " ~all", 600L);
            domain.setSpfConfigured(true);

            // Add DMARC record
            addDnsRecord(client, domainName, "TXT", "_dmarc", "v=DMARC1; p=none; rua=mailto:dmarc@" + domainName, 600L);
            domain.setDmarcConfigured(true);

            domain.setVerified(true);
            domainRepo.save(domain);
        } catch (Exception e) {
            throw new RuntimeException("Failed to configure DNS: " + e.getMessage(), e);
        }
    }

    private void addDnsRecord(IAcsClient client, String domainName, String recordType,
                              String rr, String value, long ttl) {
        try {
            // Check if record already exists
            DescribeDomainRecordsRequest checkReq = new DescribeDomainRecordsRequest();
            checkReq.setDomainName(domainName);
            checkReq.setRRKeyWord(rr);
            checkReq.setType(recordType);
            DescribeDomainRecordsResponse checkResp = client.getAcsResponse(checkReq);

            boolean exists = checkResp.getDomainRecords().stream()
                    .anyMatch(r -> r.getType().equals(recordType) && r.getRR().equals(rr));

            if (exists) {
                // Update existing record
                DescribeDomainRecordsResponse.Record existingRecord = checkResp.getDomainRecords().stream()
                        .filter(r -> r.getType().equals(recordType) && r.getRR().equals(rr))
                        .findFirst().get();

                UpdateDomainRecordRequest req = new UpdateDomainRecordRequest();
                req.setRecordId(existingRecord.getRecordId());
                req.setRR(rr);
                req.setType(recordType);
                req.setValue(value);
                req.setTTL(Long.valueOf(ttl));
                client.getAcsResponse(req);
            } else {
                // Add new record
                AddDomainRecordRequest req = new AddDomainRecordRequest();
                req.setDomainName(domainName);
                req.setRR(rr);
                req.setType(recordType);
                req.setValue(value);
                req.setTTL(ttl);
                client.getAcsResponse(req);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to add " + recordType + " record for " + rr + "." + domainName, e);
        }
    }

    public List<DescribeDomainRecordsResponse.Record> getDnsRecords(Long domainId) {
        Domain domain = domainRepo.findById(domainId)
                .orElseThrow(() -> new RuntimeException("Domain not found"));
        AliyunAccount account = domain.getAliyunAccount();
        if (account == null) {
            account = accountService.getDefaultAccount();
        }
        if (account == null) {
            throw new RuntimeException("No Aliyun account configured");
        }

        IAcsClient client = createClient(account);
        DescribeDomainRecordsRequest req = new DescribeDomainRecordsRequest();
        req.setDomainName(domain.getDomainName());
        try {
            DescribeDomainRecordsResponse resp = client.getAcsResponse(req);
            return resp.getDomainRecords();
        } catch (Exception e) {
            throw new RuntimeException("Failed to query DNS records", e);
        }
    }

    public boolean verifyDomain(Long domainId) {
        Domain domain = domainRepo.findById(domainId)
                .orElseThrow(() -> new RuntimeException("Domain not found"));
        AliyunAccount account = domain.getAliyunAccount();
        if (account == null) {
            account = accountService.getDefaultAccount();
        }
        if (account == null) return false;

        IAcsClient client = createClient(account);
        try {
            // Verify by listing DNS records - if this succeeds, the domain is managed by Aliyun
            DescribeDomainRecordsRequest req = new DescribeDomainRecordsRequest();
            req.setDomainName(domain.getDomainName());
            client.getAcsResponse(req);
            domain.setVerified(true);
            domainRepo.save(domain);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String getServerPublicIp() {
        try {
            java.net.URL url = new java.net.URL("http://checkip.amazonaws.com");
            try (java.util.Scanner s = new java.util.Scanner(url.openStream())) {
                return s.nextLine().trim();
            }
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }
}
