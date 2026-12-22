package edu.sst.filmfestivalsubmissionportal.dto;

import java.util.Set;

public record FilmEntryResponse(
        Long id,
        String title,
        String synopsis,
        Set<String> tags,
        Long ownerId
) {
}
