# FoodWise — Developer Tools Setup (Graphify & Codebase Memory MCP)

This document records the project-level setup and usage of the existing **Graphify** and **Codebase Memory MCP (CBM)** tools for the FoodWise repository (`/Users/cortane/Desktop/project_Full_stack/Foodwise`).

Neither tool was reinstalled or globally reconfigured; both reuse the existing local installations.

---

## 1. Installed Tooling & Global MCP Configuration

- **Graphify CLI:** `/Users/cortane/.local/bin/graphify` (Python interpreter: `/Users/cortane/.local/share/uv/tools/graphifyy/bin/python`)
- **Codebase Memory MCP (`codebase-memory-mcp` v0.13.0):** `/Users/cortane/.local/bin/codebase-memory-mcp`
- **Antigravity MCP config:** `/Users/cortane/.gemini/antigravity/mcp_config.json` (`StitchMCP` and `codebase-memory-mcp` unchanged)
  - `codebase-memory-mcp` runs directly via `/Users/cortane/.local/bin/codebase-memory-mcp`.
  - `graphify` uses `uv run --with graphifyy --with mcp -m graphify.serve graphify-out/graph.json` (updated from `${workspace.path}/graphify-out/graph.json`, which Antigravity did not expand). Because Antigravity spawns `graphify` with the current workspace root as its working directory, the relative path `graphify-out/graph.json` resolves to the active project's graph for both FoodWise and other repositories.
  - **Note:** After editing `mcp_config.json`, reload/restart MCP servers in Antigravity so the running `graphify` MCP process picks up the updated argument.

---

## 2. Graphify Setup for FoodWise

### Project-Level Output Location
All Graphify outputs for FoodWise are stored locally under the git-ignored directory:
- `graphify-out/graph.json` — knowledge graph (303 nodes, 717 edges, 14 communities)
- `graphify-out/GRAPH_REPORT.md` — human-readable summary, god nodes, and community breakdown
- `graphify-out/graph.html` — interactive browser visualization (open directly in any browser)
- `graphify-out/manifest.json` — file hash manifest for incremental updates
- `graphify-out/cache/` — AST extraction cache

### Indexing Scope
- **36 files (~19,596 words):** 32 code files (Java, Maven POM, Maven wrapper) + 4 documentation files (`README.md`, `backend/HELP.md`, `docs/AUTHENTICATION_API_CONTRACT.md`, `docs/FOODWISE_CORE_MODULE_ARCHITECTURE_v1.3.1.md`).
- Respects `.gitignore` (excludes `backend/target/`, `.env`, `.DS_Store`, `.idea/`).

### Refresh / Re-Index After Code Changes
From the repository root (`/Users/cortane/Desktop/project_Full_stack/Foodwise`):

```bash
# Incremental code re-extraction (no LLM needed)
graphify update .

# If files were deleted and the graph intentionally shrinks
graphify update . --force

# Regenerate HTML visualization after updating graph.json
graphify export html --graph graphify-out/graph.json
```

### Querying Graphify
```bash
graphify explain "Organization" --graph graphify-out/graph.json
graphify path "AuthController" "Organization" --graph graphify-out/graph.json
graphify explain "HistoricalConsumptionRecord Entity (ML-Ready History)" --graph graphify-out/graph.json
```

---

## 3. Codebase Memory MCP (CBM) Setup for FoodWise

### Project Registration & Index
- **CBM Project Name:** `Users-cortane-Desktop-project_Full_stack-Foodwise`
- **Repository Root:** `/Users/cortane/Desktop/project_Full_stack/Foodwise`
- **Index Mode:** `full` (43 files indexed, 492 nodes, 1,225 edges)
- **Excluded by `.gitignore`:** `.git/`, `.idea/`, `backend/target/`, `.DS_Store`, `docs/.DS_Store`, `backend/.DS_Store`, `backend/.env`
- **Storage:** Stored in CBM's local user database (existing projects such as `Users-cortane-Desktop-project_Full_stack-virtualLaboratory` are preserved untouched). No `.codebase-memory/` persistence file was written into the repository.

### Refresh / Re-Index After Code Changes
When using Antigravity, call the `codebase-memory-mcp` `index_repository` tool (or rely on `auto_watch` during an active MCP session):
- `repo_path`: `/Users/cortane/Desktop/project_Full_stack/Foodwise`
- `mode`: `"full"` (or `"moderate"` / `"fast"`)

From the CLI:
```bash
codebase-memory-mcp cli index_repository '{"repo_path":"/Users/cortane/Desktop/project_Full_stack/Foodwise","mode":"full"}'
```

### Verification Queries in Antigravity (`codebase-memory-mcp`)
- `list_projects` — confirms `Users-cortane-Desktop-project_Full_stack-Foodwise` is registered alongside existing projects.
- `get_architecture` (`project: "Users-cortane-Desktop-project_Full_stack-Foodwise"`, `aspects: ["all"]`) — returns package structure, routes (`POST /api/auth/register`, `POST /api/auth/login`), hotspots, and clusters.
- `search_graph` (`project: "Users-cortane-Desktop-project_Full_stack-Foodwise"`, `name_pattern: ".*Auth.*|.*Organization.*|.*User.*"`) — locates entities, controllers, services, and doc sections.
- `trace_path` (`function_name: "Users-cortane-Desktop-project_Full_stack-Foodwise.backend.src.main.java.com.foodwise.backend.service.AuthService.login"`, `direction: "both"`) — traces callers and callees.
- `search_code` (`project: "Users-cortane-Desktop-project_Full_stack-Foodwise"`, `pattern: "spring.datasource"`, `file_pattern: "*properties*"`) — locates datasource and JPA configuration.

### CBM Lens (HTTP Graph Visualization)
- CBM Lens is enabled (`ui_enabled = true`, `ui_port = 9749`) and served by the active `codebase-memory-mcp` daemon (`http://localhost:9749`, title `CBM Lens Beta`).
- To check daemon/UI status or start it manually:
  ```bash
  codebase-memory-mcp daemon status
  codebase-memory-mcp --ui=true --port=9749
  ```
  Then open `http://localhost:9749` and select `Users-cortane-Desktop-project_Full_stack-Foodwise`.

---

## 4. `.gitignore` Protection

The following entries were added to `.gitignore` at the repository root so local knowledge-graph artifacts are never committed or pushed:

```gitignore
# Code Knowledge Graphs (Graphify & Codebase Memory MCP)
graphify-out/
.graphify_*
.codebase-memory/
```
