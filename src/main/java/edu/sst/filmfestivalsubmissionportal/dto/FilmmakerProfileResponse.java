package edu.sst.filmfestivalsubmissionportal.dto;

import java.util.Set;

public record FilmmakerProfileResponse(
        Long id,
        String name,
        String email,
        String bio,
        Set<String> tags
) {
}
