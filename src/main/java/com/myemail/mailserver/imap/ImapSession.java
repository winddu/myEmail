package com.myemail.mailserver.imap;

import com.myemail.model.Domain;
import com.myemail.model.Email;
import com.myemail.model.User;

import java.util.List;

class ImapSession {
    enum State { NOT_AUTHENTICATED, AUTHENTICATED, SELECTED }

    State state = State.NOT_AUTHENTICATED;
    User user;
    String selectedFolder = "INBOX";
    List<Email> selectedEmails = List.of();
}
