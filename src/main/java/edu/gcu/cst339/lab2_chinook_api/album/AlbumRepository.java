package edu.gcu.cst339.lab2_chinook_api.album;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AlbumRepository extends JpaRepository<Album, Integer> {

    // Derived query: WHERE lower(title) LIKE lower('%' || :title || '%'), paged, with its own COUNT.
    Page<Album> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    // One query per page: join album to artist, LEFT JOIN track, COUNT and SUM per album (album grain, zero tracks = 0).
    // An empty filter ("") matches every row, so one query covers filtered and unfiltered calls.
    // The count query does not join track, so totalElements stays a count of albums.
    @Query(value = """
            SELECT new edu.gcu.cst339.lab2_chinook_api.album.AlbumSummary(a.albumId, a.title, ar.name, COUNT(t),
            COALESCE(SUM(t.milliseconds), 0L))
            FROM Album a
            JOIN Artist ar ON ar.artistId = a.artistId
            LEFT JOIN Track t ON t.albumId = a.albumId
            WHERE LOWER(ar.name) LIKE LOWER(CONCAT('%', :artistName, '%'))
              AND LOWER(a.title) LIKE LOWER(CONCAT('%', :title, '%'))
            GROUP BY a.albumId, a.title, ar.name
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
