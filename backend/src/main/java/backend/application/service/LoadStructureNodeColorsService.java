package backend.application.service;

import backend.application.port.in.LoadStructureNodeColorsUseCase;
import backend.application.port.out.StructureNodeColorsPort;
import backend.domain.model.GraphModelGenerator;
import backend.domain.model.StructureNodeColorModel;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class LoadStructureNodeColorsService implements LoadStructureNodeColorsUseCase {
    private final StructureNodeColorsPort structureNodeColorsPort;
    private final StructureNodeColorNormalizer normalizer;

    public LoadStructureNodeColorsService(
            StructureNodeColorsPort structureNodeColorsPort,
            StructureNodeColorNormalizer normalizer) {
        this.structureNodeColorsPort = structureNodeColorsPort;
        this.normalizer = normalizer;
    }

    @Override
    public List<StructureNodeColorModel> execute(GraphModelGenerator generator, String projectId) {
        return structureNodeColorsPort.findByProject(normalizer.toProjectKey(generator, projectId));
    }
}
