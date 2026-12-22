package edu.sst.filmfestivalsubmissionportal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record FilmmakerProfilePatchRequest(
        @Size(max = 120, message = "Name must be at most 120 characters")
        String name,

        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @Size(max = 1000, message = "Bio must be at most 1000 characters")
        String bio,

        Set<String> tags
) {
}
