package com.jambridge.identity.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class MusicianDiscoveryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record RegisteredUser(String userId, String token) {
    }

    private RegisteredUser registerWithProfile(String email, String profileJson) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "strongPassword123"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        RegisteredUser user = new RegisteredUser(
                json.get("user").get("id").asText(),
                json.get("accessToken").asText()
        );

        mockMvc.perform(post("/api/v1/profiles/me")
                        .header("Authorization", "Bearer " + user.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson))
                .andExpect(status().isCreated());
        return user;
    }

    @Test
    void filtersByMultipleCriteriaWithoutDuplicatesAndExcludesHiddenProfiles() throws Exception {
        RegisteredUser alice = registerWithProfile("disc.alice@example.com", """
                {
                  "displayName": "Alice Synth",
                  "bio": "Analog synth specialist for film scores",
                  "experienceLevel": "ADVANCED",
                  "collaborationMode": "REMOTE",
                  "city": "Addis Ababa",
                  "country": "Ethiopia",
                  "discoverable": true,
                  "musicalRoles": ["PRODUCER", "KEYBOARDIST"],
                  "genres": ["Jazz", "Synthwave"],
                  "skills": ["Ableton Live", "Sound Design"]
                }
                """);

        registerWithProfile("disc.bob@example.com", """
                {
                  "displayName": "Bob Drums",
                  "bio": "Pocket groove drummer",
                  "experienceLevel": "INTERMEDIATE",
                  "collaborationMode": "ONSITE",
                  "city": "London",
                  "country": "UK",
                  "discoverable": true,
                  "musicalRoles": ["DRUMMER"],
                  "genres": ["Rock"],
                  "skills": ["Live Recording"]
                }
                """);

        registerWithProfile("disc.hidden@example.com", """
                {
                  "displayName": "Hidden Synth",
                  "bio": "Analog synth ghost",
                  "experienceLevel": "ADVANCED",
                  "collaborationMode": "REMOTE",
                  "city": "Addis Ababa",
                  "country": "Ethiopia",
                  "discoverable": false,
                  "musicalRoles": ["PRODUCER", "KEYBOARDIST"],
                  "genres": ["Jazz", "Synthwave"],
                  "skills": ["Ableton Live"]
                }
                """);

        // Matching BOTH roles for Alice must still return Alice exactly ONCE (totalElements = 1)
        mockMvc.perform(get("/api/v1/musicians")
                        .header("Authorization", "Bearer " + alice.token())
                        .param("role", "producer", "keyboardist")
                        .param("genre", "synthwave")
                        .param("skill", "ableton live")
                        .param("experienceLevel", "ADVANCED")
                        .param("collaborationMode", "REMOTE")
                        .param("city", "addis ababa")
                        .param("country", "ethiopia")
                        .param("q", "analog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].displayName").value("Alice Synth"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist());
    }

    @Test
    void paginatesDeterministicallyAndClampsPageSize() throws Exception {
        RegisteredUser viewer = registerWithProfile("page.charlie@example.com", """
                {
                  "displayName": "Charlie Bass",
                  "experienceLevel": "BEGINNER",
                  "collaborationMode": "REMOTE",
                  "discoverable": true,
                  "musicalRoles": ["BASSIST"]
                }
                """);
        registerWithProfile("page.alice@example.com", """
                {
                  "displayName": "Alice Vox",
                  "experienceLevel": "BEGINNER",
                  "collaborationMode": "REMOTE",
                  "discoverable": true,
                  "musicalRoles": ["VOCALIST"]
                }
                """);
        registerWithProfile("page.bob@example.com", """
                {
                  "displayName": "Bob Guitar",
                  "experienceLevel": "BEGINNER",
                  "collaborationMode": "REMOTE",
                  "discoverable": true,
                  "musicalRoles": ["GUITARIST"]
                }
                """);

        mockMvc.perform(get("/api/v1/musicians")
                        .header("Authorization", "Bearer " + viewer.token())
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false))
                .andExpect(jsonPath("$.content[0].displayName").value("Alice Vox"))
                .andExpect(jsonPath("$.content[1].displayName").value("Bob Guitar"));

        mockMvc.perform(get("/api/v1/musicians")
                        .header("Authorization", "Bearer " + viewer.token())
                        .param("page", "1")
                        .param("size", "2")
                        .param("sortBy", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true))
                .andExpect(jsonPath("$.content[0].displayName").value("Charlie Bass"));

        // Oversized page size is clamped to 50
        mockMvc.perform(get("/api/v1/musicians")
                        .header("Authorization", "Bearer " + viewer.token())
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void batchLookupReturnsSummariesAndRespectsDiscoverability() throws Exception {
        RegisteredUser owner = registerWithProfile("batch.owner@example.com", """
                {
                  "displayName": "Owner Hidden",
                  "experienceLevel": "PROFESSIONAL",
                  "collaborationMode": "HYBRID",
                  "discoverable": false,
                  "musicalRoles": ["COMPOSER"]
                }
                """);
        RegisteredUser publicUser = registerWithProfile("batch.public@example.com", """
                {
                  "displayName": "Public Violin",
                  "bio": "Should not appear in lightweight summary",
                  "experienceLevel": "ADVANCED",
                  "collaborationMode": "REMOTE",
                  "discoverable": true,
                  "musicalRoles": ["VIOLINIST"]
                }
                """);

        String requestBody = """
                {"userIds": ["%s", "%s"]}
                """.formatted(owner.userId(), publicUser.userId());

        // Another caller sees only the discoverable user
        mockMvc.perform(post("/api/v1/profiles/batch")
                        .header("Authorization", "Bearer " + publicUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(publicUser.userId()))
                .andExpect(jsonPath("$[0].displayName").value("Public Violin"))
                .andExpect(jsonPath("$[0].bio").doesNotExist())
                .andExpect(jsonPath("$[0].email").doesNotExist());

        // Owner sees both their own hidden profile and the discoverable profile
        mockMvc.perform(post("/api/v1/profiles/batch")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
