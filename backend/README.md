# Backend

Java 17/Spring Boot service exposing the graph generation, query, and editing API. It also keeps a command-line entry point for running the analyzer without HTTP.

## Responsibilities

- Validate HTTP requests and normalize input early.
- Resolve group folders into ordered lists of `.txt` group files.
- Delegate graph construction to the plugin registry (`graphBuilderPlugins`).
- Group nodes, capture orphan nodes in `999_orphans`, apply markers, reduce transitive relations, and export Graphviz artifacts.
- Serve generated SVGs from `output/svg`.
- Query relations between groups and move nodes between group definition files.
- Read project catalogs from `etc/projects/<plugin>Projects.json`.
- Configure CORS from `secrets.json` or `BACKEND_SECRETS_FILE`.

## Architecture

- `entryPoints/`: `SpringBootBackendApp` and `CommandLineApp`.
- `backend/application/port/in`: use-case contracts.
- `backend/application/service`: graph generation, enriched-edge, and node-move implementations.
- `backend/domain/model`: internal graph snapshot DTOs returned to the frontend.
- `backend/infrastructure/http/controller`: REST controllers.
- `backend/infrastructure/http/dto`: HTTP payloads and responses.
- `backend/infrastructure/http/config`: CORS, error handling, and secrets.
- `core/`: legacy analyzer engine: graph model, grouping, highlighting rules, and DOT/SVG/PNG export.
- `core/graphPlugins`: adapter between `SoftwarePackageGraph` and the plugin API.

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| `POST` | `/v1/updateGraph` | Generate a graph snapshot. Alias: `/v1/updateGraphModel`. |
| `POST` | `/v1/updateGraphModel/javaSources` | Generate a snapshot with `JAVA_SOURCES`. |
| `POST` | `/v1/updateGraphModel/typescriptSources` | Generate a snapshot with `TYPESCRIPT_SOURCES`. |
| `POST` | `/v1/enrichedEdges` | Compute group.package edges from cache and group definitions. |
| `POST` | `/v1/groupRelations` | Search relations between two groups in `output/cleanRelationsGraph.txt`. |
| `POST` | `/v1/moveNode` | Move one or more nodes between existing group files. |
| `PUT` | `/v1/createNewGroup` | Create a new group file `<number_name>.txt` inside an existing group folder. |
| `GET` | `/v1/cachedProjects` | Read `etc/projects/cachedProjects.json`. |
| `GET` | `/v1/cppProjects` | Read `etc/projects/cppProjects.json`. |
| `GET` | `/v1/javaProjects` | Read `etc/projects/javaProjects.json` and optionally resolve classpath with Gradle. |
| `GET` | `/v1/typescriptProjects` | Read `etc/projects/typescriptProjects.json`. |
| `GET` | `/output/svg/{filename}` | Serve a generated `.svg`; rejects paths and non-SVG filenames. |
| `POST` | `/mcp` | Model Context Protocol endpoint for agents (see below). |

## MCP Server

`POST /mcp` implements the Model Context Protocol over Streamable HTTP with plain JSON responses (`initialize`, `ping`, `tools/list`, `tools/call`). It is stateless and has no authentication, like the rest of the API. The root `.mcp.json` registers it for MCP clients as `dependency-graph-analyzer`.

The tools help an agent classify nodes into layered groups: `list_projects`, `analyze_grouping`, `summarize_dependencies`, `describe_nodes`, and `assign_nodes`. The read tools build the graph in memory from the project catalog entry and never write `cache.txt` or `output/`; `assign_nodes` writes group files only. Their use is described in the "Group Definition Maintenance" section of the root `AGENTS.md`.

- `backend/infrastructure/mcp`: `McpController` (JSON-RPC dispatch) and the `McpTool` contract.
- `backend/infrastructure/mcp/tool`: one class per tool, delegating to a use case.
- `backend/application/service/GroupedGraphLoader`: builds the raw graph of a catalog project and pairs it with its group files.

## Main Payloads

`POST /v1/updateGraph`:

```json
{
  "generator": "CACHE_LOADER",
  "groupsDefinitionFolder": "etc/_ubuntu_24.04",
  "inputFolders": ["etc/caches/cache.txt.ubuntu2404minimal"],
  "classpath": []
}
```

`generator` accepts `CACHE_LOADER`, `DEBIAN_PACKAGE_GENERATOR`, `CPP_SOURCES`, `JAVA_SOURCES`, and `TYPESCRIPT_SOURCES`. `inputFolders` is required for `CPP_SOURCES`, `JAVA_SOURCES`, and `TYPESCRIPT_SOURCES`. For Java, `classpath` is optional but needed when the compiler cannot resolve external types from the source folders alone.

`POST /v1/moveNode`:

```json
{
  "groupFolder": "etc/_ubuntu_24.04",
  "originGroup": "99_incoming",
  "originNodes": ["example-package"],
  "destinationGroup": "203_prohibited"
}
```

`destinationGroup` must exist as `<destinationGroup>.txt`. The service removes nodes from the origin file and appends them to the destination file.

`PUT /v1/createNewGroup`:

```json
{
  "groupFolder": "etc/_ubuntu_24.04",
  "newGroupName": "95_new_things"
}
```

If the group does not exist, the backend creates `95_new_things.txt` with the first line `[95_NEW_THINGS]`.
If the file already exists, the endpoint returns `400 Bad Request`.

## Generated Artifacts

Every `UpdateGraphModelService` run clears `output/cleanRelationsGraph.txt`, builds the graph, and exports:

- `output/general.dot` and `output/general.dia`.
- `output/dot/<group>.dot`.
- `output/svg/structure.svg` and `output/svg/<group>.svg`.
- `output/png/<group>.png`.
- `output/txt/`, `output/cleansh/`, `output/installsh/`, and auxiliary lists.

Graphviz is invoked as `/usr/bin/dot`; image generation fails if that binary is missing.

A group with more than 500 nodes is not drawn as a graph: its `.dot`, `.svg` and `.png` show a few
large boxes laid out as columns, each listing node names in alphabetical order with the fill color of
their nodes, and no arcs. Laying out such groups with all their nodes and arcs took Graphviz minutes.

## Configuration

`src/main/resources/application.properties` enables HTTP compression and long request timeouts for heavy analyses.

CORS is configured in `secrets.json` or in the file pointed to by `BACKEND_SECRETS_FILE`:

```json
{
  "cors": {
    "allowedOriginPatterns": ["http://localhost:*"]
  }
}
```

If the file is missing or invalid, the backend falls back to localhost-only origins.

## Build and Run

From `backend/`:

```bash
./gradlew build
./gradlew run -Papp=entryPoints.SpringBootBackendApp
```

From the repository root:

```bash
./scripts/runBackend.sh
```

The Gradle `run` task uses the repository root as working directory, so paths such as `etc/...`, `cache.txt`, and `output/...` resolve from there.

For CLI mode:

```bash
./scripts/run.sh etc/_ubuntu_24.04/*.txt
```

`CommandLineApp` uses `cache.txt` when it exists; otherwise it analyzes the local Debian/Ubuntu system.

## Dependencies

- Java 17.
- Spring Boot Web and Validation.
- Jackson.
- JGraphT.
- Graphviz (`/usr/bin/dot`).
- `dpkg-query` and `apt-cache` for the Debian generator.
- `graphBuilderPlugins` through the Gradle composite build (`includeBuild('../graphBuilderPlugins')`).
