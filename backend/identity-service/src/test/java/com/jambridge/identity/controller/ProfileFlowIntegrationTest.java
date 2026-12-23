package com.jambridge.identity.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProfileFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record RegisteredUser(String userId, String token) {
    }

    private RegisteredUser register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "strongPassword123"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new RegisteredUser(
                json.get("user").get("id").asText(),
                json.get("accessToken").asText()
        );
    }

    @Test
    void requiresAuthenticationForProfileEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/profiles/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsNotFoundBeforeProfileIsCreated() throws Exception {
        RegisteredUser alice = register("alice.profile@example.com");

        mockMvc.perform(get("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + alice.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:not-found"));
    }

    @Test
    void createsReadsUpdatesAndPreventsDuplicateProfile() throws Exception {
        RegisteredUser alice = register("alice.crud@example.com");

        String createBody = """
                {
                  "displayName": "  Alice Keys  ",
                  "bio": "Session keyboardist and producer",
                  "experienceLevel": "ADVANCED",
                  "collaborationMode": "HYBRID",
                  "city": "  Addis Ababa ",
                  "country": "Ethiopia",
                  "musicalRoles": ["keyboardist", " Producer "],
                  "genres": ["Jazz", "  Neo-Soul "],
                  "skills": ["Ableton Live", "Rhodes"]
                }
                """;

        mockMvc.perform(post("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + alice.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(alice.userId()))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.displayName").value("Alice Keys"))
                .andExpect(jsonPath("$.city").value("Addis Ababa"))
                .andExpect(jsonPath("$.discoverable").value(true))
                .andExpect(jsonPath("$.musicalRoles[0]").value("KEYBOARDIST"))
                .andExpect(jsonPath("$.musicalRoles[1]").value("PRODUCER"))
                .andExpect(jsonPath("$.genres[0]").value("Jazz"))
                .andExpect(jsonPath("$.genres[1]").value("Neo-Soul"));

        // Duplicate create returns 409 Conflict
        mockMvc.perform(post("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + alice.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:conflict"));

        // Full update replaces collections cleanly
        String updateBody = """
                {
                  "displayName": "Alice Synth",
                  "bio": " ",
                  "experienceLevel": "PROFESSIONAL",
                  "collaborationMode": "REMOTE",
                  "city": "Berlin",
                  "country": "Germany",
                  "discoverable": true,
                  "musicalRoles": ["synthesist"],
                  "genres": ["Ambient"],
                  "skills": ["Modular Synth"]
                }
                """;

        mockMvc.perform(put("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + alice.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Alice Synth"))
                .andExpect(jsonPath("$.bio").doesNotExist())
                .andExpect(jsonPath("$.experienceLevel").value("PROFESSIONAL"))
                .andExpect(jsonPath("$.collaborationMode").value("REMOTE"))
                .andExpect(jsonPath("$.musicalRoles.length()").value(1))
                .andExpect(jsonPath("$.musicalRoles[0]").value("SYNTHESIST"))
                .andExpect(jsonPath("$.genres[0]").value("Ambient"))
                .andExpect(jsonPath("$.skills[0]").value("Modular Synth"));
    }

    @Test
    void enforcesDiscoverabilityForOtherUsersWhileOwnerRetainsAccess() throws Exception {
        RegisteredUser owner = register("owner.hidden@example.com");
        RegisteredUser viewer = register("viewer@example.com");

        mockMvc.perform(post("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Private Drummer",
                                  "experienceLevel": "INTERMEDIATE",
                                  "collaborationMode": "REMOTE",
                                  "musicalRoles": ["DRUMMER"]
                                }
                                """))
                .andExpect(status().isCreated());

        // Visible to another user while discoverable = true
        mockMvc.perform(get("/api/v1/profiles/" + owner.userId())
                        .header("Authorization", "Bearer " + viewer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Private Drummer"));

        // Hide profile
        mockMvc.perform(patch("/api/v1/profiles/me/discoverability")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"discoverable": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discoverable").value(false));

        // Owner still sees it
        mockMvc.perform(get("/api/v1/profiles/" + owner.userId())
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discoverable").value(false));

        // Other user receives 404 (does not leak existence of hidden profile)
        mockMvc.perform(get("/api/v1/profiles/" + owner.userId())
                        .header("Authorization", "Bearer " + viewer.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:not-found"));
    }

    @Test
    void validatesRequiredProfileFields() throws Exception {
        RegisteredUser bob = register("bob.invalid@example.com");

        mockMvc.perform(post("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + bob.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "",
                                  "experienceLevel": null,
                                  "collaborationMode": "REMOTE",
                                  "musicalRoles": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:validation"))
                .andExpect(jsonPath("$.errors.displayName").exists())
                .andExpect(jsonPath("$.errors.experienceLevel").exists())
                .andExpect(jsonPath("$.errors.musicalRoles").exists());
    }
}
