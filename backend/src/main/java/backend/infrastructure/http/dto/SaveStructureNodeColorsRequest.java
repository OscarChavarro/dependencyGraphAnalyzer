package backend.infrastructure.http.dto;

import backend.domain.model.GraphModelGenerator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SaveStructureNodeColorsRequest(
        @NotNull(message = "generator is required")
        GraphModelGenerator generator,

        @NotBlank(message = "projectId is required")
        @Size(max = 255, message = "projectId length must be <= 255")
        String projectId,

        @NotEmpty(message = "colors is required")
        List<@Valid StructureNodeColorDto> colors) {
}
