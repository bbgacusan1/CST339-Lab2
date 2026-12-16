package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@SpringBootTest
class AlbumRepositoryTests {
    @Autowired
    private AlbumRepository albumRepository;

    @Test
    void countReturnsAllChinookAlbums() {
        assertThat(albumRepository.count()).isEqualTo(347);
    }

    @Test
    void findByIdReturnsAlbum() {
        Album album = albumRepository.findById(1).orElseThrow();

        assertThat(album.getTitle()).isEqualTo("For Those About To Rock We Salute You");

        assertThat(album.getArtistId()).isEqualTo(1);
    }

    // The derived query filters in PostgreSQL: matches only, case-insensitive, total is the match count.
    @Test
    void findByTitleContainingIgnoreCaseFiltersInDatabase() {
        Page<Album> page = albumRepository.findByTitleContainingIgnoreCase("GREATEST", PageRequest.of(0, 5));

        assertThat(page.getTotalElements()).isGreaterThan(0).isLessThan(albumRepository.count());
        assertThat(page.getContent()).allSatisfy(album ->
                assertThat(album.getTitle()).containsIgnoringCase("greatest"));
    }

    // The JPQL join, the count query and the Artist mapping all work against PostgreSQL.
    @Test
    void findSummariesJoinsArtistName() {
        Page<AlbumSummary> page = albumRepository.findSummaries("", "", PageRequest.of(0, 5, Sort.by("albumId")));

        assertThat(page.getContent()).hasSize(5);
        assertThat(page.getTotalElements()).isEqualTo(albumRepository.count());
        AlbumSummary first = page.getContent().get(0);
        assertThat(first.albumId()).isEqualTo(1);
        assertThat(first.title()).isEqualTo("For Those About To Rock We Salute You");
        assertThat(first.artistName()).isEqualTo("AC/DC");
    }

    // The artist-name filter runs in the join query, and the count query uses the same WHERE.
    @Test
    void findSummariesFiltersByArtistNameInDatabase() {
        Page<AlbumSummary> page = albumRepository.findSummaries("", "ac/dc", PageRequest.of(0, 20, Sort.by("albumId")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(AlbumSummary::artistName).containsOnly("AC/DC");
        assertThat(page.getContent()).extracting(AlbumSummary::albumId).containsExactly(1, 4);
    }
}
