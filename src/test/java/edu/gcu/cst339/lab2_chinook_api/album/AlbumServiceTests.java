package edu.gcu.cst339.lab2_chinook_api.album;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AlbumServiceTests {

    @Mock
    private AlbumRepository albumRepository;

    @InjectMocks
    private AlbumService albumService;

    @Test
    void findByIdReturnsDtoWhenFound() {
        when(albumRepository.findById(1)).thenReturn(Optional.of(new Album("Test Album", 5)));

        AlbumDto result = albumService.findById(1);

        assertThat(result.title()).isEqualTo("Test Album");
        assertThat(result.artistId()).isEqualTo(5);
    }

    // The service must pass the Pageable straight to the repository (PostgreSQL does the paging),
    // never call findAll() with no arguments, and keep the totals when it maps to DTOs.
    @Test
    void findAllPagesInRepositoryAndMapsToDtos() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by("title"));
        Page<Album> albums = new PageImpl<>(
                List.of(new Album("Album A", 1), new Album("Album B", 2)), pageable, 347);
        when(albumRepository.findAll(pageable)).thenReturn(albums);

        Page<AlbumDto> result = albumService.findAll(null, pageable);

        assertThat(result.getContent()).extracting(AlbumDto::title).containsExactly("Album A", "Album B");
        assertThat(result.getTotalElements()).isEqualTo(347);
        assertThat(result.getSize()).isEqualTo(2);
        verify(albumRepository).findAll(pageable);
        verify(albumRepository, never()).findAll();
    }

    // A title must go to the filtered repository query (the database filters), trimmed,
    // and the plain findAll(Pageable) must not be used and then filtered in Java.
    @Test
    void findAllWithTitleUsesFilteredQuery() {
        Pageable pageable = PageRequest.of(0, 20);
        when(albumRepository.findByTitleContainingIgnoreCase("greatest", pageable))
                .thenReturn(new PageImpl<>(List.of(new Album("Greatest Hits", 1)), pageable, 1));

        Page<AlbumDto> result = albumService.findAll("  greatest ", pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(AlbumDto::title).containsExactly("Greatest Hits");
        verify(albumRepository, never()).findAll(any(Pageable.class));
    }

    // A blank title means "no filter", so ?title= pages the whole catalog instead of matching nothing.
    @Test
    void findAllWithBlankTitleUsesPlainPaging() {
        Pageable pageable = PageRequest.of(0, 20);
        when(albumRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 347));

        albumService.findAll("   ", pageable);

        verify(albumRepository).findAll(pageable);
        verify(albumRepository, never()).findByTitleContainingIgnoreCase(any(), any());
    }

    // The service hands paging straight to the repository's join query and returns the records unchanged.
    // No filters become "" so the single query matches every album.
    @Test
    void findSummariesUsesJoinQueryWithPageable() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by("albumId"));
        when(albumRepository.findSummaries("", "", pageable))
                .thenReturn(new PageImpl<>(List.of(new AlbumSummary(1, "For Those About To Rock We Salute You", "AC/DC", 10L, 2400000L)), pageable, 347));

        Page<AlbumSummary> result = albumService.findSummaries(null, null, pageable);

        assertThat(result.getContent().get(0).artistName()).isEqualTo("AC/DC");
        assertThat(result.getTotalElements()).isEqualTo(347);
        verify(albumRepository).findSummaries("", "", pageable);
    }

    // Filters are trimmed and passed to the repository (the database filters, not Java);
    // a blank title is treated as no filter.
    @Test
    void findSummariesTrimsArtistName() {
        Pageable pageable = PageRequest.of(0, 20);
        when(albumRepository.findSummaries("", "ac/dc", pageable))
                .thenReturn(new PageImpl<>(List.of(new AlbumSummary(1, "For Those About To Rock We Salute You", "AC/DC", 10L, 2400000L)), pageable, 1));

        Page<AlbumSummary> result = albumService.findSummaries("   ", "  ac/dc ", pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(albumRepository).findSummaries("", "ac/dc", pageable);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(albumRepository.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> albumService.findById(999))
                .isInstanceOf(AlbumNotFoundException.class);
    }

    @Test
    void createSavesNewAlbum() {
        when(albumRepository.save(any(Album.class))).thenAnswer(call -> call.getArgument(0));

        AlbumDto result = albumService.create(new AlbumDto(null, "New Album", 3));

        assertThat(result.title()).isEqualTo("New Album");
        verify(albumRepository).save(any(Album.class));
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(albumRepository.existsById(999)).thenReturn(false);

        assertThatThrownBy(() -> albumService.delete(999))
                .isInstanceOf(AlbumNotFoundException.class);
        verify(albumRepository, never()).deleteById(any());
    }
}
