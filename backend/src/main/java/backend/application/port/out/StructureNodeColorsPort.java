package backend.application.port.out;

import backend.domain.model.ProjectKeyModel;
import backend.domain.model.StructureNodeColorModel;
import java.util.List;

/** Persistent storage of the background colors of the structure graph nodes, per project. */
public interface StructureNodeColorsPort {
    List<StructureNodeColorModel> findByProject(ProjectKeyModel project);

    /** Inserts or replaces the color of every given node of the project. */
    void saveAll(ProjectKeyModel project, List<StructureNodeColorModel> colors);
}
