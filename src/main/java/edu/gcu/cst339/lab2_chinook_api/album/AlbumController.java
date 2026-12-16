package edu.gcu.cst339.lab2_chinook_api.album;

import java.net.URI;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import static org.springframework.data.domain.Sort.Direction.ASC;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * REST API for CRUD operations on Chinook Albums AlbumController
 */
@Tag(name = "Albums", description = "CRUD operations for Chinook albums")
@RestController
@RequestMapping("/api/albums")
class AlbumController {

    private final AlbumService albumService;

    AlbumController(AlbumService albumService) {
        this.albumService = albumService;
    }

    /**
     * Returns one page of albums, optionally filtered by title.
     *
     * @param title optional case-insensitive title fragment; blank or missing
     * means no filter
     * @param pageable page number, page size and sort, bound by Spring from the
     * query string
     * @return one page of matching albums plus paging metadata; totalElements
     * is the match count
     */
    @Operation(
            summary = "Get a page of albums",
            description = "Paged album list with an optional title filter. title is a case-insensitive "
            + "'contains' match (e.g. greatest); without it every album is paged. "
            + "page is 0-based (default 0), size defaults to 20, sort must name an Album field: "
            + "title, albumId or artistId, optionally with ,asc or ,desc (e.g. title,desc). "
            + "In Swagger, replace the placeholder \"string\" in sort with a real field or use [] "
            + "for database order. totalElements is the number of matching albums.")
    @ApiResponse(responseCode = "200", description = "One page of albums with totalElements and paging metadata (an empty page if nothing matches)")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @GetMapping
    Page<AlbumDto> getAll(
            @Parameter(description = "Optional case-insensitive title fragment, e.g. greatest")
            @RequestParam(required = false) String title,
            @PageableDefault(size = 20) Pageable pageable) {
        return albumService.findAll(title, pageable);
    }

    /**
     * Returns one page of album summaries: album id, title, artist name from a
     * join, and track count from a COUNT over track. This is a query message,
     * not AlbumDto: it has artistName instead of artistId.
     *
     * @param artistName optional case-insensitive artist name fragment; blank
     * or missing means no filter
     * @param title optional case-insensitive title fragment; blank or missing
     * means no filter
     * @param pageable page number, page size and sort (title or albumId), bound
     * by Spring from the query string
     * @return one page of AlbumSummary records plus paging metadata
     */
    @Operation(
            summary = "Get a page of album summaries",
            description = "Read-only query that joins album to artist and counts tracks per album. "
            + "Each row has albumId, title, artistName, trackCount and totalMilliseconds (both 0 for an album with no tracks). "
            + "Optional filters (case-insensitive contains, combinable): artistName (e.g. ac/dc) and title. "
            + "Filtering runs in the database query, so totalElements is the number of matching albums. "
            + "Paged like GET /api/albums: page is 0-based (default 0), size defaults to 20, "
            + "default sort is albumId; sort may name title or albumId (e.g. title,desc).")
    @ApiResponse(responseCode = "200", description = "One page of album summaries (one row per album, with trackCount) plus paging metadata (an empty page if nothing matches)")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @GetMapping("/summaries")
    Page<AlbumSummary> getSummaries(
            @Parameter(description = "Optional case-insensitive artist name fragment, e.g. ac/dc")
            @RequestParam(required = false) String artistName,
            @Parameter(description = "Optional case-insensitive title fragment, e.g. rock")
            @RequestParam(required = false) String title,
            @PageableDefault(size = 20, sort = "albumId", direction = ASC) Pageable pageable) {
        return albumService.findSummaries(title, artistName, pageable);
    }

    /**
     * Returns a single album by its ID.
     *
     * @param id the ID of the album
     * @return the album with the specified ID
     * @throws AlbumNotFoundException if the album with the specified ID does
     * not exist
     */
    @Operation(summary = "Get an album by ID")
    @ApiResponse(responseCode = "200", description = "Album found")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @ApiResponse(responseCode = "404", description = "No album with that ID")
    @GetMapping("/{id}")
    AlbumDto getById(@PathVariable Integer id) {
        return albumService.findById(id);
    }

    /**
     * Creates a new album.
     *
     * @param dto the album data to create
     * @return the created album
     */
    @Operation(summary = "Create an album", description = "The albumId is generated by the database; omit it from the request.")
    @ApiResponse(responseCode = "201", description = "Album created")
    @ApiResponse(responseCode = "400", description = "Invalid album data")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "409", description = "artistId does not exist")
    @PostMapping
    ResponseEntity<AlbumDto> create(@RequestBody @Valid AlbumDto dto) {
        AlbumDto createdAlbum = albumService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(createdAlbum.albumId())
                .toUri();
        return ResponseEntity.created(location).body(createdAlbum);
    }

    /**
     * Updates a single album by its ID.
     *
     * @param id the ID of the album to update
     * @param dto the album data to update
     * @return the updated album
     * @throws AlbumNotFoundException if the album with the specified ID does
     * not exist
     */
    @Operation(summary = "Update an album", description = "The ID comes from the URL; any albumId in the body is ignored.")
    @ApiResponse(responseCode = "200", description = "Album updated")
    @ApiResponse(responseCode = "400", description = "Invalid album data")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "No album with that ID")
    @ApiResponse(responseCode = "409", description = "artistId does not exist")
    @PutMapping("/{id}")
    ResponseEntity<AlbumDto> update(@PathVariable Integer id, @RequestBody @Valid AlbumDto dto) {
        AlbumDto updatedAlbum = albumService.update(id, dto);
        return ResponseEntity.ok(updatedAlbum);
    }

    /**
     * Deletes a single album by its ID.
     *
     * @param id the ID of the album to delete
     * @throws AlbumNotFoundException if the album with the specified ID does
     * not exist
     */
    @Operation(summary = "Delete an album")
    @ApiResponse(responseCode = "204", description = "Album deleted")
    @ApiResponse(responseCode = "401", description = "Authentication required")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "No album with that ID")
    @ApiResponse(responseCode = "409", description = "Album still has tracks")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Integer id) {
        albumService.delete(id);
    }

    /**
     * Converts database constraint violations into HTTP 409 Conflict responses.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<String> handleConflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body("Request conflicts with existing data (foreign key constraint).");
    }
}
