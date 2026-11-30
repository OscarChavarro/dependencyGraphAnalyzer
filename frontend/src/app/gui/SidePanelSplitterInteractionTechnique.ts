/**
 * Movable split pane between the left side panel and the workspace area.
 *
 * Owns the side panel width: pointer drag on the splitter handle, arrow keys
 * (Home/End jump to the limits) and double click to restore the default width.
 * The width is kept between explicit limits and remembered per browser.
 */
export class SidePanelSplitterInteractionTechnique {
  public static readonly DEFAULT_WIDTH_PX = 280;
  public static readonly MIN_WIDTH_PX = 200;
  /** Minimum width kept free for the workspace area when the panel grows. */
  public static readonly MIN_WORKSPACE_WIDTH_PX = 240;
  private static readonly KEYBOARD_STEP_PX = 16;
  private static readonly STORAGE_KEY = 'vsdk.sidePanelWidthPx';
  private static readonly DRAGGING_BODY_CLASS = 'side-panel-splitter-dragging';

  private handle: HTMLElement | null = null;
  private widthPx = SidePanelSplitterInteractionTechnique.DEFAULT_WIDTH_PX;
  private dragPointerId: number | null = null;
  private dragStartClientX = 0;
  private dragStartWidthPx = 0;

  public constructor(private readonly onWidthChanged: (widthPx: number) => void) {
    this.widthPx = this.clampWidth(this.readStoredWidth() ?? SidePanelSplitterInteractionTechnique.DEFAULT_WIDTH_PX);
  }

  public get currentWidthPx(): number {
    return this.widthPx;
  }

  public get minWidthPx(): number {
    return SidePanelSplitterInteractionTechnique.MIN_WIDTH_PX;
  }

  public get maxWidthPx(): number {
    return Math.max(
      SidePanelSplitterInteractionTechnique.MIN_WIDTH_PX,
      window.innerWidth - SidePanelSplitterInteractionTechnique.MIN_WORKSPACE_WIDTH_PX
    );
  }

  public attach(handle: HTMLElement | null | undefined): void {
    this.detach();
    if (!handle) {
      return;
    }
    this.handle = handle;
    handle.addEventListener('pointerdown', this.onPointerDown);
    handle.addEventListener('pointermove', this.onPointerMove);
    handle.addEventListener('pointerup', this.onPointerUp);
    handle.addEventListener('pointercancel', this.onPointerUp);
    handle.addEventListener('lostpointercapture', this.onPointerUp);
    handle.addEventListener('keydown', this.onKeyDown);
    handle.addEventListener('dblclick', this.onDoubleClick);
    window.addEventListener('resize', this.onWindowResize);
  }

  public detach(): void {
    const handle = this.handle;
    window.removeEventListener('resize', this.onWindowResize);
    if (!handle) {
      return;
    }
    handle.removeEventListener('pointerdown', this.onPointerDown);
    handle.removeEventListener('pointermove', this.onPointerMove);
    handle.removeEventListener('pointerup', this.onPointerUp);
    handle.removeEventListener('pointercancel', this.onPointerUp);
    handle.removeEventListener('lostpointercapture', this.onPointerUp);
    handle.removeEventListener('keydown', this.onKeyDown);
    handle.removeEventListener('dblclick', this.onDoubleClick);
    this.endDrag();
    this.handle = null;
  }

  private readonly onPointerDown = (event: PointerEvent): void => {
    if (event.button !== 0 || !this.handle) {
      return;
    }
    event.preventDefault();
    this.dragPointerId = event.pointerId;
    this.dragStartClientX = event.clientX;
    this.dragStartWidthPx = this.widthPx;
    this.handle.setPointerCapture(event.pointerId);
    document.body.classList.add(SidePanelSplitterInteractionTechnique.DRAGGING_BODY_CLASS);
  };

  private readonly onPointerMove = (event: PointerEvent): void => {
    if (event.pointerId !== this.dragPointerId) {
      return;
    }
    this.applyWidth(this.dragStartWidthPx + (event.clientX - this.dragStartClientX), false);
  };

  private readonly onPointerUp = (event: PointerEvent): void => {
    if (event.pointerId !== this.dragPointerId) {
      return;
    }
    this.endDrag();
    this.storeWidth(this.widthPx);
  };

  private readonly onKeyDown = (event: KeyboardEvent): void => {
    const step = SidePanelSplitterInteractionTechnique.KEYBOARD_STEP_PX;
    let nextWidth: number;
    switch (event.key) {
      case 'ArrowLeft':
        nextWidth = this.widthPx - step;
        break;
      case 'ArrowRight':
        nextWidth = this.widthPx + step;
        break;
      case 'Home':
        nextWidth = this.minWidthPx;
        break;
      case 'End':
        nextWidth = this.maxWidthPx;
        break;
      default:
        return;
    }
    // Keeps the global ArrowLeft/ArrowRight graph cycling from reacting to the splitter keys.
    event.preventDefault();
    event.stopPropagation();
    this.applyWidth(nextWidth, true);
  };

  private readonly onDoubleClick = (event: MouseEvent): void => {
    event.preventDefault();
    this.applyWidth(SidePanelSplitterInteractionTechnique.DEFAULT_WIDTH_PX, true);
  };

  private readonly onWindowResize = (): void => {
    this.applyWidth(this.widthPx, false);
  };

  private endDrag(): void {
    if (this.dragPointerId !== null && this.handle?.hasPointerCapture(this.dragPointerId)) {
      this.handle.releasePointerCapture(this.dragPointerId);
    }
    this.dragPointerId = null;
    document.body.classList.remove(SidePanelSplitterInteractionTechnique.DRAGGING_BODY_CLASS);
  }

  private applyWidth(requestedWidthPx: number, persist: boolean): void {
    const nextWidth = this.clampWidth(requestedWidthPx);
    if (persist) {
      this.storeWidth(nextWidth);
    }
    if (nextWidth === this.widthPx) {
      return;
    }
    this.widthPx = nextWidth;
    this.onWidthChanged(nextWidth);
  }

  private clampWidth(widthPx: number): number {
    return Math.round(Math.min(Math.max(widthPx, this.minWidthPx), this.maxWidthPx));
  }

  private readStoredWidth(): number | null {
    try {
      const stored = Number(window.localStorage.getItem(SidePanelSplitterInteractionTechnique.STORAGE_KEY));
      return Number.isFinite(stored) && stored > 0 ? stored : null;
    } catch {
      return null;
    }
  }

  private storeWidth(widthPx: number): void {
    try {
      window.localStorage.setItem(SidePanelSplitterInteractionTechnique.STORAGE_KEY, String(widthPx));
    } catch {
      // Storage unavailable (private mode, blocked site data): the width just is not remembered.
    }
  }
}
