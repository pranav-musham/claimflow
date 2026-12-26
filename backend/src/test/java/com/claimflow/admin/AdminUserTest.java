package com.claimflow.admin;

import com.claimflow.security.TokenService;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminUserTest {

    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired TokenService tokenService;
    @Autowired PasswordEncoder passwordEncoder;

    User admin;
    User maya;      // manager
    User alice;     // employee, reports to Maya

    @BeforeEach
    void setUp() {
        admin = userRepository.save(new User("cf15-admin@test.com", "x", "Ada Admin", Role.ADMIN));
        maya = userRepository.save(new User("cf15-maya@test.com", "x", "Maya", Role.MANAGER));
        User a = new User("cf15-alice@test.com", passwordEncoder.encode("alice-pass"), "Alice", Role.EMPLOYEE);
        a.setManager(maya);
        alice = userRepository.save(a);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issue(user).accessToken();
    }

    private org.springframework.test.web.servlet.ResultActions adminPatch(User target, String json) throws Exception {
        return mvc.perform(patch("/api/admin/users/{id}", target.getId()).header(AUTH, bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void nonAdminGets403() throws Exception {
        mvc.perform(get("/api/admin/users").header(AUTH, bearer(maya)))
                .andExpect(status().isForbidden());
    }

    @Test
    void listShowsManagerNames() throws Exception {
        mvc.perform(get("/api/admin/users").param("size", "500").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.email == 'cf15-alice@test.com')].managerName")
                        .value(hasItem("Maya")));
    }

    @Test
    void promoteAndAssignManager() throws Exception {
        User bob = userRepository.save(new User("cf15-bob@test.com", "x", "Bob", Role.EMPLOYEE));

        adminPatch(alice, "{\"role\": \"MANAGER\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        adminPatch(bob, "{\"managerId\": " + alice.getId() + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managerName").value("Alice"));
    }

    @Test
    void removeManager() throws Exception {
        adminPatch(alice, "{\"removeManager\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managerId").doesNotExist());
    }

    @Test
    void ownManagerReturns400() throws Exception {
        adminPatch(maya, "{\"managerId\": " + maya.getId() + "}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void managerMustHaveManagerRole() throws Exception {
        User bob = userRepository.save(new User("cf15-bob2@test.com", "x", "Bob", Role.EMPLOYEE));
        adminPatch(bob, "{\"managerId\": " + alice.getId() + "}")     // Alice is an EMPLOYEE
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportingCycleReturns409() throws Exception {
        adminPatch(alice, "{\"role\": \"MANAGER\"}").andExpect(status().isOk());
        // Maya manages Alice; now try to make Alice manage Maya
        adminPatch(maya, "{\"managerId\": " + alice.getId() + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This change would create a reporting cycle"));
    }

    @Test
    void cannotDemoteManagerWithReports() throws Exception {
        adminPatch(maya, "{\"role\": \"EMPLOYEE\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        adminPatch(admin, "{\"role\": \"EMPLOYEE\"}").andExpect(status().isConflict());
        adminPatch(admin, "{\"enabled\": false}").andExpect(status().isConflict());
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        adminPatch(alice, "{\"enabled\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"cf15-alice@test.com\", \"password\": \"alice-pass\"}"))
                .andExpect(status().isUnauthorized());
    }
}