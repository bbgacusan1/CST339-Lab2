package edu.gcu.cst339.lab2_chinook_api.album;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Chinook artist, mapped only so album queries can join to it.
 * Not a public resource: there is no ArtistController and no artist CRUD.
 */
@Entity
@Table(name = "artist")
@Immutable
class Artist {

    @Id
    @Column(name = "artist_id")
    private Integer artistId;

    @Column(name = "name", length = 120)
    private String name;

    protected Artist() {}

    Integer getArtistId() {
        return artistId;
    }

    String getName() {
        return name;
    }
}
