package com.myemail.config;

import com.myemail.mailserver.imap.ImapServer;
import com.myemail.mailserver.smtp.SmtpServer;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MailServerLauncher {

    private static final Logger log = LoggerFactory.getLogger(MailServerLauncher.class);

    private final ImapServer imapServer;
    private final SmtpServer smtpServer;

    public MailServerLauncher(ImapServer imapServer, SmtpServer smtpServer) {
        this.imapServer = imapServer;
        this.smtpServer = smtpServer;
    }

    @PostConstruct
    public void startServers() {
        log.info("Starting IMAP and SMTP servers...");

        new Thread(() -> {
            try {
                Thread.sleep(2000);
                imapServer.start();
            } catch (Exception e) {
                log.error("Failed to start IMAP server", e);
            }
        }, "imap-server").start();

        new Thread(() -> {
            try {
                Thread.sleep(3000);
                smtpServer.start();
            } catch (Exception e) {
                log.error("Failed to start SMTP server", e);
            }
        }, "smtp-server").start();
    }
}
