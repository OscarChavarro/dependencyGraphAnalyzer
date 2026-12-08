package backend.application.service;

import backend.domain.model.GraphModelGenerator;
import backend.domain.model.ProjectKeyModel;
import backend.domain.model.StructureNodeColorModel;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Validates and normalizes the input of the structure node color use cases. Only top level nodes
 * of the structure graph ({@code _[GROUP_NAME]}) can be colored.
 */
@Component
public class StructureNodeColorNormalizer {
    private static final Pattern HEX_COLOR = Pattern.compile("^#?[0-9a-fA-F]{6}$");
    private static final Pattern STRUCTURE_NODE = Pattern.compile("^_\\[[^\\[\\]]+\\]$");
    private static final String STRUCTURE_ROOT_NODE = "_[STRUCTURE]";
    private static final int MAX_PROJECT_ID_LENGTH = 255;

    public ProjectKeyModel toProjectKey(GraphModelGenerator generator, String projectId) {
        if (generator == null) {
            throw new IllegalArgumentException("generator is required");
        }
        String normalizedId = projectId == null ? "" : projectId.trim();
        if (normalizedId.isEmpty()) {
            throw new IllegalArgumentException("projectId is required");
        }
        if (normalizedId.length() > MAX_PROJECT_ID_LENGTH) {
            throw new IllegalArgumentException("projectId length must be <= " + MAX_PROJECT_ID_LENGTH);
        }
        return new ProjectKeyModel(generator, normalizedId);
    }

    public StructureNodeColorModel normalize(StructureNodeColorModel color) {
        if (color == null) {
            throw new IllegalArgumentException("color entry is required");
        }
        String nodeName = color.nodeName() == null ? "" : color.nodeName().trim();
        if (!STRUCTURE_NODE.matcher(nodeName).matches() || nodeName.equalsIgnoreCase(STRUCTURE_ROOT_NODE)) {
            throw new IllegalArgumentException(
                    "Only top level structure nodes ('_[GROUP]') can be colored: '" + nodeName + "'");
        }
        String value = color.color() == null ? "" : color.color().trim();
        if (!HEX_COLOR.matcher(value).matches()) {
            throw new IllegalArgumentException("Color must be '#rrggbb': '" + value + "'");
        }
        String hex = value.startsWith("#") ? value.substring(1) : value;
        return new StructureNodeColorModel(nodeName, "#" + hex.toLowerCase(Locale.ROOT));
    }
}
