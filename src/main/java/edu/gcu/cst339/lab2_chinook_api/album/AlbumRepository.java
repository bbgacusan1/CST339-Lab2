package edu.gcu.cst339.lab2_chinook_api.album;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface AlbumRepository extends JpaRepository<Album, Integer> {

    // Derived query: WHERE lower(title) LIKE lower('%' || :title || '%'), paged, with its own COUNT.
    Page<Album> findByTitleContainingIgnoreCase(String title, Pageable pageable);
}