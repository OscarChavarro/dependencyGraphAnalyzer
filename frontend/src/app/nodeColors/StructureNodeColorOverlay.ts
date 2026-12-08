import type { GraphModelNode, GraphModelSnapshot } from '../model/graph-model';
import type { StructureNodeColors } from './StructureNodeColorsApi';

/** Pure helpers for the colors of the top level nodes of the structure graph (`_[GROUP]`). */
export class StructureNodeColorOverlay {
  private static readonly STRUCTURE_ROOT_NODE = '_[structure]';

  /** True for a top level node of the structure graph, the only nodes whose color is stored. */
  public isStructureNode(nodeName: string): boolean {
    const name = nodeName.trim();
    return /^_\[[^\[\]]+\]$/.test(name) && name.toLowerCase() !== StructureNodeColorOverlay.STRUCTURE_ROOT_NODE;
  }

  /** The structure nodes among the given names, each one with the given color. */
  public pickStructureNodeColors(nodeNames: string[], color: string): Map<string, string> {
    const colors = new Map<string, string>();
    for (const nodeName of nodeNames) {
      if (this.isStructureNode(nodeName)) {
        colors.set(nodeName.trim(), color);
      }
    }
    return colors;
  }

  /** Copy of the snapshot where every node named in colors (case-insensitive) takes its color. */
  public apply(snapshot: GraphModelSnapshot, colors: StructureNodeColors): GraphModelSnapshot {
    if (colors.size === 0) {
      return snapshot;
    }
    const colorByName = new Map([...colors].map(([name, color]) => [name.trim().toLowerCase(), color]));
    const applyColor = (node: GraphModelNode): GraphModelNode => {
      const color = colorByName.get(node.name.trim().toLowerCase());
      return color ? { ...node, fillColorOverride: color } : node;
    };
    return {
      ...snapshot,
      nodes: snapshot.nodes.map(applyColor),
      structure: {
        ...snapshot.structure,
        nodes: snapshot.structure.nodes.map(applyColor)
      }
    };
  }
}
