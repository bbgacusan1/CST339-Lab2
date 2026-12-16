package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import edu.gcu.cst339.lab2_chinook_api.config.SecurityConfig;

/**
 * Focused web-layer slice for the Lab 6 query endpoints: no database, no repository.
 * AlbumService is a Mockito stub, so each test controls exactly what the controller gets back,
 * and the JSON contract (Page shape, filters, summary fields) is checked without the 347-row catalog.
 * SecurityConfig is imported so the Lab 5 rules still apply. Mock users use roles = "USER"
 * because SecurityConfig checks hasRole (ROLE_USER), not hasAuthority("USER").
 */
@WebMvcTest(AlbumController.class)
@Import(SecurityConfig.class)
@WithMockUser(roles = "USER")
class AlbumControllerSliceTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AlbumService albumService;

    private static Page<AlbumDto> albumPage(Pageable pageable, long total, AlbumDto... albums) {
        return new PageImpl<>(List.of(albums), pageable, total);
    }

    // ---- GET /api/albums: paged collection ----

    // Fails if someone returns List<AlbumDto> or List<Album> again: a bare array has no content or totalElements.
    @Test
    void collectionReturnsPageJsonNotArray() throws Exception {
        Pageable pageable = PageRequest.of(0, 2);
        when(albumService.findAll(any(), any(Pageable.class))).thenReturn(
                albumPage(pageable, 347, new AlbumDto(1, "Album A", 1), new AlbumDto(2, "Album B", 2)));

        mockMvc.perform(get("/api/albums").param("size", "2").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].artistId").value(1))
                .andExpect(jsonPath("$.totalElements").value(347))
                .andExpect(jsonPath("$.size").value(2));
    }

    // A bare GET /api/albums still pages: @PageableDefault hands the service page 0, size 20.
    @Test
    void collectionUsesDefaultPageSize20() throws Exception {
        when(albumService.findAll(any(), any(Pageable.class))).thenReturn(albumPage(PageRequest.of(0, 20), 0));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

        mockMvc.perform(get("/api/albums").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(albumService).findAll(isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
    }

    // The controller passes the title through; the service and repository do the filtering.
    @Test
    void titleFilterIsPassedToService() throws Exception {
        when(albumService.findAll(eq("greatest"), any(Pageable.class))).thenReturn(
                albumPage(PageRequest.of(0, 20), 1, new AlbumDto(10, "Greatest Hits", 5)));

        mockMvc.perform(get("/api/albums").param("title", "greatest").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Greatest Hits"));

        verify(albumService).findAll(eq("greatest"), any(Pageable.class));
    }

    // No match is an empty page (200), not an error.
    @Test
    void titleFilterWithNoMatchIsEmptyPage() throws Exception {
        when(albumService.findAll(eq("zzz"), any(Pageable.class))).thenReturn(albumPage(PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/albums").param("title", "zzz").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ---- GET /api/albums/summaries: query record ----

    // The query message has artistName and trackCount, never artistId (it is not AlbumDto).
    @Test
    void summariesJsonHasArtistNameAndTrackCount() throws Exception {
        Pageable pageable = PageRequest.of(0, 20);
        when(albumService.findSummaries(any(), any(), any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(new AlbumSummary(1, "For Those About To Rock We Salute You", "AC/DC", 10L, 2400000L)), pageable, 347));

        mockMvc.perform(get("/api/albums/summaries").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].albumId").value(1))
                .andExpect(jsonPath("$.content[0].artistName").value("AC/DC"))
                .andExpect(jsonPath("$.content[0].trackCount").value(10))
                .andExpect(jsonPath("$.content[0].totalMilliseconds").value(2400000))
                .andExpect(jsonPath("$.content[0].artistId").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(347));
    }

    // artistName and paging reach the service; filtering happens below the controller.
    @Test
    void summariesPassArtistNameAndPaging() throws Exception {
        when(albumService.findSummaries(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 5), 0));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

        mockMvc.perform(get("/api/albums/summaries").param("artistName", "ac/dc").param("size", "5")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(albumService).findSummaries(isNull(), eq("ac/dc"), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
    }

    // /summaries must hit getSummaries, not /{id} (which would try to turn "summaries" into an Integer).
    @Test
    void summariesNotTreatedAsId() throws Exception {
        when(albumService.findSummaries(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/albums/summaries").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(albumService, never()).findById(any());
    }

    // ---- Lab 5 security still applies in the slice ----

    // No credentials: the Lab 5 filter chain answers 401 before the controller (and the stub) is reached.
    @Test
    @WithAnonymousUser
    void anonymousCannotGetSummaries() throws Exception {
        mockMvc.perform(get("/api/albums/summaries").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        verify(albumService, never()).findSummaries(any(), any(), any(Pageable.class));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotGetCollection() throws Exception {
        mockMvc.perform(get("/api/albums").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }
}
