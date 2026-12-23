package com.mediaportal.cms.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ErrorHandlingIntegrationTest extends AbstractIntegrationTest {

    @Test
    void unknownPathReturns404ApiErrorResponse() throws Exception {
        mockMvc.perform(get("/api/v1/unknown-endpoint"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.path").value("/api/v1/unknown-endpoint"))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void unsupportedHttpMethodReturns405ApiErrorResponse() throws Exception {
        mockMvc.perform(patch("/api/v1/articles"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.path").value("/api/v1/articles"))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void unsupportedMediaTypeReturns415ApiErrorResponse() throws Exception {
        mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text payload"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.error").value("Unsupported Media Type"))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.path").value("/api/v1/articles"))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }
}
