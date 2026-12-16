package edu.gcu.cst339.lab2_chinook_api.album;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
class AlbumService {

    private static final Logger log = LoggerFactory.getLogger(AlbumService.class);

    private final AlbumRepository albumRepository;

    AlbumService(AlbumRepository albumRepository) {
        this.albumRepository = albumRepository;
    }

    @Transactional(readOnly = true)
    Page<AlbumDto> findAll(String title, Pageable pageable) {
        log.debug("Finding albums title='{}' page {} size {} sort {}",
                title, pageable.getPageNumber(), pageable.getPageSize(), pageable.getSort());
        Page<Album> albums = StringUtils.hasText(title)
                ? albumRepository.findByTitleContainingIgnoreCase(title.trim(), pageable)
                : albumRepository.findAll(pageable);
        return albums.map(AlbumDto::fromEntity);
    }

    @Transactional(readOnly = true)
    Page<AlbumSummary> findSummaries(String title, String artistName, Pageable pageable) {
        log.debug("Finding album summaries title='{}' artistName='{}' page {} size {} sort {}",
                title, artistName, pageable.getPageNumber(), pageable.getPageSize(), pageable.getSort());
        return albumRepository.findSummaries(filterValue(title), filterValue(artistName), pageable);
    }

    // Missing or blank filter -> "" (LIKE '%%' matches everything); otherwise the trimmed text.
    private static String filterValue(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }

    @Transactional(readOnly = true)
    AlbumDto findById(Integer id) {
        log.debug("Finding album {}", id);
        return albumRepository.findById(id)
                .map(AlbumDto::fromEntity)
                .orElseThrow(() -> new AlbumNotFoundException(id));
    }

    @Transactional
    AlbumDto create(AlbumDto dto) {
        Album saved = albumRepository.save(new Album(dto.title(), dto.artistId()));
        log.info("Created album {}", saved.getAlbumId());
        return AlbumDto.fromEntity(saved);
    }

    @Transactional
    AlbumDto update(Integer id, AlbumDto dto) {
        Album album = albumRepository.findById(id)
                .orElseThrow(() -> new AlbumNotFoundException(id));
        album.setTitle(dto.title());
        album.setArtistId(dto.artistId());
        log.info("Updated album {}", id);
        return AlbumDto.fromEntity(albumRepository.save(album));
    }

    @Transactional
    void delete(Integer id) {
        if (!albumRepository.existsById(id)) {
            throw new AlbumNotFoundException(id);
        }
        albumRepository.deleteById(id);
        log.info("Deleted album {}", id);
    }
}
