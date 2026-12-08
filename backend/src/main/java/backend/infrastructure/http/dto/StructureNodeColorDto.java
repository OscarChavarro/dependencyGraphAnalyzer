package backend.infrastructure.http.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StructureNodeColorDto(
        @NotBlank(message = "nodeName is required")
        @Size(max = 1024, message = "nodeName length must be <= 1024")
        String nodeName,

        @NotBlank(message = "color is required")
        @Size(max = 16, message = "color length must be <= 16")
        String color) {
}
