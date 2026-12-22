package edu.sst.filmfestivalsubmissionportal.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record FilmEntryPatchRequest(
        @Size(max = 180, message = "Title must be at most 180 characters")
        String title,

        @Size(max = 2000, message = "Synopsis must be at most 2000 characters")
        String synopsis,

        Set<String> tags,

        @Positive(message = "Owner ID must be positive")
        Long ownerId
) {
}
