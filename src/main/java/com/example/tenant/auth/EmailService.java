package com.example.tenant.auth;

import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.UUID;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @Value("${app.email.from}")
    private String fromEmail;

    @Value("${app.email.sendgrid-api-key}")
    private String sendgridApiKey;

    @Value("${app.email.frontend-url}")
    private String frontendUrl;

    private final SendGrid sendGrid;

    public EmailService(@Value("${app.email.sendgrid-api-key}") String sendgridApiKey) {
        this.sendGrid = new SendGrid(sendgridApiKey);
    }

    public void sendVerificationEmail(String email, String token) {
        String subject = "Verify your email";
        String verificationLink = frontendUrl + "/verify?token=" + token;
        String htmlContent = "<p>Please verify your email by clicking the link: <a href=\"" + verificationLink + "\">Verify Email</a></p>";
        sendEmail(email, subject, htmlContent);
    }

    public void sendPasswordResetEmail(String email, String token) {
        String subject = "Reset your password";
        String resetLink = frontendUrl + "/reset-password?token=" + token;
        String htmlContent = "<p>Reset your password by clicking the link: <a href=\"" + resetLink + "\">Reset Password</a></p>";
        sendEmail(email, subject, htmlContent);
    }

    public void sendOtpEmail(String email, String otp) {
        String subject = "Your OTP code";
        String htmlContent = "<p>Your OTP code is: <strong>" + otp + "</strong></p><p>This code will expire in 5 minutes.</p>";
        sendEmail(email, subject, htmlContent);
    }

    public void sendInvitationEmail(String email, UUID orgId) {
        String subject = "You're invited to join an organization";
        String registerLink = frontendUrl + "/register";
        String htmlContent = "<p>You've been invited to join an organization. Please <a href=\"" + registerLink + "\">register</a> or log in to accept the invitation.</p>";
        sendEmail(email, subject, htmlContent);
    }

    public void sendInvitationEmailWithToken(String email, UUID orgId, String inviteToken) {
        String subject = "You're invited to join an organization";
        String inviteLink = frontendUrl + "/accept-invite?token=" + inviteToken;
        String htmlContent = "<p>You've been invited to join an organization on TenantX.</p>" +
                "<p>Click the link below to accept the invitation:</p>" +
                "<p><a href=\"" + inviteLink + "\">Accept Invitation</a></p>" +
                "<p>If you don't have an account yet, you'll be prompted to create one.</p>";
        sendEmail(email, subject, htmlContent);
    }

    private void sendEmail(String toEmail, String subject, String htmlContent) {
        logger.info("Attempting to send email to: {} with subject: {}", toEmail, subject);
        Email from = new Email(fromEmail);
        Email to = new Email(toEmail);
        Content content = new Content("text/html", htmlContent);
        Mail mail = new Mail(from, subject, to, content);

        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            logger.info("Sending request to SendGrid...");
            Response response = sendGrid.api(request);
            logger.info("Email sent successfully to {} with status: {} and body: {}", toEmail, response.getStatusCode(), response.getBody());
            if (response.getStatusCode() != 202) {
                logger.error("SendGrid returned non-202 status: {} with body: {}", response.getStatusCode(), response.getBody());
            }
        } catch (IOException ex) {
            logger.error("Failed to send email to {}: {}", toEmail, ex.getMessage(), ex);
        }
    }

    public String getFromEmail() {
        return fromEmail;
    }

    public String getFrontendUrl() {
        return frontendUrl;
    }
}