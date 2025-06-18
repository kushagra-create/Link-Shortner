package org.jana.urlshortnersb.service;

import jakarta.mail.MessagingException;

public interface EmailService {
    void sendPasswordResetEmail(String toEmail, String resetToken) throws MessagingException;
}
