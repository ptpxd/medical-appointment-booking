package hu.medicalappointment.booking.identity.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IdentityRateLimiterTest {
 @Test
 void databaseFailureStopsIdentityRequestInsteadOfBypassingProtection() throws Exception {
  JdbcTemplate jdbc = mock(JdbcTemplate.class);
  when(jdbc.queryForObject("SELECT secret FROM identity_rate_limit_secret WHERE id=true", UUID.class))
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));
  var request = new MockHttpServletRequest("POST", "/login");
  request.setRemoteAddr("192.0.2.1");
  var response = new MockHttpServletResponse();
  var chain = new MockFilterChain();

  new IdentityRateLimiter(jdbc).filter().doFilter(request, response, chain);

  assertThat(response.getStatus()).isEqualTo(503);
  assertThat(chain.getRequest()).isNull();
 }
}
