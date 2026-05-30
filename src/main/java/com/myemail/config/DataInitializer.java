package com.myemail.config;

import com.myemail.model.GlobalConfig;
import com.myemail.repository.GlobalConfigRepository;
import com.myemail.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserService userService;
    private final GlobalConfigRepository globalConfigRepo;

    public DataInitializer(UserService userService, GlobalConfigRepository globalConfigRepo) {
        this.userService = userService;
        this.globalConfigRepo = globalConfigRepo;
    }

    @Override
    public void run(String... args) {
        try {
            // Initialize global config
            if (!globalConfigRepo.existsById(1L)) {
                GlobalConfig config = new GlobalConfig();
                config.setId(1L);
                config.setSmtpRelayPort(465);
                config.setImapPort(143);
                config.setSmtpPort(25);
                config.setWebPort(8080);
                config.setMaxAttachmentSize(52428800L);
                config.setStoragePath("./storage/attachments");
                globalConfigRepo.save(config);
                log.info("Global configuration initialized");
            }

            // Initialize admin user
            userService.initAdminUser();
            log.info("Admin user initialized (admin/admin123)");
            log.info("========================================");
            log.info("  MyEmail System Started");
            log.info("  Web: http://localhost:8080");
            log.info("  IMAP: localhost:143");
            log.info("  SMTP: localhost:25");
            log.info("  Admin login: admin / admin123");
            log.info("========================================");
        } catch (Exception e) {
            log.error("Failed to initialize data", e);
        }
    }
}
