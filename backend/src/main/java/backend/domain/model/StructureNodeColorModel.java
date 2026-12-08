package backend.domain.model;

/**
 * Background color the user assigned to a top level node of the structure graph.
 *
 * @param nodeName structure node name, as drawn in structure.svg ({@code _[GROUP_NAME]})
 * @param color    lowercase {@code #rrggbb} color
 */
public record StructureNodeColorModel(String nodeName, String color) {
}
