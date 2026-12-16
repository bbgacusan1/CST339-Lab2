package edu.gcu.cst339.lab2_chinook_api.album;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AlbumRepository extends JpaRepository<Album, Integer> {

    // Derived query: WHERE lower(title) LIKE lower('%' || :title || '%'), paged, with its own COUNT.
    Page<Album> findByTitleContainingIgnoreCase(String title, Pageable pageable);

        // One query per page: join album to artist and build AlbumSummary records directly (no N+1, no entities).
    @Query(value = """
            SELECT new edu.gcu.cst339.lab2_chinook_api.album.AlbumSummary(a.albumId, a.title, ar.name)
            FROM Album a JOIN Artist ar ON ar.artistId = a.artistId
            """,
           countQuery = """
            SELECT COUNT(a)
            FROM Album a JOIN Artist ar ON ar.artistId = a.artistId
            """)
    Page<AlbumSummary> findSummaries(Pageable pageable);
}