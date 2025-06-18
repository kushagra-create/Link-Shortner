package org.jana.urlshortnersb.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailServiceImpl implements EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private TemplateEngine templateEngine;

    @Value("${frontend.url}")
    private String frontendUrl;

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetToken) throws MessagingException {
        String resetLink = frontendUrl + "/reset-password?token=" + resetToken;
        
        // Prepare the Thymeleaf context
        Context context = new Context();
        context.setVariable("resetLink", resetLink);
        
        // Process the template
        String htmlContent = templateEngine.process("password-reset-email", context);
        
        // Create and send email
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setTo(toEmail);
        helper.setSubject("Password Reset Request");
        helper.setText(htmlContent, true); // true = HTML
        
        mailSender.send(message);
    }
}
