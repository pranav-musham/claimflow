package com.claimflow.auth;

import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private String body(String email, String password, String fullName) {
        return """
               {"email": "%s", "password": "%s", "fullName": "%s"}
               """.formatted(email, password, fullName);
    }

    @Test
    void registersEmployeeAndHashesPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body(" CF9-New@Test.com ", "s3cretPass!", "New User")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("cf9-new@test.com"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User saved = userRepository.findByEmailIgnoreCase("cf9-new@test.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("s3cretPass!");
        assertThat(passwordEncoder.matches("s3cretPass!", saved.getPasswordHash())).isTrue();
    }

    @Test
    void duplicateEmailInAnyCaseReturns409() throws Exception {
        userRepository.save(new User("cf9-taken@test.com", "x", "Taken", Role.EMPLOYEE));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("CF9-TAKEN@test.com", "s3cretPass!", "Someone")))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotChooseOwnRole() throws Exception {
        String sneaky = """
                {"email": "cf9-sneaky@test.com", "password": "s3cretPass!",
                 "fullName": "Sneaky", "role": "ADMIN"}
                """;
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(sneaky))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));
    }

    @Test
    void invalidInputReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("not-an-email", "short", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.fullName").exists());
    }
}