package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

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
}
