package com.myemail.mailserver.smtp;

import com.myemail.service.EmailService;
import com.myemail.service.UserService;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.*;

public class SmtpHandler extends SimpleChannelInboundHandler<String> {

    private static final Logger log = LoggerFactory.getLogger(SmtpHandler.class);
    private static final String SMTP_BANNER = "220 MyEmail SMTP Server Ready";
    private static final String SMTP_EHLO = "250-MyEmail SMTP\r\n250-PIPELINING\r\n250-SIZE 52428800\r\n250-8BITMIME\r\n250 AUTH LOGIN PLAIN";

    enum State {
        INIT, HELO, MAIL, RCPT, DATA, QUIT
    }

    private final UserService userService;
    private final EmailService emailService;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private State state = State.INIT;
    private String mailFrom;
    private final List<String> rcptTo = new ArrayList<>();
    private final StringBuilder dataBuffer = new StringBuilder();
    private boolean collectingData = false;
    private boolean authLoginMode = false;
    private String authUsername;
    private boolean authUsernameCollected = false;

    public SmtpHandler(UserService userService, EmailService emailService,
                       org.springframework.security.crypto.password.PasswordEncoder passwordEncoder) {
        this.userService = userService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        send(ctx, SMTP_BANNER);
        state = State.HELO;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        if (collectingData) {
            if (msg.equals(".")) {
                collectingData = false;
                processData(ctx);
                return;
            }
            // Handle dot-stuffing
            if (msg.startsWith("..")) {
                dataBuffer.append(msg.substring(1)).append("\r\n");
            } else {
                dataBuffer.append(msg).append("\r\n");
            }
            return;
        }

        if (authLoginMode) {
            handleAuthLogin(ctx, msg);
            return;
        }

        msg = msg.trim();
        if (msg.isEmpty()) return;

        String cmd = extractCommand(msg);
        String args = extractArgs(msg);

        try {
            switch (cmd.toUpperCase()) {
                case "EHLO" -> handleEhlo(ctx, args);
                case "HELO" -> handleHelo(ctx, args);
                case "MAIL" -> handleMail(ctx, msg);
                case "RCPT" -> handleRcpt(ctx, msg);
                case "DATA" -> handleData(ctx);
                case "AUTH" -> handleAuth(ctx, msg);
                case "QUIT" -> handleQuit(ctx);
                case "RSET" -> handleRset(ctx);
                case "NOOP" -> send(ctx, "250 OK");
                default -> send(ctx, "500 Command not recognized: " + cmd);
            }
        } catch (Exception e) {
            log.error("SMTP command error", e);
            send(ctx, "451 Requested action aborted: local error");
        }
    }

    private void handleEhlo(ChannelHandlerContext ctx, String args) {
        send(ctx, SMTP_EHLO);
        state = State.HELO;
    }

    private void handleHelo(ChannelHandlerContext ctx, String args) {
        send(ctx, "250 Hello " + (args != null ? args : ""));
        state = State.HELO;
    }

    private void handleMail(ChannelHandlerContext ctx, String msg) {
        if (state == State.INIT) {
            send(ctx, "503 Bad sequence of commands");
            return;
        }
        // Parse MAIL FROM:<address>
        String from = parseAddress(msg);
        if (from == null) {
            send(ctx, "501 Syntax error in parameters");
            return;
        }
        mailFrom = from;
        rcptTo.clear();
        state = State.MAIL;
        send(ctx, "250 OK");
    }

    private void handleRcpt(ChannelHandlerContext ctx, String msg) {
        if (state != State.MAIL && state != State.RCPT) {
            send(ctx, "503 Bad sequence of commands");
            return;
        }
        String to = parseAddress(msg);
        if (to == null) {
            send(ctx, "501 Syntax error in parameters");
            return;
        }
        rcptTo.add(to);
        state = State.RCPT;
        send(ctx, "250 OK");
    }

    private void handleData(ChannelHandlerContext ctx) {
        if (state != State.RCPT || rcptTo.isEmpty()) {
            send(ctx, "503 Bad sequence of commands");
            return;
        }
        send(ctx, "354 Start mail input; end with <CRLF>.<CRLF>");
        collectingData = true;
        dataBuffer.setLength(0);
        state = State.DATA;
    }

    private void processData(ChannelHandlerContext ctx) {
        String rawData = dataBuffer.toString();
        String subject = extractHeader(rawData, "Subject");
        String from = extractHeader(rawData, "From");
        String to = extractHeader(rawData, "To");
        String bodyText = extractBody(rawData);

        // Use MAIL FROM / RCPT TO if headers are missing
        if (from == null || from.isEmpty()) from = mailFrom;
        if (to == null || to.isEmpty()) to = String.join(", ", rcptTo);

        // Deliver to local recipients
        byte[] rawBytes = rawData.getBytes(StandardCharsets.UTF_8);
        for (String recipient : rcptTo) {
            try {
                emailService.receiveExternalEmail(from, recipient.trim(),
                        subject != null ? subject : "(No Subject)",
                        bodyText, null, rawBytes);
                log.info("SMTP delivered mail from {} to {}", from, recipient.trim());
            } catch (Exception e) {
                log.error("Failed to deliver mail to {}", recipient, e);
            }
        }

        send(ctx, "250 OK: Message accepted");
        state = State.HELO;
    }

    private void handleAuth(ChannelHandlerContext ctx, String msg) {
        String[] parts = msg.split("\\s+");
        if (parts.length < 2) {
            send(ctx, "501 Syntax error");
            return;
        }
        String mechanism = parts[1].toUpperCase();
        switch (mechanism) {
            case "PLAIN" -> {
                if (parts.length >= 3) {
                    String credentials = parts[2];
                    handleAuthPlain(ctx, credentials);
                } else {
                    send(ctx, "334 ");
                    // In production, would read the next line
                    send(ctx, "535 Authentication failed");
                }
            }
            case "LOGIN" -> {
                authLoginMode = true;
                authUsernameCollected = false;
                send(ctx, "334 VXNlcm5hbWU6"); // "Username:" in base64
            }
            default -> send(ctx, "504 Unsupported authentication mechanism");
        }
    }

    private void handleAuthPlain(ChannelHandlerContext ctx, String credentials) {
        try {
            byte[] decoded = Base64.getDecoder().decode(credentials);
            String authStr = new String(decoded, StandardCharsets.UTF_8);
            String[] parts = authStr.split("\0");
            String username = parts.length >= 2 ? parts[1] : "";
            String password = parts.length >= 3 ? parts[2] : "";

            if (authenticate(ctx, username, password)) {
                send(ctx, "235 Authentication successful");
            } else {
                send(ctx, "535 Authentication failed");
            }
        } catch (Exception e) {
            send(ctx, "535 Authentication failed");
        }
    }

    private void handleAuthLogin(ChannelHandlerContext ctx, String msg) {
        try {
            String decoded = new String(Base64.getDecoder().decode(msg), StandardCharsets.UTF_8);
            if (!authUsernameCollected) {
                authUsername = decoded;
                authUsernameCollected = true;
                send(ctx, "334 UGFzc3dvcmQ6"); // "Password:" in base64
            } else {
                String password = decoded;
                authLoginMode = false;
                if (authenticate(ctx, authUsername, password)) {
                    send(ctx, "235 Authentication successful");
                } else {
                    send(ctx, "535 Authentication failed");
                }
            }
        } catch (Exception e) {
            authLoginMode = false;
            send(ctx, "535 Authentication failed");
        }
    }

    private boolean authenticate(ChannelHandlerContext ctx, String username, String password) {
        return userService.getUserByUsername(username)
                .filter(user -> user.getStatus().equals("ACTIVE"))
                .map(user -> passwordEncoder.matches(password, user.getPassword()))
                .orElseGet(() -> userService.getUserByEmail(username)
                        .filter(u -> u.getStatus().equals("ACTIVE"))
                        .map(u -> passwordEncoder.matches(password, u.getPassword()))
                        .orElse(false));
    }

    private void handleQuit(ChannelHandlerContext ctx) {
        send(ctx, "221 Bye");
        ctx.close();
    }

    private void handleRset(ChannelHandlerContext ctx) {
        mailFrom = null;
        rcptTo.clear();
        dataBuffer.setLength(0);
        collectingData = false;
        authLoginMode = false;
        state = State.HELO;
        send(ctx, "250 OK");
    }

    // ===== Utility Methods =====

    private String parseAddress(String msg) {
        // Handle MAIL FROM:<addr> or RCPT TO:<addr>
        int start = msg.indexOf('<');
        int end = msg.indexOf('>');
        if (start >= 0 && end > start) {
            return msg.substring(start + 1, end);
        }
        // Try FROM:/TO: format
        String[] parts = msg.split(":", 2);
        if (parts.length >= 2) {
            return parts[1].trim();
        }
        return null;
    }

    private String extractHeader(String rawData, String headerName) {
        for (String line : rawData.split("\r\n")) {
            if (line.toUpperCase().startsWith(headerName.toUpperCase() + ":")) {
                return line.substring(headerName.length() + 1).trim();
            }
        }
        return null;
    }

    private String extractBody(String rawData) {
        int idx = rawData.indexOf("\r\n\r\n");
        if (idx >= 0) {
            return rawData.substring(idx + 4);
        }
        return rawData;
    }

    private String extractCommand(String msg) {
        int space = msg.indexOf(' ');
        return space > 0 ? msg.substring(0, space) : msg;
    }

    private String extractArgs(String msg) {
        int space = msg.indexOf(' ');
        return space > 0 ? msg.substring(space + 1).trim() : "";
    }

    private void send(ChannelHandlerContext ctx, String message) {
        ctx.writeAndFlush(message + "\r\n");
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("SMTP connection error", cause);
        ctx.close();
    }
}
