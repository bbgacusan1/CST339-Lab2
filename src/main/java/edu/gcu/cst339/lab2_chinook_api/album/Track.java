package edu.gcu.cst339.lab2_chinook_api.album;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Chinook track, mapped only so album queries can count tracks per album.
 * Not a public resource: there is no TrackController and no track CRUD.
 */
@Entity
@Table(name = "track")
@Immutable
class Track {

    @Id
    @Column(name = "track_id")
    private Integer trackId;

    @Column(name = "album_id")
    private Integer albumId;

    @Column(name = "milliseconds")
    private Integer milliseconds;

    protected Track() {}

    Integer getTrackId() {
        return trackId;
    }

    Integer getAlbumId() {
        return albumId;
    }

    Integer getMilliseconds() {
        return milliseconds;
    }
}
