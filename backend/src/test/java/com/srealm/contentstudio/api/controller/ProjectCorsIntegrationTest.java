package com.srealm.contentstudio.api.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD;
import static org.springframework.http.HttpHeaders.ORIGIN;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectCorsIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void respondsToPreflightRequestsFromTheFrontendOrigin() throws Exception {
    mockMvc
        .perform(
            options("/api/projects")
                .header(ORIGIN, "http://localhost:9000")
                .header(ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type"))
        .andExpect(status().isOk())
        .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:9000"))
        .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")));
  }

  @Test
  void allowsPostRequestsFromTheFrontendOrigin() throws Exception {
    mockMvc
        .perform(
            post("/api/projects")
                .header(ORIGIN, "http://localhost:9000")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "projectName": "Cors Test Project",
                      "storyText": "This is a sufficiently long project story that satisfies validation and exercises the post request. It gives the backend enough narrative content to create a project and confirm that the CORS headers remain present on the actual POST response."
                    }
                    """))
        .andExpect(status().isCreated())
        .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:9000"));
  }
}
