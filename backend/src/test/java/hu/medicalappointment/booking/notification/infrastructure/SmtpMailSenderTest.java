package hu.medicalappointment.booking.notification.infrastructure;

import jakarta.mail.MessagingException;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmtpMailSenderTest {
 @Test
 void sendsMessageToConfiguredLocalSmtpServer() throws Exception {
  try (var server = new ServerSocket(0); var executor = Executors.newSingleThreadExecutor()) {
   var received = executor.submit(() -> {
    try (var socket = server.accept();
         var input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
         var output = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII)) {
     socket.setSoTimeout(5000);
     output.write("220 localhost ESMTP\r\n"); output.flush();
     var contents = new StringBuilder();
     String line;
     boolean data = false;
     while ((line = input.readLine()) != null) {
      if (data) {
       if (line.equals(".")) { output.write("250 accepted\r\n"); output.flush(); data = false; }
       else contents.append(line).append('\n');
      } else if (line.startsWith("EHLO")) {
       output.write("250-localhost\r\n250 8BITMIME\r\n"); output.flush();
      } else if (line.startsWith("MAIL FROM:") || line.startsWith("RCPT TO:")) {
       output.write("250 ok\r\n"); output.flush();
      } else if (line.equals("DATA")) {
       output.write("354 continue\r\n"); output.flush(); data = true;
      } else if (line.equals("QUIT")) {
       output.write("221 bye\r\n"); output.flush(); break;
      } else {
       output.write("250 ok\r\n"); output.flush();
      }
     }
     return contents.toString();
    }
   });
   UUID id = UUID.randomUUID();
   new SmtpMailSender("127.0.0.1", server.getLocalPort(), "sender@example.test", "", "", false)
       .send(id, "recipient@example.test", "Test", "Test message");
   assertThat(received.get(10, TimeUnit.SECONDS)).contains("Message-ID: <" + id + "@medical-appointment.local>")
       .contains("Test message");
  }
 }

 @Test
 void missingConfigurationFailsRatherThanReportingDelivery() {
  var sender = new SmtpMailSender("", 587, "", "", "", true);
  assertThatThrownBy(() -> sender.send(UUID.randomUUID(), "recipient@example.test", "Test", "Test"))
      .isInstanceOf(IllegalStateException.class);
 }

 @Test
 void tlsIsRequiredByDefaultBeforeSendingMail() throws Exception {
  try (var server = new ServerSocket(0); var executor = Executors.newSingleThreadExecutor()) {
   var commands = executor.submit(() -> {
    try (var socket = server.accept();
         var input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
         var output = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII)) {
     socket.setSoTimeout(5000);
     output.write("220 localhost ESMTP\r\n"); output.flush();
     var seen = new StringBuilder();
     String line;
     while ((line = input.readLine()) != null) {
      seen.append(line).append('\n');
      if (line.startsWith("EHLO")) output.write("250 localhost\r\n");
      else if (line.equals("QUIT")) { output.write("221 bye\r\n"); output.flush(); break; }
      else output.write("250 ok\r\n");
      output.flush();
     }
     return seen.toString();
    }
   });
   var sender = new SmtpMailSender("127.0.0.1", server.getLocalPort(), "sender@example.test", "", "", true);
   assertThatThrownBy(() -> sender.send(UUID.randomUUID(), "recipient@example.test", "Test", "Test"))
       .isInstanceOf(MessagingException.class);
   assertThat(commands.get(10, TimeUnit.SECONDS)).doesNotContain("MAIL FROM", "RCPT TO");
  }
 }
}
