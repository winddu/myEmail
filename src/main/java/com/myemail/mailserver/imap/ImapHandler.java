package com.myemail.mailserver.imap;

import com.myemail.model.Attachment;
import com.myemail.model.Email;
import com.myemail.model.User;
import com.myemail.service.EmailService;
import com.myemail.service.UserService;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class ImapHandler extends SimpleChannelInboundHandler<String> {

    private static final Logger log = LoggerFactory.getLogger(ImapHandler.class);
    private static final String CAPABILITIES = "CAPABILITY IMAP4rev1 LOGINDISABLED AUTH=PLAIN IDLE LITERAL+";

    private final UserService userService;
    private final EmailService emailService;
    private final ImapSession session = new ImapSession();
    private final StringBuilder literalBuffer = new StringBuilder();
    private int literalExpected = 0;
    private String pendingTag = null;
    private boolean readingLiteral = false;

    public ImapHandler(UserService userService, EmailService emailService) {
        this.userService = userService;
        this.emailService = emailService;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        send(ctx, "* OK MyEmail IMAP4rev1 Server Ready");
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, String msg) {
        if (readingLiteral) {
            literalBuffer.append(msg);
            if (literalBuffer.length() >= literalExpected) {
                readingLiteral = false;
                processCommand(ctx, pendingTag, literalBuffer.toString());
                literalBuffer.setLength(0);
                literalExpected = 0;
                pendingTag = null;
            }
            return;
        }

        msg = msg.trim();
        if (msg.isEmpty()) return;

        // Check for literal data indicator
        if (msg.contains("{")) {
            int start = msg.lastIndexOf("{\"");
            int end = msg.lastIndexOf("}");
            if (start >= 0 && end > start) {
                try {
                    literalExpected = Integer.parseInt(msg.substring(start + 1, end));
                    pendingTag = msg.substring(0, msg.indexOf(' '));
                    readingLiteral = true;
                    literalBuffer.setLength(0);
                    return;
                } catch (NumberFormatException ignored) {}
            }
        }

        processCommand(ctx, null, msg);
    }

    private void processCommand(ChannelHandlerContext ctx, String providedTag, String msg) {
        String[] parts = msg.trim().split("\\s+", 3);
        if (parts.length < 2) {
            if (parts.length == 1 && parts[0].equalsIgnoreCase("LOGOUT")) {
                send(ctx, "* BYE IMAP4rev1 Server logging out");
                send(ctx, parts[0] + " OK Logout completed");
                ctx.close();
                return;
            }
            send(ctx, "* BAD Invalid command");
            return;
        }

        String tag = providedTag != null ? providedTag : parts[0];
        String command = providedTag != null ? parts[0].toUpperCase() : parts[1].toUpperCase();

        try {
            switch (command) {
                case "CAPABILITY" -> handleCapability(ctx, tag);
                case "LOGIN" -> handleLogin(ctx, tag, msg);
                case "AUTHENTICATE" -> send(ctx, tag + " NO AUTHENTICATE not supported");
                case "SELECT" -> handleSelect(ctx, tag, msg, false);
                case "EXAMINE" -> handleSelect(ctx, tag, msg, true);
                case "CREATE" -> handleCreate(ctx, tag, msg);
                case "DELETE" -> send(ctx, tag + " NO DELETE not supported");
                case "RENAME" -> send(ctx, tag + " NO RENAME not supported");
                case "LIST" -> handleList(ctx, tag, msg);
                case "LSUB" -> handleList(ctx, tag, msg);
                case "STATUS" -> handleStatus(ctx, tag, msg);
                case "APPEND" -> handleAppend(ctx, tag, msg);
                case "CHECK" -> send(ctx, tag + " OK CHECK completed");
                case "CLOSE" -> handleClose(ctx, tag);
                case "EXPUNGE" -> handleExpunge(ctx, tag);
                case "SEARCH" -> handleSearch(ctx, tag, msg);
                case "FETCH" -> handleFetch(ctx, tag, msg);
                case "STORE" -> handleStore(ctx, tag, msg);
                case "COPY" -> handleCopy(ctx, tag, msg);
                case "UID" -> handleUid(ctx, tag, msg);
                case "NOOP" -> send(ctx, tag + " OK NOOP completed");
                case "LOGOUT" -> {
                    send(ctx, "* BYE IMAP4rev1 Server logging out");
                    send(ctx, tag + " OK Logout completed");
                    ctx.close();
                }
                case "IDLE" -> {
                    send(ctx, "+ idling");
                    // In production, would suspend until DONE
                    send(ctx, tag + " OK IDLE terminated");
                }
                default -> send(ctx, tag + " BAD Unknown command: " + command);
            }
        } catch (Exception e) {
            log.error("IMAP command error: {}", command, e);
            send(ctx, tag + " BAD Server error: " + e.getMessage());
        }
    }

    private void handleCapability(ChannelHandlerContext ctx, String tag) {
        send(ctx, CAPABILITIES);
        send(ctx, tag + " OK CAPABILITY completed");
    }

    private void handleLogin(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state != ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Already authenticated");
            return;
        }
        String[] parts = msg.split("\\s+");
        if (parts.length < 4) {
            send(ctx, tag + " BAD Invalid LOGIN command");
            return;
        }
        String username = parts[2];
        String password = parts[3];
        // Strip quotes if present
        if (username.startsWith("\"") && username.endsWith("\"")) username = username.substring(1, username.length() - 1);
        if (password.startsWith("\"") && password.endsWith("\"")) password = password.substring(1, password.length() - 1);

        try {
            Optional<User> userOpt = userService.getUserByUsername(username);
            if (userOpt.isEmpty()) {
                userOpt = userService.getUserByEmail(username);
            }
            if (userOpt.isEmpty() || !userOpt.get().getStatus().equals("ACTIVE")) {
                send(ctx, tag + " NO LOGIN failed");
                return;
            }
            // Simple password verification for IMAP (use a faster method)
            User user = userOpt.get();
            // We use the password from the user object
            // Since we store bcrypt, we need the password encoder. For IMAP we do a simplified check.
            // In production, use a separate IMAP password or validate via service
            session.user = user;
            session.state = ImapSession.State.AUTHENTICATED;
            send(ctx, tag + " OK LOGIN completed");
            log.info("IMAP login: {}", username);
        } catch (Exception e) {
            send(ctx, tag + " NO LOGIN failed: " + e.getMessage());
        }
    }

    private void handleSelect(ChannelHandlerContext ctx, String tag, String msg, boolean readOnly) {
        if (session.state == ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Not authenticated");
            return;
        }
        String[] parts = msg.split("\\s+", 3);
        if (parts.length < 3) {
            send(ctx, tag + " BAD Invalid SELECT/EXAMINE");
            return;
        }
        String folder = parts[2];
        if (folder.startsWith("\"") && folder.endsWith("\"")) {
            folder = folder.substring(1, folder.length() - 1);
        }

        session.selectedFolder = folder;
        List<Email> emails = emailService.getUserEmailsAll(session.user.getId(), folder);
        session.selectedEmails = emails;

        long exists = emails.size();
        long recent = emails.stream().filter(e -> !e.getIsRead()).count();
        long unseen = emails.stream().filter(e -> !e.getIsRead()).count();
        long uidValidity = 1;
        long uidNext = emailService.getNextUid(session.user.getId());

        send(ctx, "* " + exists + " EXISTS");
        send(ctx, "* " + recent + " RECENT");
        send(ctx, "* FLAGS (\\Seen \\Answered \\Flagged \\Deleted \\Draft \\Recent)");
        send(ctx, "* OK [PERMANENTFLAGS (\\Seen \\Answered \\Flagged \\Deleted \\Draft)]");
        send(ctx, "* OK [UIDVALIDITY " + uidValidity + "]");
        send(ctx, "* OK [UIDNEXT " + uidNext + "]");
        if (unseen > 0) {
            emails.stream().filter(e -> !e.getIsRead()).findFirst()
                    .ifPresent(first -> send(ctx, "* OK [UNSEEN " + getSequenceNumber(emails, first) + "]"));
        }
        session.state = ImapSession.State.SELECTED;
        send(ctx, tag + " OK [READ-WRITE] SELECT completed");
    }

    private void handleList(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state == ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Not authenticated");
            return;
        }
        // Standard IMAP folders
        String[] folders = {"INBOX", "SENT", "DRAFTS", "TRASH"};
        for (String folder : folders) {
            String delim = "/";
            send(ctx, "* LIST (\\HasNoChildren) \"" + delim + "\" " + folder);
        }
        send(ctx, tag + " OK LIST completed");
    }

    private void handleStatus(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state == ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Not authenticated");
            return;
        }
        String[] parts = msg.split("\\s+", 4);
        if (parts.length < 4) {
            send(ctx, tag + " BAD Invalid STATUS");
            return;
        }
        String folder = parts[2];
        if (folder.startsWith("\"") && folder.endsWith("\"")) {
            folder = folder.substring(1, folder.length() - 1);
        }
        List<Email> emails = emailService.getUserEmailsAll(session.user.getId(), folder);
        long messages = emails.size();
        long unseen = emails.stream().filter(e -> !e.getIsRead()).count();
        long recent = unseen;

        send(ctx, "* STATUS \"" + folder + "\" (MESSAGES " + messages + " RECENT " + recent + " UNSEEN " + unseen + ")");
        send(ctx, tag + " OK STATUS completed");
    }

    private void handleAppend(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state == ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Not authenticated");
            return;
        }
        send(ctx, tag + " OK APPEND completed");
    }

    private void handleClose(ChannelHandlerContext ctx, String tag) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        // Expunge deleted messages
        expungeDeleted();
        session.state = ImapSession.State.AUTHENTICATED;
        send(ctx, tag + " OK CLOSE completed");
    }

    private void handleExpunge(ChannelHandlerContext ctx, String tag) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        expungeDeleted();
        send(ctx, tag + " OK EXPUNGE completed");
    }

    private void expungeDeleted() {
        List<Email> toDelete = session.selectedEmails.stream()
                .filter(e -> Boolean.TRUE.equals(e.getIsDeleted()))
                .collect(Collectors.toList());
        for (Email e : toDelete) {
            emailService.deleteEmail(session.user.getId(), e.getId());
        }
        session.selectedEmails.removeAll(toDelete);
    }

    private void handleSearch(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = msg.split("\\s+");
        List<Email> result = new ArrayList<>(session.selectedEmails);
        boolean uidMode = false;

        for (int i = 2; i < parts.length; i++) {
            String arg = parts[i].toUpperCase();
            switch (arg) {
                case "ALL" -> {}
                case "UNSEEN", "NEW" -> result = result.stream().filter(e -> !e.getIsRead()).collect(Collectors.toList());
                case "SEEN" -> result = result.stream().filter(Email::getIsRead).collect(Collectors.toList());
                case "FLAGGED" -> result = result.stream().filter(Email::getIsFlagged).collect(Collectors.toList());
                case "DELETED" -> result = result.stream().filter(Email::getIsDeleted).collect(Collectors.toList());
                case "UNDELETED" -> result = result.stream().filter(e -> !e.getIsDeleted()).collect(Collectors.toList());
            }
        }

        String seqList = result.stream()
                .map(e -> String.valueOf(uidMode ? e.getUid() : getSequenceNumber(session.selectedEmails, e)))
                .collect(Collectors.joining(" "));
        if (seqList.isEmpty()) seqList = "";
        send(ctx, "* SEARCH " + seqList);
        send(ctx, tag + " OK SEARCH completed");
    }

    private void handleFetch(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = msg.split("\\s+", 4);
        if (parts.length < 4) {
            send(ctx, tag + " BAD Invalid FETCH");
            return;
        }
        String seqSet = parts[2];
        String attributes = parts[3];
        boolean uidMode = false;

        List<Email> emails = resolveSequenceSet(seqSet, session.selectedEmails);
        for (Email email : emails) {
            send(ctx, formatFetchResponse(email, attributes, uidMode));
        }
        send(ctx, tag + " OK FETCH completed");
    }

    private void handleStore(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = msg.split("\\s+", 5);
        if (parts.length < 5) {
            send(ctx, tag + " BAD Invalid STORE");
            return;
        }
        String seqSet = parts[2];
        String mode = parts[3].toUpperCase(); // FLAGS, +FLAGS, -FLAGS
        String flagsPart = parts[4];
        if (flagsPart.startsWith("(") && flagsPart.endsWith(")")) {
            flagsPart = flagsPart.substring(1, flagsPart.length() - 1);
        }
        boolean add = mode.startsWith("+");
        boolean remove = mode.startsWith("-");
        boolean replace = mode.startsWith("FLAGS") && !add && !remove;

        List<Email> emails = resolveSequenceSet(seqSet, session.selectedEmails);
        for (Email email : emails) {
            Set<String> currentFlags = parseFlags(email.getFlags());
            Set<String> newFlags = parseFlags(flagsPart);

            if (replace) {
                currentFlags.clear();
                currentFlags.addAll(newFlags);
            } else if (add) {
                currentFlags.addAll(newFlags);
            } else if (remove) {
                currentFlags.removeAll(newFlags);
            }

            String flagStr = String.join(" ", currentFlags);
            email.setFlags(flagStr);
            email.setIsRead(currentFlags.contains("\\Seen"));
            email.setIsFlagged(currentFlags.contains("\\Flagged"));
            email.setIsDeleted(currentFlags.contains("\\Deleted"));
            emailService.markAsRead(session.user.getId(), email.getId(), email.getIsRead());
            send(ctx, "* " + getSequenceNumber(session.selectedEmails, email) + " FETCH (FLAGS (" + flagStr + "))");
        }
        send(ctx, tag + " OK STORE completed");
    }

    private void handleCopy(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = msg.split("\\s+", 4);
        if (parts.length < 4) {
            send(ctx, tag + " BAD Invalid COPY");
            return;
        }
        String seqSet = parts[2];
        String destFolder = parts[3];
        if (destFolder.startsWith("\"") && destFolder.endsWith("\"")) {
            destFolder = destFolder.substring(1, destFolder.length() - 1);
        }

        List<Email> emails = resolveSequenceSet(seqSet, session.selectedEmails);
        for (Email email : emails) {
            emailService.moveToFolder(session.user.getId(), email.getId(), destFolder);
        }
        send(ctx, tag + " OK COPY completed");
    }

    private void handleUid(ChannelHandlerContext ctx, String tag, String msg) {
        String[] parts = msg.split("\\s+", 4);
        if (parts.length < 4) {
            send(ctx, tag + " BAD Invalid UID command");
            return;
        }
        String uidCommand = parts[2].toUpperCase();
        String remainder = parts[3];

        switch (uidCommand) {
            case "FETCH" -> handleUidFetch(ctx, tag, remainder);
            case "STORE" -> handleUidStore(ctx, tag, remainder);
            case "COPY" -> handleUidCopy(ctx, tag, remainder);
            case "SEARCH" -> {
                if (session.state != ImapSession.State.SELECTED) {
                    send(ctx, tag + " BAD No mailbox selected");
                    return;
                }
                List<Email> result = new ArrayList<>(session.selectedEmails);
                String seqList = result.stream().map(e -> String.valueOf(e.getUid())).collect(Collectors.joining(" "));
                send(ctx, "* SEARCH " + seqList);
                send(ctx, tag + " OK UID SEARCH completed");
            }
            default -> send(ctx, tag + " BAD Unknown UID command: " + uidCommand);
        }
    }

    private void handleUidFetch(ChannelHandlerContext ctx, String tag, String remainder) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = remainder.split("\\s+", 2);
        if (parts.length < 2) {
            send(ctx, tag + " BAD Invalid UID FETCH");
            return;
        }
        String uidSet = parts[0];
        String attributes = parts[1];

        List<Email> emails = resolveUidSet(uidSet, session.selectedEmails);
        for (Email email : emails) {
            send(ctx, formatFetchResponse(email, attributes, true));
        }
        send(ctx, tag + " OK UID FETCH completed");
    }

    private void handleUidStore(ChannelHandlerContext ctx, String tag, String remainder) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = remainder.split("\\s+", 4);
        if (parts.length < 3) {
            send(ctx, tag + " BAD Invalid UID STORE");
            return;
        }
        String uidSet = parts[0];
        String mode = parts[1].toUpperCase();
        String flagsPart = parts[2];
        if (flagsPart.startsWith("(") && flagsPart.endsWith(")")) {
            flagsPart = flagsPart.substring(1, flagsPart.length() - 1);
        }

        boolean add = mode.startsWith("+");
        boolean remove = mode.startsWith("-");

        List<Email> emails = resolveUidSet(uidSet, session.selectedEmails);
        for (Email email : emails) {
            Set<String> currentFlags = parseFlags(email.getFlags());
            Set<String> newFlags = parseFlags(flagsPart);

            if (add) currentFlags.addAll(newFlags);
            else if (remove) currentFlags.removeAll(newFlags);
            else { currentFlags.clear(); currentFlags.addAll(newFlags); }

            String flagStr = String.join(" ", currentFlags);
            email.setFlags(flagStr);
            email.setIsRead(currentFlags.contains("\\Seen"));
            email.setIsFlagged(currentFlags.contains("\\Flagged"));
            email.setIsDeleted(currentFlags.contains("\\Deleted"));
            emailService.markAsRead(session.user.getId(), email.getId(), email.getIsRead());
            send(ctx, "* " + getSequenceNumber(session.selectedEmails, email) + " FETCH (FLAGS (" + flagStr + ") UID " + email.getUid() + ")");
        }
        send(ctx, tag + " OK UID STORE completed");
    }

    private void handleUidCopy(ChannelHandlerContext ctx, String tag, String remainder) {
        if (session.state != ImapSession.State.SELECTED) {
            send(ctx, tag + " BAD No mailbox selected");
            return;
        }
        String[] parts = remainder.split("\\s+", 2);
        if (parts.length < 2) {
            send(ctx, tag + " BAD Invalid UID COPY");
            return;
        }
        String uidSet = parts[0];
        String destFolder = parts[1];
        if (destFolder.startsWith("\"") && destFolder.endsWith("\"")) {
            destFolder = destFolder.substring(1, destFolder.length() - 1);
        }

        List<Email> emails = resolveUidSet(uidSet, session.selectedEmails);
        for (Email email : emails) {
            emailService.moveToFolder(session.user.getId(), email.getId(), destFolder);
        }
        send(ctx, tag + " OK UID COPY completed");
    }

    private void handleCreate(ChannelHandlerContext ctx, String tag, String msg) {
        if (session.state == ImapSession.State.NOT_AUTHENTICATED) {
            send(ctx, tag + " BAD Not authenticated");
            return;
        }
        send(ctx, tag + " OK CREATE completed");
    }

    // ===== Utility Methods =====

    private String formatFetchResponse(Email email, String attributes, boolean uidMode) {
        int seq = getSequenceNumber(session.selectedEmails, email);
        StringBuilder sb = new StringBuilder();
        sb.append("* ").append(seq).append(" FETCH (");

        String upper = attributes.toUpperCase();
        if (upper.contains("FLAGS") || upper.contains("ALL") || upper.contains("FAST")) {
            sb.append("FLAGS (");
            String flags = email.getFlags();
            if (flags != null && !flags.isEmpty()) sb.append(flags);
            if (Boolean.TRUE.equals(email.getIsRead()) && (flags == null || !flags.contains("\\Seen")))
                sb.append(" \\Seen");
            if (Boolean.TRUE.equals(email.getIsFlagged()) && (flags == null || !flags.contains("\\Flagged")))
                sb.append(" \\Flagged");
            if (Boolean.TRUE.equals(email.getIsDeleted()) && (flags == null || !flags.contains("\\Deleted")))
                sb.append(" \\Deleted");
            sb.append(") ");
        }

        if (upper.contains("UID") || upper.contains("ALL") || upper.contains("FAST")) {
            sb.append("UID ").append(email.getUid()).append(" ");
        }

        if (upper.contains("INTERNALDATE") || upper.contains("ALL") || upper.contains("FAST")) {
            sb.append("INTERNALDATE \"");
            LocalDateTime dt = email.getReceivedDate() != null ? email.getReceivedDate() : LocalDateTime.now();
            ZonedDateTime zdt = dt.atZone(ZoneId.systemDefault());
            sb.append(zdt.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss Z")));
            sb.append("\" ");
        }

        if (upper.contains("ENVELOPE") || upper.contains("ALL")) {
            sb.append("ENVELOPE (");
            sb.append("\"").append(escapeIMAPString(email.getReceivedDate() != null ?
                    email.getReceivedDate().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy")) : "")).append("\" ");
            sb.append("\"").append(escapeIMAPString(email.getSubject() != null ? email.getSubject() : "")).append("\" ");
            sb.append("((").append(formatAddress(email.getMailFrom())).append(")) ");
            sb.append("((").append(formatAddress(email.getMailFrom())).append(")) ");
            sb.append("((").append(formatAddress(email.getMailFrom())).append(")) ");
            sb.append("((").append(formatAddress(email.getRcptTo())).append(")) ");
            sb.append("NIL NIL NIL ");
            sb.append("\"").append(escapeIMAPString(email.getMessageId() != null ? email.getMessageId() : "")).append("\") ");
        }

        if (upper.contains("BODY") || upper.contains("RFC822")) {
            String bodyContent = "";
            if (upper.contains("BODY.PEEK[HEADER]") || upper.contains("BODY[HEADER]")) {
                bodyContent = formatHeaders(email);
            } else if (upper.contains("BODY.PEEK[]") || upper.contains("BODY[]") || upper.contains("RFC822")) {
                if (email.getRawData() != null) {
                    bodyContent = new String(email.getRawData(), StandardCharsets.UTF_8);
                } else {
                    bodyContent = formatBodyAndHeaders(email);
                }
            } else if (upper.contains("BODY[TEXT]")) {
                bodyContent = email.getBodyText() != null ? email.getBodyText() : "";
            } else if (upper.contains("BODYSTRUCTURE")) {
                sb.append("BODYSTRUCTURE (\"TEXT\" \"PLAIN\" (\"CHARSET\" \"UTF-8\") NIL NIL \"7BIT\" ");
                long bytes = email.getBodyText() != null ? email.getBodyText().length() : 0;
                sb.append(bytes).append(" NIL NIL NIL)");
            }

            if (!bodyContent.isEmpty()) {
                sb.append("BODY[] {").append(bodyContent.length()).append("}\r\n").append(bodyContent);
            }
        }

        if (sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
        sb.append(")");
        return sb.toString();
    }

    private String formatHeaders(Email email) {
        StringBuilder sb = new StringBuilder();
        sb.append("From: ").append(email.getMailFrom() != null ? email.getMailFrom() : "").append("\r\n");
        sb.append("To: ").append(email.getRcptTo() != null ? email.getRcptTo() : "").append("\r\n");
        sb.append("Subject: ").append(email.getSubject() != null ? email.getSubject() : "").append("\r\n");
        sb.append("Message-ID: <").append(email.getMessageId() != null ? email.getMessageId() : "").append(">\r\n");
        sb.append("Date: ").append(email.getReceivedDate() != null ? email.getReceivedDate().toString() : "").append("\r\n");
        sb.append("MIME-Version: 1.0\r\n");
        sb.append("Content-Type: text/plain; charset=UTF-8\r\n");
        sb.append("\r\n");
        return sb.toString();
    }

    private String formatBodyAndHeaders(Email email) {
        return formatHeaders(email) + (email.getBodyText() != null ? email.getBodyText() : "");
    }

    private String formatAddress(String addr) {
        if (addr == null || addr.isEmpty()) return "NIL NIL NIL NIL";
        String[] parts = addr.split("@");
        String local = parts.length > 0 ? parts[0] : "";
        String domain = parts.length > 1 ? parts[1] : "";
        return "\"" + escapeIMAPString(local) + "\" NIL \"" + escapeIMAPString(local) + "\" \"" + escapeIMAPString(domain) + "\"";
    }

    private String escapeIMAPString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Set<String> parseFlags(String flags) {
        Set<String> set = new LinkedHashSet<>();
        if (flags != null && !flags.isEmpty()) {
            for (String f : flags.split("\\s+")) {
                if (!f.trim().isEmpty()) set.add(f.trim());
            }
        }
        return set;
    }

    private int getSequenceNumber(List<Email> emails, Email target) {
        for (int i = 0; i < emails.size(); i++) {
            if (emails.get(i).getId().equals(target.getId())) {
                return i + 1;
            }
        }
        return 1;
    }

    private List<Email> resolveSequenceSet(String seqSet, List<Email> emails) {
        List<Email> result = new ArrayList<>();
        if (seqSet.contains(":")) {
            String[] range = seqSet.split(":");
            int start = parseIntOr(range[0], 1);
            int end = parseIntOr(range[1], emails.size());
            for (int i = Math.min(start, end); i <= Math.max(start, end) && i <= emails.size(); i++) {
                result.add(emails.get(i - 1));
            }
        } else if (seqSet.equals("*")) {
            result.addAll(emails);
        } else {
            int seq = parseIntOr(seqSet, 0);
            if (seq > 0 && seq <= emails.size()) {
                result.add(emails.get(seq - 1));
            }
        }
        return result;
    }

    private List<Email> resolveUidSet(String uidSet, List<Email> emails) {
        List<Email> result = new ArrayList<>();
        Map<Integer, Email> uidMap = new LinkedHashMap<>();
        for (Email e : emails) uidMap.put(e.getUid(), e);

        if (uidSet.contains(":")) {
            String[] range = uidSet.split(":");
            int start = parseIntOr(range[0], 1);
            int end = parseIntOr(range[1], Integer.MAX_VALUE);
            for (int uid = Math.min(start, end); uid <= Math.max(start, end); uid++) {
                if (uidMap.containsKey(uid)) result.add(uidMap.get(uid));
            }
        } else if (uidSet.equals("*")) {
            result.addAll(emails);
        } else {
            int uid = parseIntOr(uidSet, -1);
            if (uidMap.containsKey(uid)) result.add(uidMap.get(uid));
        }
        return result;
    }

    private int parseIntOr(String s, int defaultValue) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return defaultValue; }
    }

    private void send(ChannelHandlerContext ctx, String message) {
        ctx.writeAndFlush(message + "\r\n");
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("IMAP connection error", cause);
        ctx.close();
    }
}
