import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import type { GraphModelGenerator } from '../model/graph-model';

/** Project whose structure node colors are stored: catalog ids are only unique per generator. */
export interface StructureColorsProjectKey {
  generator: GraphModelGenerator;
  projectId: string;
}

/** Stored colors of a project, by structure node name (`_[GROUP]`), as `#rrggbb`. */
export type StructureNodeColors = ReadonlyMap<string, string>;

/** Transport to the backend endpoint that persists the structure node colors of each project. */
export class StructureNodeColorsApi {
  constructor(
    private readonly httpClient: HttpClient,
    private readonly backendBaseUrl: string
  ) {}

  public load(project: StructureColorsProjectKey): Observable<StructureNodeColors> {
    const params = new HttpParams().set('generator', project.generator).set('projectId', project.projectId);
    return this.httpClient
      .get<unknown>(this.endpointUrl, { params })
      .pipe(map((payload) => StructureNodeColorsApi.toColors(payload)));
  }

  public save(project: StructureColorsProjectKey, colors: StructureNodeColors): Observable<StructureNodeColors> {
    const payload = {
      generator: project.generator,
      projectId: project.projectId,
      colors: [...colors].map(([nodeName, color]) => ({ nodeName, color }))
    };
    return this.httpClient
      .put<unknown>(this.endpointUrl, payload)
      .pipe(map((response) => StructureNodeColorsApi.toColors(response)));
  }

  private get endpointUrl(): string {
    return `${this.backendBaseUrl}/v1/structureNodeColors`;
  }

  private static toColors(payload: unknown): StructureNodeColors {
    const colors = new Map<string, string>();
    const entries = (payload as { colors?: unknown } | null)?.colors;
    if (!Array.isArray(entries)) {
      return colors;
    }
    for (const entry of entries) {
      const nodeName = (entry as { nodeName?: unknown })?.nodeName;
      const color = (entry as { color?: unknown })?.color;
      if (typeof nodeName === 'string' && typeof color === 'string' && nodeName && color) {
        colors.set(nodeName, color);
      }
    }
    return colors;
  }
}
