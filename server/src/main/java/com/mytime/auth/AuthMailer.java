package com.mytime.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** 응답 시간으로 가입 여부가 드러나지 않도록, 저장을 마친 뒤 따로 보낸다. */
@Component
class AuthMailer {

    record Mail(String to, String subject, String text) {
    }

    private static final Logger log = LoggerFactory.getLogger(AuthMailer.class);

    private final MailSender sender;
    private final AuthProperties properties;

    AuthMailer(MailSender sender, AuthProperties properties) {
        this.sender = sender;
        this.properties = properties;
    }

    @Async
    @TransactionalEventListener
    public void send(Mail mail) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(mail.to());
        message.setSubject(mail.subject());
        message.setText(mail.text());
        try {
            sender.send(message);
        } catch (MailException e) {
            // 받는 사람의 주소가 로그에 남지 않도록 예외의 종류만 적는다.
            log.error("Failed to send auth mail: {}", e.getClass().getSimpleName());
        }
    }
}
