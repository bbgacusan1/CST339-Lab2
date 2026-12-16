package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class AlbumRepositoryTests {
    @Autowired
    private AlbumRepository albumRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    // The automated version of the lab's pgAdmin check: trackCount equals a plain SQL COUNT for that album_id.
    @Test
    void findSummariesTrackCountMatchesDatabase() {
        Long expected = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM track WHERE album_id = ?", Long.class, 1);

        AlbumSummary first = albumRepository.findSummaries("", "", PageRequest.of(0, 1, Sort.by("albumId")))
                .getContent().get(0);

        assertThat(first.albumId()).isEqualTo(1);
        assertThat(first.trackCount()).isEqualTo(expected).isEqualTo(10L);
    }

    // LEFT JOIN keeps an album with no tracks, with trackCount 0. @Transactional rolls the temp album back.
    @Test
    @Transactional
    void albumWithNoTracksHasTrackCountZero() {
        albumRepository.saveAndFlush(new Album("Zero Track Test Album", 1));

        Page<AlbumSummary> page = albumRepository.findSummaries("Zero Track Test Album", "", PageRequest.of(0, 5));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).trackCount()).isZero();
        assertThat(page.getContent().get(0).totalMilliseconds()).isZero();
    }

    // Honors: totalMilliseconds equals a plain SQL SUM for that album_id, still one row per album.
    @Test
    void findSummariesTotalMillisecondsMatchesDatabase() {
        Long expected = jdbcTemplate.queryForObject(
                "SELECT SUM(milliseconds) FROM track WHERE album_id = ?", Long.class, 1);

        AlbumSummary first = albumRepository.findSummaries("", "", PageRequest.of(0, 1, Sort.by("albumId")))
                .getContent().get(0);

        assertThat(first.albumId()).isEqualTo(1);
        assertThat(first.totalMilliseconds()).isEqualTo(expected).isPositive();
    }
}
