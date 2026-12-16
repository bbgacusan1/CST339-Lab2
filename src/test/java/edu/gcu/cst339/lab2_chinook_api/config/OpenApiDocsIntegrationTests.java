package edu.gcu.cst339.lab2_chinook_api.config;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

// Lab 5 Branch 8: the OpenAPI docs describe HTTP Basic so Swagger UI shows an Authorize button.
// Lab 6 Branch 7: the docs require a signed-in USER or ADMIN (Lab 5 policy), so these tests run as a
// mock USER, and the docs must list the query endpoint and its record without any artist/track API.
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "USER")
class OpenApiDocsIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void docsDefineHttpBasicSecurityScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"));
    }

    @Test
    void basicAuthAppliesToEveryEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.security[0]", hasKey("basicAuth")));
    }

    @Test
    void writeEndpointsDocumentUnauthorizedAndForbidden() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/albums'].post.responses", hasKey("401")))
                .andExpect(jsonPath("$.paths['/api/albums'].post.responses", hasKey("403")))
                .andExpect(jsonPath("$.paths['/api/albums/{id}'].delete.responses", hasKey("403")));
    }

    // Without credentials the OpenAPI document is not served (Swagger requires login).
    @Test
    @WithAnonymousUser
    void anonymousCannotReadApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    // The Lab 6 Swagger checkpoint: the query endpoint, its filter parameters and the AlbumSummary
    // schema (with trackCount) are documented, and there is no public artist or track API.
    @Test
    void docsListSummariesEndpointAndRecord() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/albums'].get.parameters[*].name", hasItem("title")))
                .andExpect(jsonPath("$.paths['/api/albums/summaries'].get.parameters[*].name",
                        hasItems("artistName", "title")))
                .andExpect(jsonPath("$.components.schemas.AlbumSummary.properties", hasKey("artistName")))
                .andExpect(jsonPath("$.components.schemas.AlbumSummary.properties", hasKey("trackCount")))
                .andExpect(jsonPath("$.components.schemas.AlbumSummary.properties", hasKey("totalMilliseconds")))
                .andExpect(jsonPath("$.paths", not(hasKey("/api/artists"))))
                .andExpect(jsonPath("$.paths", not(hasKey("/api/tracks"))));
    }
}
