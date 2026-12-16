package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// POST/PUT/DELETE on /api/** are ADMIN only, so every test here runs as a mock ADMIN.
// The USER and anonymous cases are in AlbumSecurityIntegrationTests.
// No csrf() needed: SecurityConfig ignores CSRF for /api/**.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class AlbumIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AlbumRepository albumRepository;

    @Test
    void getByIdReturnsAlbum() throws Exception {
        mockMvc.perform(get("/api/albums/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.albumId").value(1))
                .andExpect(jsonPath("$.title").value("For Those About To Rock We Salute You"))
                .andExpect(jsonPath("$.artistId").value(1));
    }

    // ---- Paging (Lab 6 Branch 1) ----

    // No query string at all: @PageableDefault must supply page 0, size 20.
    @Test
    void getAllReturnsFirstPageByDefault() throws Exception {
        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(20))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.first").value(true));
    }

    // totalElements comes from a COUNT query, so it is the whole catalog, not the page size.
    @Test
    void getAllReportsCatalogTotal() throws Exception {
        int total = (int) albumRepository.count();

        mockMvc.perform(get("/api/albums").param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(total))
                .andExpect(jsonPath("$.totalElements").value(not(20)));
    }

    // Sorted by albumId so the order is predictable: page 0 starts at 1, page 1 starts at 21.
    @Test
    void secondPageIsDifferentSlice() throws Exception {
        int total = (int) albumRepository.count();

        mockMvc.perform(get("/api/albums").param("page", "0").param("size", "20").param("sort", "albumId"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].albumId").value(1));

        mockMvc.perform(get("/api/albums").param("page", "1").param("size", "20").param("sort", "albumId"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.content[0].albumId").value(21))
                .andExpect(jsonPath("$.totalElements").value(total));
    }

    // page=0 + size + sort = a top N. Punctuation sorts before letters.
    @Test
    void sortByTitleReturnsTop20() throws Exception {
        mockMvc.perform(get("/api/albums").param("page", "0").param("size", "20").param("sort", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(20))
                .andExpect(jsonPath("$.content[0].title").value("...And Justice For All"))
                .andExpect(jsonPath("$.sort.sorted").value(true));
    }

    @Test
    void sortByTitleDescReversesOrder() throws Exception {
        mockMvc.perform(get("/api/albums").param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value(not("...And Justice For All")));
    }

    // Same endpoint, bigger page: a top 50 needs no new code.
    @Test
    void sizeParameterChangesPageSize() throws Exception {
        mockMvc.perform(get("/api/albums").param("size", "50").param("sort", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(50))
                .andExpect(jsonPath("$.size").value(50));
    }

    // ---- Title filter (Lab 6 Branch 2) ----

    // Every row matches, and the total is the match count, not the catalog.
    @Test
    void titleFilterReturnsOnlyMatches() throws Exception {
        int total = (int) albumRepository.count();

        mockMvc.perform(get("/api/albums").param("title", "greatest").param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", everyItem(containsStringIgnoringCase("greatest"))))
                .andExpect(jsonPath("$.totalElements", greaterThan(0)))
                .andExpect(jsonPath("$.totalElements", lessThan(total)));
    }

    @Test
    void titleFilterIsCaseInsensitive() throws Exception {
        mockMvc.perform(get("/api/albums").param("title", "GREATEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThan(0)))
                .andExpect(jsonPath("$.content[*].title", everyItem(containsStringIgnoringCase("greatest"))));
    }

    // No match is an empty page, not a 404.
    @Test
    void titleFilterWithNoMatchReturnsEmptyPage() throws Exception {
        mockMvc.perform(get("/api/albums").param("title", "zzz-no-such-album"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.empty").value(true));
    }

    // A filter with many matches still pages instead of dumping them.
    @Test
    void titleFilterStillPages() throws Exception {
        mockMvc.perform(get("/api/albums").param("title", "a").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.totalElements", greaterThan(5)));
    }

    // ?title= (blank) is treated as no filter, so it pages the whole catalog.
    @Test
    void blankTitleReturnsFullCatalog() throws Exception {
        int total = (int) albumRepository.count();

        mockMvc.perform(get("/api/albums").param("title", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(total));
    }

    // ---- Album summaries: join (Lab 6 Branch 3) ----

    // The literal /summaries path wins over /{id}; otherwise this would be a 400 type mismatch.
    @Test
    void summariesReturnArtistNameFromJoin() throws Exception {
        mockMvc.perform(get("/api/albums/summaries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].albumId").value(1))
                .andExpect(jsonPath("$.content[0].title").value("For Those About To Rock We Salute You"))
                .andExpect(jsonPath("$.content[0].artistName").value("AC/DC"))
                .andExpect(jsonPath("$.content[0].artistId").doesNotExist());
    }

    // Paged from the start: 20 rows, total is the full album count.
    @Test
    void summariesArePaged() throws Exception {
        int total = (int) albumRepository.count();

        mockMvc.perform(get("/api/albums/summaries").param("page", "1").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(20))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.totalElements").value(total));
    }

    // AlbumDto is unchanged: CRUD still carries artistId, never artistName.
    @Test
    void albumDtoStillHasArtistIdNotName() throws Exception {
        mockMvc.perform(get("/api/albums/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artistId").value(1))
                .andExpect(jsonPath("$.artistName").doesNotExist());
    }

    // Artist is query infrastructure only: there is no public artist API.
    @Test
    void thereIsNoArtistApi() throws Exception {
        mockMvc.perform(get("/api/artists"))
                .andExpect(status().isNotFound());
    }

    // ---- Album summaries: artist-name filter (Lab 6 Branch 4) ----

    // Only AC/DC's albums, and the total is the match count, not the catalog.
    @Test
    void summariesFilterByArtistName() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "ac/dc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].artistName", everyItem(equalTo("AC/DC"))));
    }

    @Test
    void summariesArtistFilterIsCaseInsensitive() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "IRON MAIDEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThan(0)))
                .andExpect(jsonPath("$.content[*].artistName", everyItem(equalTo("Iron Maiden"))));
    }

    // No match is an empty page, not a 404.
    @Test
    void summariesArtistFilterWithNoMatchReturnsEmptyPage() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "zzz-no-such-artist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.empty").value(true));
    }

    // A filter with many matches still pages instead of dumping them.
    @Test
    void summariesArtistFilterStillPages() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "iron maiden").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.totalElements", greaterThan(5)));
    }

    // artistName and title combine in the same query: AC/DC + "let" is only "Let There Be Rock".
    @Test
    void summariesCombineArtistAndTitleFilters() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "ac/dc").param("title", "let"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].albumId").value(4))
                .andExpect(jsonPath("$.content[0].title").value("Let There Be Rock"));
    }

    // ---- Album summaries: track count aggregate (Lab 6 Branch 5) ----

    @Test
    void summariesIncludeTrackCount() throws Exception {
        mockMvc.perform(get("/api/albums/summaries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].albumId").value(1))
                .andExpect(jsonPath("$.content[0].artistName").value("AC/DC"))
                .andExpect(jsonPath("$.content[0].trackCount").value(10))
                .andExpect(jsonPath("$.content[0].totalMilliseconds", greaterThan(0)));
    }

    // Album grain: AC/DC is 2 rows (one per album with its count), not 18 rows (one per track).
    @Test
    void summariesStayAtAlbumGrain() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").param("artistName", "ac/dc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].trackCount").value(10))
                .andExpect(jsonPath("$.content[1].trackCount").value(8));
    }

    // LEFT JOIN: an album with no tracks still appears, with trackCount 0. The test transaction rolls it back.
    @Test
    void summaryForAlbumWithNoTracksShowsZero() throws Exception {
        albumRepository.saveAndFlush(new Album("Zero Track Test Album", 1));

        mockMvc.perform(get("/api/albums/summaries").param("title", "Zero Track Test Album"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].trackCount").value(0))
                .andExpect(jsonPath("$.content[0].totalMilliseconds").value(0));
    }

    // Track is query infrastructure only: there is no public track API.
    @Test
    void thereIsNoTrackApi() throws Exception {
        mockMvc.perform(get("/api/tracks"))
                .andExpect(status().isNotFound());
    }

    @Test
    void postCreatesAlbum() throws Exception {
        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Integration Test Album", "artistId": 1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.albumId").isNumber())
                .andExpect(jsonPath("$.title").value("Integration Test Album"));
    }

    @Test
    void putUpdatesAlbum() throws Exception {
        Album album = albumRepository.save(new Album("Temp Album", 1));
        Integer id = album.getAlbumId();

        mockMvc.perform(put("/api/albums/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Updated Album Title", "artistId": 1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.albumId").value(id))
                .andExpect(jsonPath("$.title").value("Updated Album Title"));
    }

    @Test
    void deleteRemovesAlbum() throws Exception {
        Album album = albumRepository.save(new Album("Temp Album", 1));
        Integer id = album.getAlbumId();

        mockMvc.perform(delete("/api/albums/" + id))
                .andExpect(status().isNoContent());
        assertThat(albumRepository.existsById(id)).isFalse();
    }
}

