package backend.application.service;

import backend.application.port.in.SaveStructureNodeColorsUseCase;
import backend.application.port.out.StructureNodeColorsPort;
import backend.domain.model.GraphModelGenerator;
import backend.domain.model.ProjectKeyModel;
import backend.domain.model.StructureNodeColorModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SaveStructureNodeColorsService implements SaveStructureNodeColorsUseCase {
    private static final Logger LOGGER = LoggerFactory.getLogger(SaveStructureNodeColorsService.class);

    private final StructureNodeColorsPort structureNodeColorsPort;
    private final StructureNodeColorNormalizer normalizer;

    public SaveStructureNodeColorsService(
            StructureNodeColorsPort structureNodeColorsPort,
            StructureNodeColorNormalizer normalizer) {
        this.structureNodeColorsPort = structureNodeColorsPort;
        this.normalizer = normalizer;
    }

    @Override
    public List<StructureNodeColorModel> execute(
            GraphModelGenerator generator,
            String projectId,
            List<StructureNodeColorModel> colors) {
        ProjectKeyModel project = normalizer.toProjectKey(generator, projectId);
        if (colors == null || colors.isEmpty()) {
            throw new IllegalArgumentException("colors is required");
        }
        // The last color given for a node wins.
        Map<String, StructureNodeColorModel> byNode = new LinkedHashMap<>();
        for (StructureNodeColorModel color : colors) {
            StructureNodeColorModel normalized = normalizer.normalize(color);
            byNode.put(normalized.nodeName(), normalized);
        }
        List<StructureNodeColorModel> normalizedColors = List.copyOf(byNode.values());
        structureNodeColorsPort.saveAll(project, normalizedColors);
        LOGGER.info("Saved {} structure node color(s) for project {}:{}",
                normalizedColors.size(), project.generator(), project.projectId());
        return normalizedColors;
    }
}
