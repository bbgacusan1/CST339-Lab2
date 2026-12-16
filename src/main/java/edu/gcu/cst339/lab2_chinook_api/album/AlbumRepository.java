package edu.gcu.cst339.lab2_chinook_api.album;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AlbumRepository extends JpaRepository<Album, Integer> {

    // Derived query: WHERE lower(title) LIKE lower('%' || :title || '%'), paged, with its own COUNT.
    Page<Album> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    // One query per page: join album to artist, filter on both tables, build AlbumSummary records directly.
    // An empty filter ("") matches every row, so one query covers filtered and unfiltered calls.
    @Query(value = """
            SELECT new edu.gcu.cst339.lab2_chinook_api.album.AlbumSummary(a.albumId, a.title, ar.name)
            FROM Album a JOIN Artist ar ON ar.artistId = a.artistId
            WHERE LOWER(ar.name) LIKE LOWER(CONCAT('%', :artistName, '%'))
              AND LOWER(a.title) LIKE LOWER(CONCAT('%', :title, '%'))
            """,
            countQuery = """
            SELECT COUNT(a)
            FROM Album a JOIN Artist ar ON ar.artistId = a.artistId
            WHERE LOWER(ar.name) LIKE LOWER(CONCAT('%', :artistName, '%'))
              AND LOWER(a.title) LIKE LOWER(CONCAT('%', :title, '%'))
            """)
    Page<AlbumSummary> findSummaries(@Param("title") String title,
            @Param("artistName") String artistName,
            Pageable pageable);
}
