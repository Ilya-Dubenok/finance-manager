package org.example.finmanager.adapter.inbound.web.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

public class AuthApiTest extends ApiTestSupport {

  private static final String ME = "/api/me";
  private static final String READER = "reader";
  private static final String INVALID_CREDENTIALS_ID = "B-101";
  private static final String BASIC_CHALLENGE = "Basic realm=\"finance-manager\"";

  @Test
  public void meReturnsLoginAndBalanceForValidCredentials() throws Exception {
    get(READER, ME)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.login").value(READER))
        .andExpect(jsonPath("$.balance").value(0));
  }

  @Test
  public void requestWithoutCredentialsIsUnauthorizedWithChallenge() throws Exception {
    mvc.perform(MockMvcRequestBuilders.get(ME))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BASIC_CHALLENGE))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.errorId").value(INVALID_CREDENTIALS_ID))
        .andExpect(jsonPath("$.title").value("INVALID_CREDENTIALS"));
  }

  @Test
  public void wrongPasswordIsUnauthorized() throws Exception {
    mvc.perform(withAuthorization(basic(READER, "wrong")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorId").value(INVALID_CREDENTIALS_ID));
  }

  @Test
  public void unknownUserIsUnauthorized() throws Exception {
    mvc.perform(withAuthorization(basic("nobody", "pw-nobody")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  public void loginIsCaseSensitive() throws Exception {
    mvc.perform(withAuthorization(basic("READER", passwordOf(READER))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  public void malformedAuthorizationHeadersAreUnauthorized() throws Exception {
    String[] headers = {"Basic !!!not-base64", "Basic Zm9v", "Bearer abc", "Basic"};
    for (String header : headers) {
      mvc.perform(withAuthorization(header)).andExpect(status().isUnauthorized());
    }
  }

  private MockHttpServletRequestBuilder withAuthorization(String header) {
    return MockMvcRequestBuilders.get(ME).header(HttpHeaders.AUTHORIZATION, header);
  }
}
