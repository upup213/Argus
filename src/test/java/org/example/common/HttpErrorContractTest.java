package org.example.common;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HttpErrorContractTest {
    @RestController
    static class Endpoint {
        record Body(int value) {}
        @GetMapping("/status/{code}") void status(@PathVariable int code) {
            throw new ResponseStatusException(HttpStatus.valueOf(code), "private-sensitive-detail");
        }
        @GetMapping("/time") void time(@RequestParam Instant at) {}
        @PostMapping("/body") void body(@RequestBody Body body) {}
        @GetMapping("/missing") void missing() throws org.springframework.web.servlet.resource.NoResourceFoundException {
            throw new org.springframework.web.servlet.resource.NoResourceFoundException(
                    org.springframework.http.HttpMethod.GET, "private-sensitive-detail");
        }
        @GetMapping("/unexpected") void unexpected() {
            throw new IllegalStateException("private-sensitive-detail");
        }
    }
    MockMvc mvc;
    @BeforeEach void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new Endpoint())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @Test void preservesDeclaredStatusWithoutLeakingReason() throws Exception {
        for (int code : new int[]{400,403,409}) {
            mvc.perform(get("/status/" + code)).andExpect(status().is(code))
                    .andExpect(jsonPath("$.code").value(code))
                    .andExpect(content().string(org.hamcrest.Matchers.not(
                            org.hamcrest.Matchers.containsString("private-sensitive-detail"))));
        }
    }
    @Test void malformedRequestsAreClientErrors() throws Exception {
        mvc.perform(get("/time")).andExpect(status().isBadRequest());
        mvc.perform(get("/time").param("at","invalid")).andExpect(status().isBadRequest());
        for (String body : new String[]{"", "{", "{\"value\":\"invalid\"}"}) {
            mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
    }
    @Test void missingStaticResourcesAreNotServerErrors() throws Exception {
        mvc.perform(get("/missing")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("not found"));
    }
    @Test void unexpectedErrorsStaySanitized() throws Exception {
        mvc.perform(get("/unexpected")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("internal error"));
    }
}
