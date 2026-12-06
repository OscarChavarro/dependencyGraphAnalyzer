import { GraphModel } from '../model/graph-model';
import { Html5CanvasGraphRenderer } from '../render/Html5CanvasGraphRenderer';

export class SelectionInteractionTechnique {
  public constructor(
    private readonly graphModel: GraphModel,
    private readonly renderer: Html5CanvasGraphRenderer,
    private readonly isStructureGraphProvider: () => boolean,
    private readonly openGraphByFilename: (filename: string) => void,
    private readonly onSelectionChanged: (selectedNodes: string[]) => void,
    private readonly onEdgeSelectionChanged: (selectedEdges: string[]) => void,
    private readonly returnToStructure: () => void
  ) {}

  public attach(canvas: HTMLCanvasElement): void {
    canvas.addEventListener('mousemove', this.onMouseMove);
    canvas.addEventListener('click', this.onMouseClick);
    canvas.addEventListener('dblclick', this.onDoubleClick);
    canvas.addEventListener('mouseleave', this.onMouseLeave);
  }

  private readonly onMouseMove = (event: MouseEvent): void => {
    const hoveredNodeName = this.pickNodeFromEvent(event);
    this.renderer.setHoveredNode(hoveredNodeName);
    // Hovering an edge pre-selects it; nodes have priority over the edges under them.
    const hoveredEdge = hoveredNodeName ? null : this.renderer.pickEdgeFromEvent(event);
    this.renderer.setHoveredEdge(hoveredEdge?.edgeKey ?? null);
  };

  private readonly onMouseClick = (event: MouseEvent): void => {
    const multiSelection = event.ctrlKey || event.metaKey;
    const hoveredNodeName = this.pickNodeFromEvent(event);

    if (!hoveredNodeName) {
      const hoveredEdge = this.renderer.pickEdgeFromEvent(event);
      if (hoveredEdge) {
        this.selectEdge(hoveredEdge.edgeKey, multiSelection);
        return;
      }
      if (!multiSelection) {
        this.graphModel.clearSelection();
        this.renderer.setSelectedNodes(this.graphModel.selectedNodes);
        this.onSelectionChanged([...this.graphModel.selectedNodes]);
        this.clearEdgeSelection();
      }
      return;
    }

    if (multiSelection) {
      this.graphModel.toggleMultiSelection(hoveredNodeName);
    } else {
      this.graphModel.selectSingle(hoveredNodeName);
      this.clearEdgeSelection();
    }

    this.renderer.setSelectedNodes(this.graphModel.selectedNodes);
    this.renderer.setHoveredNode(hoveredNodeName);
    this.onSelectionChanged([...this.graphModel.selectedNodes]);
  };

  private readonly onMouseLeave = (): void => {
    this.renderer.setHoveredNode(null);
    this.renderer.setHoveredEdge(null);
  };

  private selectEdge(edgeKey: string, multiSelection: boolean): void {
    if (multiSelection) {
      this.graphModel.toggleEdgeMultiSelection(edgeKey);
    } else {
      this.graphModel.selectSingleEdge(edgeKey);
      this.graphModel.clearSelection();
      this.onSelectionChanged([...this.graphModel.selectedNodes]);
    }
    this.renderer.setHoveredEdge(edgeKey);
    this.onEdgeSelectionChanged([...this.graphModel.selectedEdges]);
  }

  private clearEdgeSelection(): void {
    if (this.graphModel.selectedEdges.length === 0) {
      return;
    }
    this.graphModel.clearEdgeSelection();
    this.onEdgeSelectionChanged([...this.graphModel.selectedEdges]);
  }

  private readonly onDoubleClick = (event: MouseEvent): void => {
    if (!this.isStructureGraphProvider()) {
      const rectangularNodeName = this.renderer.pickRectangularNodeNameFromEvent(event);
      if (rectangularNodeName) {
        this.returnToStructure();
      }
      return;
    }
    const hoveredNodeName = this.pickNodeFromEvent(event);
    const filename = this.mapNodeNameToSvgFilename(hoveredNodeName);
    if (!filename || filename === 'structure.svg') {
      return;
    }
    this.openGraphByFilename(filename);
  };

  private pickNodeFromEvent(event: MouseEvent): string | null {
    return this.renderer.pickNodeNameFromEvent(event);
  }

  private mapNodeNameToSvgFilename(nodeName: string | null): string | null {
    if (!nodeName) {
      return null;
    }
    const trimmed = nodeName.trim();
    if (trimmed === '[STRUCTURE]' || trimmed === '_[STRUCTURE]') {
      return 'structure.svg';
    }
    const match = trimmed.match(/^_\[(.+)\]$/);
    if (!match?.[1]) {
      return null;
    }
    return `${match[1].toLowerCase()}.svg`;
  }
}
