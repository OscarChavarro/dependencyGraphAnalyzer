export type GraphModelGenerator =
  'CACHE_LOADER' | 'DEBIAN_PACKAGE_GENERATOR' | 'CPP_SOURCES' | 'JAVA_SOURCES' | 'TYPESCRIPT_SOURCES';

export interface UpdateGraphModelRequest {
  generator: GraphModelGenerator;
  groupsDefinitionFolder: string;
  inputFolders?: string[];
  classpath?: string[];
}

export interface GraphModelNode {
  name: string;
  isBad?: boolean;
  marked?: boolean;
  group?: boolean;
  sink?: boolean;
  s?: boolean;
  variant?: boolean;
  boldName?: boolean;
  fillColorOverride?: string;
}

export interface GraphModelEdge {
  s: string;
  t: string;
}

export interface GraphModelStructure {
  nodes: GraphModelNode[];
  edges: GraphModelEdge[];
}

export interface GraphModelSnapshot {
  nodes: GraphModelNode[];
  edges: GraphModelEdge[];
  structure: GraphModelStructure;
  enrichedEdges?: GraphModelEdge[];
}

export interface UpdateGraphModelResponse {
  graphModel: GraphModelSnapshot;
}

export interface EnrichedEdgesResponse {
  enrichedEdges: GraphModelEdge[];
}

export interface MoveNodeRequest {
  groupFolder: string;
  originGroup: string;
  originNodes: string[];
  destinationGroup: string;
}

export interface MoveNodeResponse {
  moved: boolean;
}

export interface CreateNewGroupRequest {
  groupFolder: string;
  newGroupName: string;
}

export interface CreateNewGroupResponse {
  created: boolean;
}

export interface CppProject {
  id: string;
  name: string;
  groupsDefinitionFolder: string;
  inputFolders: string[];
}

export interface JavaProject {
  id: string;
  name: string;
  groupsDefinitionFolder: string;
  inputFolders: string[];
  classpath: string[];
}

export interface TypeScriptProject {
  id: string;
  name: string;
  groupsDefinitionFolder: string;
  inputFolders: string[];
}

export interface CachedProject {
  id: string;
  name: string;
  groupsDefinitionFolder: string;
  cacheFile: string;
  /** Optional extra cache whose nodes are appended only if all their dependencies exist. */
  extra?: string | null;
  /** Folder where "Calcular LFS" downloads package sources with apt-get source. */
  linuxFromScratch?: string | null;
}

export class GraphModel {
  public selectedNodes: string[] = [];
  /** Keys (`source->target`) of the edges selected in the graph currently shown. */
  public selectedEdges: string[] = [];

  public clearSelection(): void {
    this.selectedNodes = [];
  }

  public selectSingle(nodeName: string): void {
    this.selectedNodes = [nodeName];
  }

  public toggleMultiSelection(nodeName: string): void {
    if (this.selectedNodes.includes(nodeName)) {
      this.selectedNodes = this.selectedNodes.filter((name) => name !== nodeName);
      return;
    }
    this.selectedNodes = [...this.selectedNodes, nodeName];
  }

  public clearEdgeSelection(): void {
    this.selectedEdges = [];
  }

  public selectSingleEdge(edgeKey: string): void {
    this.selectedEdges = [edgeKey];
  }

  public toggleEdgeMultiSelection(edgeKey: string): void {
    if (this.selectedEdges.includes(edgeKey)) {
      this.selectedEdges = this.selectedEdges.filter((key) => key !== edgeKey);
      return;
    }
    this.selectedEdges = [...this.selectedEdges, edgeKey];
  }
}


export interface GroupRelationsRequest {
  groupA: string;
  groupB: string;
}

export interface GroupRelationsResponse {
  relations: string[];
}
