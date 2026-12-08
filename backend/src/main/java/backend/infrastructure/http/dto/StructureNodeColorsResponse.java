package backend.infrastructure.http.dto;

import backend.domain.model.GraphModelGenerator;
import java.util.List;

public record StructureNodeColorsResponse(
        GraphModelGenerator generator,
        String projectId,
        List<StructureNodeColorDto> colors) {
}
