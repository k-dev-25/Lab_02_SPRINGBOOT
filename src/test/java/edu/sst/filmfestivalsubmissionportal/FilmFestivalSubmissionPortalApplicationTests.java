package edu.sst.filmfestivalsubmissionportal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FilmFestivalSubmissionPortalApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void sampleWalkthroughWorksEndToEnd() throws Exception {
        long miraId = createProfile("""
                {
                  "name": "Mira Sen",
                  "email": "mira@example.test",
                  "bio": "Independent documentary filmmaker",
                  "tags": ["documentary"]
                }
                """);

        long nightMarketId = createListing("""
                {
                  "title": "Night Market",
                  "synopsis": "Short documentary about an evening market",
                  "tags": ["short-film"],
                  "ownerId": %d
                }
                """.formatted(miraId));

        mockMvc.perform(get("/api/profiles/{id}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId))
                .andExpect(jsonPath("$.name").value("Mira Sen"))
                .andExpect(jsonPath("$.email").value("mira@example.test"))
                .andExpect(jsonPath("$.bio").value("Independent documentary filmmaker"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("documentary")));

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) miraId)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "DoCuMeNtArY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) miraId)));

        mockMvc.perform(get("/api/listings/{id}", nightMarketId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(nightMarketId))
                .andExpect(jsonPath("$.title").value("Night Market"))
                .andExpect(jsonPath("$.synopsis").value("Short documentary about an evening market"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("short-film")))
                .andExpect(jsonPath("$.ownerId").value(miraId));

        mockMvc.perform(get("/api/listings/search").param("tag", "SHORT-FILM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) nightMarketId)));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(nightMarketId));
    }

    @Test
    void profilePutReplacesFullEditableStateAndPatchPreservesUnspecifiedAndExplicitNullFields() throws Exception {
        long profileId = createProfile("""
                {
                  "name": "Aarav Patel",
                  "email": "aarav@example.test",
                  "bio": "Original bio",
                  "tags": ["drama", "DRAMA", "indie"]
                }
                """);

        mockMvc.perform(get("/api/profiles/{id}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", hasSize(2)));

        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": null,
                                  "email": null,
                                  "bio": "Updated bio",
                                  "tags": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId))
                .andExpect(jsonPath("$.name").value("Aarav Patel"))
                .andExpect(jsonPath("$.email").value("aarav@example.test"))
                .andExpect(jsonPath("$.bio").value("Updated bio"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("drama", "indie")));

        mockMvc.perform(put("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Aarav K. Patel",
                                  "email": "AARAV@example.test"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId))
                .andExpect(jsonPath("$.name").value("Aarav K. Patel"))
                .andExpect(jsonPath("$.email").value("aarav@example.test"))
                .andExpect(jsonPath("$.bio").value(nullValue()))
                .andExpect(jsonPath("$.tags", hasSize(0)));
    }

    @Test
    void listingPutAndPatchFollowUpdateAndOwnerRules() throws Exception {
        long ownerOne = createProfile("""
                {
                  "name": "Owner One",
                  "email": "owner1@example.test",
                  "tags": ["fiction"]
                }
                """);
        long ownerTwo = createProfile("""
                {
                  "name": "Owner Two",
                  "email": "owner2@example.test",
                  "tags": ["animation"]
                }
                """);

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", ownerTwo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        long entryId = createListing("""
                {
                  "title": "River Lights",
                  "synopsis": "Initial synopsis",
                  "tags": ["feature", "drama"],
                  "ownerId": %d
                }
                """.formatted(ownerOne));

        mockMvc.perform(patch("/api/listings/{id}", entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": null,
                                  "synopsis": "Revised synopsis",
                                  "ownerId": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(entryId))
                .andExpect(jsonPath("$.title").value("River Lights"))
                .andExpect(jsonPath("$.synopsis").value("Revised synopsis"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("feature", "drama")))
                .andExpect(jsonPath("$.ownerId").value(ownerOne));

        mockMvc.perform(put("/api/listings/{id}", entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "River Lights (Cut 2)",
                                  "ownerId": %d
                                }
                                """.formatted(ownerTwo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(entryId))
                .andExpect(jsonPath("$.title").value("River Lights (Cut 2)"))
                .andExpect(jsonPath("$.synopsis").value(nullValue()))
                .andExpect(jsonPath("$.tags", hasSize(0)))
                .andExpect(jsonPath("$.ownerId").value(ownerTwo));
    }

    @Test
    void errorCasesReturnExpectedStatusCodesAndEmptySearchReturnsEmptyArray() throws Exception {
        long existingId = createProfile("""
                {
                  "name": "Maya Rao",
                  "email": "maya@example.test",
                  "tags": ["thriller"]
                }
                """);

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Maya",
                                  "email": "MAYA@example.test"
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "email": "not-an-email"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bad Tag",
                                  "email": "badtag@example.test",
                                  "tags": ["valid", "   "]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", existingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search"))
                .andExpect(status().isBadRequest());

        long secondProfileId = createProfile("""
                {
                  "name": "Second Filmmaker",
                  "email": "second@example.test",
                  "tags": ["sci-fi"]
                }
                """);

        mockMvc.perform(put("/api/profiles/{id}", secondProfileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Second Filmmaker",
                                  "email": "MAYA@example.test"
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/profiles/{id}", secondProfileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "maya@example.test"
                                }
                                """))
                .andExpect(status().isConflict());

        long entryId = createListing("""
                {
                  "title": "Sample Entry",
                  "ownerId": %d
                }
                """.formatted(existingId));

        mockMvc.perform(patch("/api/listings/{id}", entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/listings/{id}", entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerId": 999999
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/profiles/search").param("tag", "no-such-tag-xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "no-such-tag-xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/{id}", 999999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/{id}", 999999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 999999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Orphan Film",
                                  "ownerId": 999999
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    private long createProfile(String json) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createListing(String json) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
