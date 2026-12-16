package hu.medicalappointment.booking.notification.infrastructure;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Properties;
import java.util.UUID;

@Component
public class SmtpMailSender {
 private final String host;
 private final int port;
 private final String from;
 private final String username;
 private final String password;
 private final boolean requireTls;

 public SmtpMailSender(@Value("${booking.mail.host:}") String host,
     @Value("${booking.mail.port:587}") int port, @Value("${booking.mail.from:}") String from,
     @Value("${booking.mail.username:}") String username, @Value("${booking.mail.password:}") String password,
     @Value("${booking.mail.require-tls:true}") boolean requireTls) {
  this.host = host;
  this.port = port;
  this.from = from;
  this.username = username;
  this.password = password;
  this.requireTls = requireTls;
 }

 public void send(UUID messageId, String recipient, String subject, String body) throws MessagingException {
  if (host.isBlank() || from.isBlank() || port < 1 || port > 65535
      || (username.isBlank() != password.isBlank()) || (!requireTls && !username.isBlank())) {
   throw new IllegalStateException("SMTP configuration is incomplete");
  }
  var properties = new Properties();
  properties.setProperty("mail.smtp.host", host);
  properties.setProperty("mail.smtp.port", Integer.toString(port));
  properties.setProperty("mail.smtp.connectiontimeout", "5000");
  properties.setProperty("mail.smtp.timeout", "5000");
  properties.setProperty("mail.smtp.writetimeout", "5000");
  properties.setProperty("mail.smtp.starttls.enable", Boolean.toString(requireTls));
  properties.setProperty("mail.smtp.starttls.required", Boolean.toString(requireTls));
  properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
  properties.setProperty("mail.smtp.auth", Boolean.toString(!username.isBlank()));
  var session = Session.getInstance(properties);
  var message = new MimeMessage(session) {
   @Override protected void updateMessageID() throws MessagingException {
    setHeader("Message-ID", "<" + messageId + "@medical-appointment.local>");
   }
  };
  var fromAddress = new InternetAddress(from, true);
  var toAddress = new InternetAddress(recipient, true);
  fromAddress.validate();
  toAddress.validate();
  message.setFrom(fromAddress);
  message.setRecipient(Message.RecipientType.TO, toAddress);
  message.setSubject(subject, "UTF-8");
  message.setText(body, "UTF-8");
  if (username.isBlank()) Transport.send(message);
  else Transport.send(message, username, password);
 }
}
