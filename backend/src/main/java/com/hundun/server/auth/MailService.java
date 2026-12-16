package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * 邮件发送。只用于验证码（IMPLEMENTATION §11），SMTP 未配置时优雅降级。
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final AppProperties properties;

    public MailService(AppProperties properties) {
        this.properties = properties;
    }

    /**
     * SMTP 是否可用：开关打开 + 主机 + 发件人齐全，需要鉴权时还必须有授权码。
     * 少一样就算不可用——宁可让前端不显示「验证码」Tab，也别让它显示出来却发不出去。
     */
    public boolean isEnabled() {
        AppProperties.Mail mail = properties.getMail();
        if (!mail.isEnabled()) {
            return false;
        }
        if (mail.getSmtpHost() == null || mail.getSmtpHost().isBlank()) {
            return false;
        }
        if (mail.getUsername() == null || mail.getUsername().isBlank()) {
            return false;
        }
        return !mail.isSmtpAuth() || (mail.getAuthCode() != null && !mail.getAuthCode().isBlank());
    }

    public void send(String to, String subject, String text) {
        AppProperties.Mail mail = properties.getMail();
        try {
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(mail.getSmtpHost());
            sender.setPort(mail.getSmtpPort());
            if (mail.isSmtpAuth()) {
                sender.setUsername(mail.getUsername());
                sender.setPassword(mail.getAuthCode());
            }
            Properties props = sender.getJavaMailProperties();
            props.put("mail.smtp.auth", String.valueOf(mail.isSmtpAuth()));
            props.put("mail.smtp.ssl.checkserveridentity", "true");
            if (mail.isSmtpSsl()) {
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.starttls.enable", "false");
            } else {
                props.put("mail.smtp.starttls.enable", String.valueOf(mail.isSmtpStarttls()));
                props.put("mail.smtp.starttls.required", String.valueOf(mail.isSmtpStarttls()));
            }
            props.put("mail.smtp.connectiontimeout", "5000");
            props.put("mail.smtp.timeout", "5000");
            props.put("mail.smtp.writetimeout", "5000");

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mail.getUsername());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            sender.send(message);
        } catch (Exception ex) {
            log.error("Send mail failed: {}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "验证码发送失败，请稍后再试");
        }
    }
}
