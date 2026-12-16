package edu.gcu.cst339.lab2_chinook_api.album;

/**
 * Read-side query message for GET /api/albums/summaries.
 * Not AlbumDto: artistName comes from a join to artist and trackCount from a COUNT over track;
 * neither exists on the album table. POST/PUT keep using AlbumDto with artistId.
 */
public record AlbumSummary(
    Integer albumId,
    String title,
    String artistName,
    Long trackCount) {
}
