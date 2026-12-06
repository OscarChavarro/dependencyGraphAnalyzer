import { GraphModel } from '../model/graph-model';
import { Menu } from '../model/menu';
import { MenuOption } from '../model/menu-option';
import { Html5CanvasGraphRenderer, InteractiveEdge } from '../render/Html5CanvasGraphRenderer';
import { MenuRenderer } from './menu-renderer';
import type { TranslationKey } from '../i18n/translations/translations-by-namespace.const';

/**
 * Right click on an edge of the canvas: selects it (Ctrl/Cmd toggles it in the current selection)
 * and opens a popup with the actions that apply to the selected edges.
 * Right clicks on nodes are left to SelectedNodeActionMenuInteractionTechnique.
 */
export class SelectedEdgeActionMenuInteractionTechnique {
  public constructor(
    private readonly graphModel: GraphModel,
    private readonly renderer: Html5CanvasGraphRenderer,
    private readonly menuRenderer: MenuRenderer,
    private readonly onSelectionChanged: (selectedNodes: string[]) => void,
    private readonly onEdgeSelectionChanged: (selectedEdges: string[]) => void,
    private readonly showEdgeRelations: (selectedEdges: InteractiveEdge[]) => void,
    private readonly translate: (id: TranslationKey) => string
  ) {}

  public attach(canvas: HTMLCanvasElement): void {
    canvas.addEventListener('contextmenu', this.onContextMenu);
  }

  private readonly onContextMenu = (event: MouseEvent): void => {
    if (this.renderer.pickNodeNameFromEvent(event) || this.renderer.pickRectangularNodeNameFromEvent(event)) {
      return;
    }
    const edge = this.renderer.pickEdgeFromEvent(event);
    if (!edge) {
      return;
    }
    event.preventDefault();

    if (event.ctrlKey || event.metaKey) {
      this.graphModel.toggleEdgeMultiSelection(edge.edgeKey);
    } else if (!this.graphModel.selectedEdges.includes(edge.edgeKey)) {
      this.graphModel.selectSingleEdge(edge.edgeKey);
      this.graphModel.clearSelection();
      this.onSelectionChanged([...this.graphModel.selectedNodes]);
    }
    this.onEdgeSelectionChanged([...this.graphModel.selectedEdges]);

    const selectedEdges = this.resolveSelectedEdges();
    if (selectedEdges.length === 0) {
      this.menuRenderer.close();
      return;
    }
    this.menuRenderer.open(this.buildMenuModel(selectedEdges), event.clientX, event.clientY);
  };

  private buildMenuModel(selectedEdges: InteractiveEdge[]): Menu {
    return new Menu([
      new MenuOption(
        'shell.MENU_SHOW_RELATION',
        this.translate('shell.MENU_SHOW_RELATION'),
        () => this.showEdgeRelations(selectedEdges),
        null,
        null
      )
    ]);
  }

  private resolveSelectedEdges(): InteractiveEdge[] {
    const selectedKeys = new Set(this.graphModel.selectedEdges);
    return this.renderer.getInteractiveEdges().filter((edge) => selectedKeys.has(edge.edgeKey));
  }
}
