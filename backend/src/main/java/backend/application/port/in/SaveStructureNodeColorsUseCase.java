package backend.application.port.in;

import backend.domain.model.GraphModelGenerator;
import backend.domain.model.StructureNodeColorModel;
import java.util.List;

public interface SaveStructureNodeColorsUseCase {
    /** @return the colors as stored, normalized */
    List<StructureNodeColorModel> execute(
            GraphModelGenerator generator,
            String projectId,
            List<StructureNodeColorModel> colors);
}
