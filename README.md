# SmartCity Command Center

Enterprise-grade command-line foundation for the **SmartCity Emergency & Traffic
Management System** - a Data Structures and Algorithms project built as a
professional Java CLI with an optional full-screen interactive console, not a
numbered menu or GUI.

**Current status:** Phase 10 (Emergency Message Compression with custom Huffman
coding) is complete: hand-built node/tree/encoder/decoder/service on the custom
min-heap, UTF-8 code point handling, persisted coding metadata, tree and code
inspection, honest payload-vs-total compression statistics and themed
interactive screens. Phase 11 has not been started.

---

## 1. Technology stack

| Concern              | Choice                                   |
| -------------------- | ---------------------------------------- |
| Language             | Java 21 (compiled with `--release 21`)    |
| Build                | Maven 3.9+ (wrapper included)             |
| CLI framework        | Picocli 4.7                              |
| JSON                 | Jackson Databind                         |
| Logging              | SLF4J + Logback                          |
| Interactive UI       | JLine 3 (inline prompts + full-screen dashboard console) |
| Testing              | JUnit 5                                  |

No GUI, Swing, JavaFX or Lanterna is used. The optional full-screen command
browser is built directly on JLine and standard ANSI terminal control.

---

## 2. Requirements

- Java 21 or newer (`java -version`)
- Maven 3.9 or newer, or the bundled `./mvnw` wrapper

The build enforces both requirements with `maven-enforcer-plugin`.

---

## 3. Build and run

```bash
# Compile, test and package the executable jar
./mvnw clean verify

# Run the CLI
java -jar target/smartcity.jar --help
java -jar target/smartcity.jar --version

# During development
./mvnw test
./mvnw -DskipTests package
```

The shaded jar is written to `target/smartcity.jar` and contains all runtime
dependencies.

### Optional `smartcity` launcher

`bin/smartcity` is a POSIX launcher that resolves the project root through a
symlink and executes the packaged jar. Put it on your `PATH` once:

```bash
ln -sfn "$(pwd)/bin/smartcity" "$HOME/.local/bin/smartcity"
smartcity --help
```

`$HOME/.local/bin` must be on `PATH`, and the jar must exist
(`./mvnw -DskipTests package`). After that, every command in this manual can be
run as `smartcity <args>` from any directory.

---

## 4. CLI overview

The executable is named `smartcity`.

```bash
smartcity --help
smartcity --version

# Global options work before or after a subcommand
smartcity --verbose system status
smartcity system info --no-color

smartcity system status
smartcity system info
smartcity system info --format json
smartcity system health
smartcity system health --min-free-space 500 --format json

smartcity emergency --help
smartcity emergency add -t MEDICAL -l "Main St 12" -p SERIOUS   # planned -> exit 3

# Persistence-backed commands
smartcity emergency list --limit 5
smartcity hospital list --area GULBERG
smartcity road list --status OPEN
smartcity hospital patient -H H-001 -p P-001 -a ADMIT
smartcity data export -o city-data.json
smartcity data backup --label before-upgrade
smartcity data restore --source backups/backup-20261223-120000 --dry-run

# Interactive dashboard console
smartcity interactive
```

Every command exposes `-h/--help` with its options, defaults, validation, and
examples.

### Command tree

```text
smartcity
├── system
│   ├── status
│   ├── info
│   └── health
├── emergency
│   ├── add
│   ├── list
│   ├── dispatch
│   ├── cancel
│   └── history
├── hospital
│   ├── add
│   ├── list
│   ├── search
│   ├── patient
│   └── beds
├── road
│   ├── list
│   ├── add
│   ├── close
│   └── reopen
├── route
│   ├── dijkstra
│   ├── astar
│   └── compare
├── communication
│   ├── encode
│   └── decode
├── traffic
│   ├── status
│   ├── optimize
│   └── compare
├── cache
│   ├── status
│   ├── inspect
│   ├── simulate
│   └── clear
├── algorithms
│   ├── heap
│   ├── avl
│   ├── graph
│   └── visualize
├── benchmark
│   ├── run
│   ├── compare
│   └── report
├── data
│   ├── export
│   ├── backup
│   └── restore
└── interactive
```

`interactive` opens the full-screen dashboard console. It is an optional
companion to the direct commands, not a replacement for them.

### Global options

| Option | Meaning |
| --- | --- |
| `-h, --help` | Show help for the current command and exit. |
| `-V, --version` | Show application, Java and OS versions and exit (root only). |
| `-v, --verbose` | Enable verbose diagnostics; prints an execution summary to stderr. |
| `--no-color` | Disable ANSI colors for this invocation. |

`--verbose` and `--no-color` are inherited, so they may appear before or after a
subcommand. Verbose summaries go to stderr so machine-readable stdout (for
example `system info --format json`) stays valid.

### Command reference

Arguments in `UPPER_CASE` are positional; `[brackets]` are optional. Every
command also accepts `-h/--help`.

```text
system
  status                              Operational summary
  info    [-f|--format TABLE|JSON]     Build, runtime, memory, storage
  health  [--min-free-space MB]        Health checks
          [-f|--format TABLE|JSON]

emergency
  add       -t|--type TYPE -l|--location TEXT
            [-p|--priority LEVEL] [-a|--area AREA] [--caller TEXT]
  list      [-l|--limit N] [--offset N] [-s|--status STATUS]
            [-p|--priority LEVEL] [-a|--area AREA]
  dispatch  EMERGENCY_ID [-u|--unit UNIT_ID] [-p|--priority LEVEL]
  cancel    EMERGENCY_ID [-r|--reason TEXT]
  history   [-l|--limit N] [--offset N] [-s|--status STATUS]
            [--since YYYY-MM-DD]

hospital
  add       -n|--name NAME -a|--area AREA -b|--beds N
            [--contact TEXT] [--emergency]
  list      [-l|--limit N] [--offset N] [-a|--area AREA] [--min-beds N]
  search    QUERY [-a|--area AREA] [-l|--limit N] [--offset N]
  patient   -H|--hospital ID -p|--patient ID -a|--action ACTION
            [--to-hospital ID]
  beds      -H|--hospital ID [--set N] [--ward NAME]

road
  list      [-l|--limit N] [--offset N] [-s|--status STATUS] [-a|--area AREA]
  add       --from PLACE --to PLACE -d|--distance-m METERS
            [-s|--speed-limit KMH] [-l|--lanes N] [-a|--area AREA]
  close     ROAD_ID [-r|--reason TEXT] [--force]
  reopen    ROAD_ID [-n|--note TEXT]

route
  dijkstra  --from NODE_ID --to NODE_ID [--traffic-aware]
  astar     --from NODE_ID --to NODE_ID [--traffic-aware]
  compare   --from NODE_ID --to NODE_ID [--traffic-aware] [--show-path]

communication
  encode    MESSAGE [-c|--codec CODEC]
  decode    MESSAGE [-c|--codec CODEC] [--strict]

traffic
  status    [-a|--area AREA] [-f|--format TABLE|JSON]
  optimize  [-a|--area AREA] [-s|--strategy STRATEGY] [-i|--iterations N]
  compare   [-a|--area AREA] --strategy-a STRATEGY --strategy-b STRATEGY

cache
  status    [--detailed]
  inspect   KEY [--raw]
  simulate  [-r|--requests N] [-c|--capacity N] [-p|--policy POLICY] [--seed N]
  clear     [-p|--pattern GLOB] [--force]

algorithms
  heap      [-s|--size N] [--seed N]
  avl       [-s|--size N] [--seed N]
  graph     [-n|--nodes N] [-e|--edges N] [--seed N]
  visualize -t|--structure STRUCTURE [-s|--size N] [--seed N]

benchmark
  run       -a|--algorithm NAME [-s|--size N] [-i|--iterations N] [--seed N]
  compare   -a|--algorithms LIST [-s|--size N] [-i|--iterations N] [--seed N]
  report    [--run-id ID] [-f|--format TABLE|JSON] [-l|--limit N] [--offset N]

data
  export    -o|--output FILE [--overwrite]
  backup    [-l|--label NAME] [--compress]
  restore   -s|--source PATH [--dry-run]

interactive
  (no command options)              Full-screen dashboard console
```

Enumerated values:
- areas: `GULBERG`, `MODEL_TOWN`, `DHA`, `CANTT`, `JOHAR_TOWN`, `GARDEN_TOWN`, `FAISAL_TOWN`, `TOWNSHIP`, `IQBAL_TOWN`, `SHAHDARA`, `WAPDA_TOWN`, `ANARKALI`
- priorities: `CRITICAL` (1), `SERIOUS` (2), `NORMAL` (3)
- emergency types: `MEDICAL`, `FIRE`, `POLICE`, `ACCIDENT`, `NATURAL_DISASTER`, `OTHER`
- emergency statuses: `PENDING`, `DISPATCHED`, `COMPLETED`, `CANCELLED`
- road statuses: `OPEN`, `CLOSED`, `CONGESTED`, `MAINTENANCE`

Implemented leaves: `system status`, `system info`, `system health`,
`emergency list`, `hospital list`, `hospital patient`, `road list`,
`data export`, `data backup`, `data restore`, `interactive`.

Every other leaf is planned. Planned commands validate their arguments first,
then exit `3` with an explicit "not available in the current development phase"
message. They never print fabricated data.

---

## 5. Architecture

The code is organized by responsibility, with dependencies pointing inward:

```text
Main
 └── bootstrap (composition root, DI, lifecycle)
      ├── cli (commands, formatters, validation, prompts)
      │    ├── services
      │    └── persistence.repositories
      ├── config
      ├── services ── domain
      ├── persistence {json, repositories, backup} ── domain
      └── common (bottom layer)
```

| Package                        | Responsibility                                                        |
| ------------------------------ | --------------------------------------------------------------------- |
| `bootstrap`                    | Startup, composition root, dependency container, shutdown            |
| `cli`                          | Root command, exit codes, version provider, error handlers            |
| `cli.commands`                 | Command tree, shared command bases, cross-field validation           |
| `cli.commands.options`         | Reusable option mixins (paging, seed, output format)                  |
| `cli.commands.interactive`     | Dashboard console: screen stack, menus, forms, tables, confirmations  |
| `cli.formatters`               | Console output, ANSI styling, tables, lists, key-value, summaries, JSON |
| `cli.validation`               | Reusable option converters (IDs, text, numbers, dates)               |
| `cli.interactive`              | Shared terminal key reader + inline JLine prompts                      |
| `config`                       | Immutable configuration model and layered loading                    |
| `domain.models`                | Framework-free value objects and records                             |
| `domain.enums`                 | Domain vocabulary (health, city areas, priorities, emergency/road states) |
| `domain.interfaces`            | Contracts that genuinely need abstraction                            |
| `services`                     | Application services (system info, health, admission, export)        |
| `algorithms`                   | DSA implementations (later phases)                                   |
| `analytics`                    | Aggregated metrics and reports (later phases)                        |
| `simulation`                   | Deterministic city scenarios (later phases)                         |
| `persistence`                  | Storage boundary, layout, export bundle, multi-file transaction      |
| `persistence.json`             | JSON file gateway, mapper, storage layout and initialization         |
| `persistence.repositories`     | Repository contracts and JSON-backed implementations                 |
| `persistence.backup`           | Backup manifests, creation, validation and restore                   |
| `common.exceptions`            | Expected failure hierarchy (including data access errors)            |
| `common.utilities`             | Dependency-free helpers (version, ANSI, text width, human-readable, domain validation) |

### Layering rules

- The CLI layer contains **no algorithm implementations** and **no direct JSON
  file operations**.
- `domain` depends on no framework, CLI or persistence types.
- `common` is the bottom layer and depends on nothing above it.
- Services may depend on domain and configuration; commands may depend on
  services, formatters and configuration.
- Persistence adapters (later) will implement domain-facing contracts.

### Domain model catalog (Phase 03)

All business models are immutable Java records in `domain.models`. State
transitions return new instances (`withStatus`, `withAvailableBeds`,
`withPhase`, ...). Compact constructors validate through `DomainValidation`.

| Area | Types | Key rules |
| --- | --- | --- |
| Emergency | `EmergencyCall`, `EmergencyPriority`, `EmergencyStatus` | Numeric priorities `CRITICAL=1`, `SERIOUS=2`, `NORMAL=3` with a `BY_URGENCY` comparator for min-heaps; statuses `PENDING`, `DISPATCHED`, `COMPLETED`, `CANCELLED`; terminal states via `isTerminal()`; `arrivalSequence` is the persisted FIFO tie-breaker. |
| Hospital | `Hospital`, `HospitalStatus`, `Patient`, `PatientStatus` | `0 <= availableBeds <= totalBeds`; emergency capacity `<= totalBeds`; severity `1..10`; patient states `REGISTERED` (no bed), `ADMITTED`, `UNDER_TREATMENT`, `DISCHARGED`, `TRANSFERRED`. |
| Road network | `Road`, `CityArea`, `RoadStatus` | 12 Lahore areas; distance > 0 km; travel time > 0 min; optional positive traffic weight; bidirectional unless `oneWay`; `connects(from, to)` honours direction. |
| Ambulance journeys | `AmbulanceJourney`, `JourneyStatus`, `ReroutingEvent` | Active route starts at current area and ends at the hospital area; empty route means unreachable (`REROUTING`); routes carry area and road IDs; rerouting events record old/new routes, reason, responsible road, algorithm, timestamp and outcome. |
| Traffic | `TrafficSignal`, `TrafficPhase`, `TrafficTiming`, `TrafficOptimizationResult` | Current green time must be within `[minimum, maximum]`; vehicle and waiting counts are non-negative. |
| Communication | `CompressedMessage`, `CharacterFrequency`, `CompressionStatistics`; `HuffmanFrequency`, `HuffmanCodeEntry`, `HuffmanMessageRecord` | Legacy Phase 03 compression models keep their existing rules; Phase 10 adds Unicode code point frequencies, generated binary codes and persisted Huffman message records with payload and metadata sizes separated. |
| Cache metadata | `CacheEntryMetadata`, `CacheStatistics` | Access timestamps are monotonic; counters are non-negative; hit/miss ratios are derived; no cache data structure yet. The bonus hospital LRU cache must eventually be hand-built from a custom HashMap plus a doubly linked list, not `LinkedHashMap`. |
| Shared validation | `DomainValidation` | Identifier, text, contact, range, positive/non-negative and timestamp rules, shared with CLI converters. |

### JSON persistence engine (Phase 04)

The storage root is `ApplicationConfig.dataDirectory`. It defaults to
`$SMARTCITY_HOME/data` (`./data` when `SMARTCITY_HOME` is unset) and is
configurable via the JSON configuration file or `SMARTCITY_DATA_DIR`. The
default tree is:

```text
<data>/
├── emergencies/emergency_calls.json
├── hospitals/hospitals.json
├── hospitals/patients.json
├── roads/areas.json
├── roads/roads.json
├── roads/road_history.json
├── ambulances/ambulance_journeys.json
├── ambulances/rerouting_history.json
├── traffic/signals.json
├── communication/messages.json
├── cache/cache_metadata.json
└── backups/
```

- `JsonFileStore` is the only JSON file gateway. Missing or zero-byte files read
  as empty; invalid JSON is reported with its path and left untouched. Writes go
  to a same-directory temporary file, are flushed to disk, then moved atomically
  (with a replace fallback when the filesystem cannot do atomic moves).
- `StorageLayout` derives every path from the data root. `StorageInitializer`
  creates directories idempotently and seeds `areas.json` from `CityArea`
  without overwriting corrupted data.
- `Repository<T, ID>` + `JsonCollectionStore` enforce unique IDs, read-before-
  write, duplicate detection and missing-record errors. Concrete repositories
  cover emergencies, hospitals, patients, areas, roads, road history,
  ambulance journeys, rerouting history, Huffman messages and traffic signals.
- `RepositoryTransaction` compensates applied writes in reverse order.
  `HospitalAdmissionService` uses it so bed availability and patient admission,
  transfer or discharge cannot diverge on a persistence failure.
- `BackupService` writes timestamped directory or `.zip` backups with a SHA-256
  manifest. `RestoreService` validates the backup, creates a mandatory
  pre-restore safety backup, swaps data in, and rolls back on failure. Backups
  are excluded from their own contents.
- `DataExportService` writes a portable `DataBundle` JSON document that includes
  ambulance journeys, rerouting history and Huffman message records.
- The cache metadata file stores metadata only; it is not the LRU cache. The
  cache itself (custom HashMap + doubly linked list) comes later.

### Premium blue-free theme palette (locked for all future phases)

All TUI colors come from `cli/formatters/TuiTheme`. Screens never emit raw ANSI
codes; they request roles from this central palette. Blue and cyan families are
excluded because they are not legible on standard terminals. The same theme
applies to every module in every future phase.

| Role | Color |
| --- | --- |
| Canvas / background | `#0F1419` |
| Panel | `#171E26` |
| Alternate panel / badges | `#1F2832` |
| Header band | `#1B2621` |
| Footer band | `#141B22` |
| Border | `#33423C` |
| Bright border / emerald accent | `#34D399` |
| Primary / secondary / muted text | `#F2F6F3` / `#C4D1C8` / `#8FA398` |
| Selection / focused row | emerald `#34D399` foreground + bold, **no background fill** |
| Success | `#34D399` |
| Warning | `#FBBF24` |
| Error | `#FB7185` |
| Critical | `#F43F5E` |
| Violet | `#C084FC` |
| Teal | `#2DD4BF` |
| Amber | `#F59E0B` |
| Lime (secondary badge) | `#A3E635` |

`TuiFrameRenderer` draws the rounded frame, header/footer bands and breadcrumbs;
`TuiPanel` provides titled section boxes; `TuiTheme.helpColorScheme` applies the
same palette to Picocli help.

Layout standards:

- Every menu option has a maintained description shown beneath the option on
  every row, not only when selected.
- Tables use boxed borders (`┌─┬─┐`), proportional column widths based on
  content, a pagination bar with record ranges, and empty-state messages.
- Moving the selection up/down/left/right changes only the foreground color,
  bold weight and marker. Navigation, table rows and focused form fields must
  never fill with a background color.

### Emergency dispatch min-heap (Phase 05)

`EmergencyMinHeap` is a hand-written binary min-heap in `algorithms/`:

- array-backed with dynamic resizing;
- `insert`, `extractMin`, `peekMin`, `heapify`, `remove`, `clear`, `isEmpty`, `size`;
- private bubble-up, bubble-down and swap operations;
- index formulas `parent=(i-1)/2`, `left=2i+1`, `right=2i+2`.

`EmergencyOrdering` compares priority level first (lower is more urgent), then
arrival sequence, which preserves FIFO among equal priorities.

Persistence and recovery:

- `EmergencyCall` stores `arrivalSequence` in JSON.
- `EmergencyDispatchService` rebuilds the heap from `PENDING` records on startup;
  dispatched and cancelled records are never reinserted.
- Legacy records without a sequence are normalized once by creation time.
- Adding saves then inserts; dispatching updates status before extracting;
  cancelling a pending call removes it with a proper heap repair.
- The heap array is never the source of truth.

| Operation | Complexity |
| --- | --- |
| Insert | O(log n) |
| Extract-Min | O(log n) |
| Peek-Min | O(1) |
| Build Heap | O(n) |
| Search / arbitrary remove | O(n) |

Insert bubbles up at most the height of a complete binary tree, `O(log n)`.
Extract-Min replaces the root and bubbles down the same height. Heapify
processes the lower half of the array from the bottom, which sums to `O(n)`.
Peek reads index 0. Finding an arbitrary call for cancellation scans the array,
then repairs the heap in `O(log n)`.

`EmergencyBenchmark` compares the heap with `ArrayEmergencyQueue` (linear-scan
extraction) on identical datasets of 100, 1,000 and 10,000 calls. It measures
insertion, extraction and total time from real executions; the Benchmark
Analysis screen runs it on demand.

### Hospital AVL tree (Phase 06)

`HospitalAVLTree` is a hand-written AVL tree keyed by patient ID. No
`TreeMap`, `TreeSet` or built-in balanced tree is used. Each `Node` holds the
patient ID, patient data, left/right children, height and balance factor
(`height(left) - height(right)`).

- Operations: `insert`, `search`, `remove`, `inOrder`, `preOrder`, `postOrder`,
  `height`, `balanceFactor`, `isValidAvl`, `nodes`.
- Four independent rotation helpers: `rotateRight` (LL), `rotateLeft` (RR),
  `rotateLeftRight` (LR), `rotateRightLeft` (RL).
- `HospitalService` rebuilds the tree from persisted active patients on startup;
  the JSON repository remains the source of truth and the tree's node structure
  is never persisted.
- Admission and discharge update patient status and hospital bed availability
  inside a `RepositoryTransaction` before mutating the tree.

| Operation | Complexity |
| --- | --- |
| Search | O(log n) |
| Insert | O(log n) |
| Delete | O(log n) |
| Traversal | O(n) |

An AVL tree enforces `|balanceFactor| <= 1` at every node, bounding height by
approximately `1.44 log2(n+2)`. Search, insert and delete therefore touch at
most that many levels; any imbalance is repaired by at most two rotations per
insertion or O(log n) rotations per deletion. Full traversal visits each node
once.

### City road graph (Phase 07)

`CityRoadGraph` is a hand-built graph stored strictly as an adjacency list:
`Map<String, Vertex>` for the 12 Lahore area IDs and
`Map<String, List<RoadEdge>>` for outgoing roads. No adjacency matrix or
third-party graph library is used.

- Vertices are keyed by stable area IDs from `roads/areas.json`
  (`GULBERG`, `MODEL_TOWN`, `DHA`, `CANTT`, `JOHAR_TOWN`, `GARDEN_TOWN`,
  `FAISAL_TOWN`, `TOWNSHIP`, `IQBAL_TOWN`, `SHAHDARA`, `WAPDA_TOWN`, `ANARKALI`).
- Each `RoadEdge` holds road ID, destination area, distance (km), travel time
  (min), `RoadStatus`, traffic weight and one-way flag. A bidirectional road is
  stored in both endpoints' lists; a one-way road is stored only under its
  starting area.
- Operations: `addVertex`, `removeVertex`, `addEdge`, `removeEdge`,
  `replaceEdge`, `searchVertex`, `searchEdge`, `getNeighbors`,
  `displayAdjacencyList`, `bfs`, `dfs`, `checkConnectivity` and `validate`.
- Closing a road keeps its stored record and adjacency entries but removes it
  from active routing; `CLOSED` roads are excluded from BFS/DFS unless the
  active-only filter is turned off.
- `RoadService` rebuilds the graph from `RoadRepository` and `AreaRepository`
  on demand, and appends `CREATED`, `CLOSED`, `REOPENED`, `UPDATED` and
  `REMOVED` events to `roads/road_history.json`. Graph internals are never
  persisted as the source of truth.
- Connectivity analysis reports both undirected connected components and
  directed strongly connected components (Kosaraju), plus BFS/DFS visit order
  and unreachable areas for each interpretation.

For V vertices, E roads and C adjacency entries (C = 2E − one-way roads):
lookup is O(1) average, duplicate route checks are O(E), removal is O(C), BFS,
DFS and validation are O(V + C), and space is O(V + C).

### Shortest-path algorithms (Phase 08)

`BinaryMinHeap<T>` is the shared hand-written array-backed binary heap used by
both `EmergencyMinHeap` and the shortest-path algorithms; no
`java.util.PriorityQueue` is used.

- `DijkstraRouteFinder`: distance initialization, minimum-distance selection,
  relaxation, predecessor tracking, path reconstruction and unreachable
  handling. Complexity O((V + C) log V) time, O(V + C) space.
- `AStarRouteFinder`: g-score, h-score, f-score = g + h, open/closed sets,
  parent tracking and lazy decrease-key. Same asymptotic complexity, with node
  exploration guided by `AStarHeuristic`.
- `AStarHeuristic` uses approximate Lahore area centroids (`AreaCoordinates`)
  calibrated against the live edges: `h(v) = s × greatCircleKm(v, goal)` where
  `s` is the minimum observed `edgeCost / greatCircleKm` ratio among active
  edges. Triangle inequality plus calibration prove consistency
  (`h(u) ≤ cost(u,v) + h(v)`) and admissibility (`h(v) ≤ h*(v)`) for either
  objective, one-way roads and optional traffic weighting. Limitation: centroids
  and the network-wide minimum ratio make the bound conservative, so A* is not
  guaranteed to expand fewer nodes or run faster than Dijkstra.
- Both algorithms read the same `CityRoadGraph` rebuilt from the repositories,
  exclude `CLOSED` roads and honor one-way roads. `RouteObjective` selects
  distance (km) or travel time (min) consistently for both algorithms.

Representative benchmark (`RoutePerformanceTest`, identical deterministic grid
graphs, real `System.nanoTime` measurements; first row includes JIT warmup):

| Graph / objective | Nodes | Edges | Dijkstra ms | A* ms | Dijkstra visited | A* visited |
| --- | --- | --- | --- | --- | --- | --- |
| 2x2 / Shortest Distance | 4 | 4 | 3.0739 | 2.0332 | 4 | 3 |
| 4x4 / Shortest Distance | 16 | 24 | 0.7041 | 1.0674 | 16 | 16 |
| 6x6 / Shortest Distance | 36 | 60 | 1.5288 | 2.1702 | 36 | 36 |
| 8x8 / Shortest Distance | 64 | 112 | 1.6833 | 2.1352 | 64 | 57 |

All pairs returned identical optimal costs to Dijkstra and to the test-only
reference implementation. Timing varies with JIT and machine load; no
hardcoded benchmark values or speed claims are asserted.

### Custom Huffman compression (Phase 10)

Hand-written classes in `algorithms/`: `HuffmanNode`, `HuffmanTree`,
`HuffmanEncoder` and `HuffmanDecoder`; `HuffmanService` coordinates persistence
and UI workflows. No compression library or `PriorityQueue` is used.

- `HuffmanTree` builds the tree from a frequency table with the hand-written
  `BinaryMinHeap` (the generic min-heap extracted from the Phase 05 emergency
  heap), using frequency then smallest symbol as a deterministic tie-breaker.
- Symbols are Unicode code points, so spaces, punctuation, numbers, BMP scripts
  and supplementary characters such as emoji are handled correctly. Message
  size is measured in UTF-8 bytes.
- Edge cases: an empty message produces an empty tree and empty bit stream; a
  single-symbol message uses the code `0` and decodes by repeating the symbol.
- Invalid bit sequences (non-binary characters, empty input for a non-empty
  tree, incomplete trailing codes, single-symbol bit mismatches and symbol-count
  mismatches) raise clear `IllegalArgumentException`s.
- Stored metadata keeps the original message, encoded bits, frequency table and
  generated codes in `communication/messages.json`. `HuffmanDecoder` rebuilds
  the tree from the persisted frequency table, verifies the stored code table
  and checks `Decode(Encode(message)) = message`; no in-memory tree is required
  after restart.
- Size model (reported separately, never conflated):
  - `originalSizeBytes` = UTF-8 bytes of the original message;
  - `encodedPayloadBytes` = `ceil(bitCount / 8)`;
  - `metadataBytes` = UTF-8 bytes of the compact
    `"<symbol>=<frequency>:<code>;"` table for every symbol;
  - `totalCompressedBytes` = payload + metadata.
  - Ratio = original / compressed (>1 means smaller; <1 means larger). Payload
    savings can be large while total storage expands for short messages because
    the coding table must also be stored; both are shown.

Complexity for k unique symbols, n message code points and B encoded bits:

| Operation | Time | Space |
| --- | --- | --- |
| Frequency analysis | O(n) | O(k) |
| Tree construction (custom min-heap) | O(k log k) | O(k) |
| Code generation / node inspection | O(k) | O(k) |
| Encoding | O(n + B) | O(k + B) |
| Decoding (tree rebuilt from metadata) | O(B) | O(k) |

Sample measured results from `smartcity communication encode` (payload is the
binary stream alone; total includes the persisted frequency + code table):

| Message | Original UTF-8 | Payload | Metadata | Total stored | Payload ratio / saved | Total ratio / saved |
| --- | --- | --- | --- | --- | --- | --- |
| `EMERGENCY HEART PATIENT NEED ICU` | 32 B | 15 B (116 bits) | 139 B | 154 B | 2.133 / +53.1% | 0.208 / −381.3% |
| `Unit 7 to base: patient stable, ETA 5 min.` | 42 B | 22 B (170 bits) | 202 B | 224 B | 1.909 / +47.6% | 0.188 / −433.3% |

These numbers come from real encoding runs for the current 17- and 21-symbol
messages; they demonstrate why total storage must include metadata rather than
claiming payload-only savings.

### Dynamic closures and ambulance rerouting (Phase 09)

`AmbulanceJourneyService` coordinates journeys, closures, reopening, status
changes and simulation on top of `CityRoadGraph`, `DijkstraRouteFinder`,
`AStarRouteFinder` and `EmergencyDispatchService`.

- `AmbulanceJourney` stores journey ID, emergency call ID, starting area,
  destination hospital ID/name/area, current area, current route (area and road
  IDs), assigned algorithm, objective, journey status, distance/time and
  estimated arrival. Statuses: `PLANNED`, `IN_PROGRESS`, `REROUTING`,
  `COMPLETED`, `CANCELLED`.
- Planning a journey validates the emergency call and hospital, calculates the
  initial route with the selected algorithm/objective, dispatches a pending
  call through `EmergencyDispatchService.dispatchCall`, and persists the
  journey as `PLANNED`.
- `closeRoad` detects active journeys whose route contains the road, closes
  and persists the road through `RoadService`, marks each route invalid and
  recalculates it with that journey's assigned algorithm and objective on the
  updated graph. Successful reroutes replace the route and ETA; journeys with
  no alternative enter `REROUTING` with an empty route and an `UNREACHABLE`
  history event. Every decision appends a `ReroutingEvent` (old/new route,
  reason, responsible road, timestamp, algorithm, outcome).
- `reopenRoad` and status changes through `updateRoad` restore stranded
  journeys when a route is available again; already-rerouted journeys keep
  their active alternative.
- Simulation (`simulateClosure`) copies the graph, closes the selected road
  only in memory and runs the journey's algorithm on that copy. It never writes
  roads, journeys, rerouting history or route session history.
- Journeys and rerouting history persist in `ambulances/ambulance_journeys.json`
  and `ambulances/rerouting_history.json`. Startup reconciliation validates
  active stored routes and reroutes any journey invalidated by drift.

---

## 6. Bootstrap and dependency injection

`ApplicationBootstrap` is the composition root:

1. loads configuration (`ConfigLoader`);
2. creates the console abstraction (`Output`);
3. configures logging before the first logger is created;
4. builds a `DependencyContainer`;
5. creates the Picocli `CommandLine` with a container-backed `IFactory`;
6. installs error handlers, color scheme, output writers and the execution
   strategy that applies root options and emits verbose summaries;
7. executes the command and closes resources in reverse order.

`DependencyContainer` is deliberately small:

- explicit singleton bindings, created lazily from a `Supplier`;
- transient construction by constructor injection for unbound command classes;
- cycle detection and reverse-order `AutoCloseable` shutdown.

Adding a command with new dependencies requires no change to the bootstrap: keep
one public constructor and let the container resolve its parameters.

---

## 7. Configuration

### Default locations

| Purpose     | Default                                             |
| ----------- | --------------------------------------------------- |
| Config file | `$XDG_CONFIG_HOME/smartcity/config.json`             |
| Data        | `$SMARTCITY_HOME/data` (`./data` when unset)          |
| Backups     | `<data>/backups`                                     |
| Logs        | `$XDG_STATE_HOME/smartcity/logs`                      |

The launcher exports `SMARTCITY_HOME` as the project root, so data stays in
`<project>/data` even when `smartcity` is run from another directory. Direct
`java -jar` runs fall back to `./data`. Config and log paths still follow XDG
defaults when their variables are unset.

### JSON configuration

The configuration file is optional:

```json
{
  "dataDirectory": "data",
  "backupDirectory": "data/backups",
  "logDirectory": "logs",
  "color": "auto",
  "logLevel": "info"
}
```

`color` accepts `auto`, `always` or `never`. `logLevel` accepts `trace`,
`debug`, `info`, `warn`, `error` or `off`.

### Environment variables

| Variable              | Effect                                             |
| --------------------- | -------------------------------------------------- |
| `SMARTCITY_CONFIG`    | Configuration file path (must exist if set)        |
| `SMARTCITY_HOME`      | Project root used for the default `data/` directory |
| `SMARTCITY_DATA_DIR`  | Data directory                                     |
| `SMARTCITY_BACKUP_DIR`| Backup directory                                   |
| `SMARTCITY_LOG_DIR`   | Log directory                                      |
| `SMARTCITY_COLOR`     | `auto`, `always` or `never`                         |
| `SMARTCITY_LOG_LEVEL` | Log level                                          |
| `NO_COLOR`            | Disables color unless `SMARTCITY_COLOR` overrides   |
| `XDG_CONFIG_HOME`     | Base for the default config path                   |
| `XDG_STATE_HOME`      | Base for the default log path                      |

Precedence, lowest to highest: built-in defaults, JSON file, environment
variables, `NO_COLOR` (with `SMARTCITY_COLOR` taking final precedence).

---

## 8. Output and exit codes

`Output` centralizes console writing and exposes the shared formatters: aligned
tables, bulleted/numbered lists, key-value blocks, empty-result messages and
verbose execution summaries. Color is enabled only for an ANSI-capable terminal
(`auto`), or explicitly with `always`; `NO_COLOR`, `--no-color` and non-TTY output
produce plain text. Tables measure visible width while ignoring ANSI sequences.
Verbose summaries and diagnostics go to stderr; command data stays on stdout.

| Code | Meaning                       |
| ---- | ----------------------------- |
| `0`  | Success                       |
| `1`  | Unexpected application error  |
| `2`  | Invalid command-line usage    |
| `3`  | Command planned for later     |
| `4`  | System health not OK          |
| `5`  | Configuration error           |

---

## 9. Interactive console

Running `smartcity` with no arguments opens the dashboard when a terminal is
attached; otherwise it prints help. The console can also be opened explicitly:

```bash
smartcity interactive
smartcity --no-color interactive
```

The dashboard shows live emergency, hospital, patient, road and traffic counts,
recent activity, and twelve modules:

1. Emergency Management
2. Hospital Management
3. Road Network Management
4. Route Optimization
5. Communication & Compression
6. Traffic Management
7. LRU Cache Management
8. Algorithm Operations
9. Performance Benchmarks
10. Data Management
11. System Settings
12. Exit Application

Implemented modules open real screens backed by the Phase 04 services and
repositories: emergency registration/dispatch/cancel, hospital registration and
search, patient registration/admission/discharge, road add/close/reopen, traffic
signal registration, backups, restore and export. Modules whose algorithms
arrive later open an explicit "not available in the current development phase"
screen rather than fabricating data.

Emergency Management is the Phase 05 dispatch console: overview metrics, add
call, filtered listing, dispatch-next confirmation, cancellation by ID,
history, priority-queue overview, heap-structure inspection and benchmark
analysis.

Hospital Management is the Phase 06 console: overview metrics, register/view/
search/update/delete hospitals, patient admission/search/view/update/discharge,
bed availability and AVL Tree Inspection with node heights, balance factors,
parent/child relationships and a textual tree.

Communication & Compression is the Phase 10 console: dashboard KPIs,
multiline Encode Message form with loading previous messages and save/preview
operation selection, compression results with separate payload and total
storage measurements, frequency table, readable Huffman tree with node
inspection, character codes, compression statistics, message history and
Decode Message with round-trip verification.

Road Network Management is the Phase 07 console: live dashboard KPIs (total
areas, roads, active, closed, network connections, recently modified roads) plus
View City Areas, View Road Network, Add Road, Close Road, Reopen Road, Update
Road Information, Remove Road, Inspect Adjacency List, Graph Connectivity
Analysis (BFS and DFS for directed and undirected views) and Return to
Dashboard. Road details include full closure/reopen history.

Route Optimization is the Phase 08 console: route dashboard KPIs (source,
destination, algorithm, distance, travel time, visited nodes, explored edges,
execution time, status), selection form with Shortest Distance or Lowest
Estimated Travel Time objective, vertical ordered route result, algorithm
comparison and previous route results. Phase 09 extends it with Plan Ambulance
Journey, Active Ambulance Journeys (detail, lifecycle actions, route history),
Simulate Road Closure and filtered Rerouting History.

Road Network Management also includes Road Closure Management: road status
table, Close Road, Reopen Road, View Closed Roads, View Affected Journeys and
confirmation before closing a road used by active journeys. Active Ambulance
Journeys lists journey ID, emergency, area, destination, algorithm, route,
status and ETA; selecting a journey opens its route and rerouting history.

### Navigation keys

| Key | Action |
| --- | --- |
| `↑/↓` or `k/j` | Move between options or table rows |
| `→/Enter` or `l` | Open the selected screen |
| `←/Backspace` or `b` | Return to the previous screen |
| `g` | Return to the dashboard |
| `PgUp/PgDn` | Page through menus, tables or details |
| `Home/End` | First/last item or page |
| `Tab/Shift+Tab` | Move between form fields |
| `Enter` | Confirm, or move to the next form field |
| `Esc` | Cancel the current screen or return |
| `h` | Toggle key-binding help |
| `q` | Quit the current menu (dashboard: exit application) |

Forms are generated per operation with required-field markers, numeric and enum
validation, dropdown-style choice fields, Submit/Cancel buttons, and clear error
messages. Successful writes show a confirmation screen before returning to the
correct previous screen. Tables are paginated at eight records per page with
first/last/next/previous navigation and empty-state messages.

For future commands that need several inputs, `cli.interactive` also provides
inline JLine prompts: up/down moves, right/enter selects, left/escape/backspace
goes back, and `q` cancels. `PromptResult` distinguishes `VALUE`, `BACK` and
`CANCELLED`, and `SelectionModel` is a pure, unit-tested state machine.

The direct command syntax remains available for scripting and automation. The
console is an option-driven interface, not a numbered menu or GUI.

---

## 10. Logging

- Application logs are written to `<logDirectory>/smartcity.log` with size and
  time based rolling (14 days, 200 MB cap).
- The console appender only shows `WARN` and above, keeping CLI output clean.
- Log directory and level come from configuration and are applied before the
  first logger is created.

---

## 11. Testing

```bash
./mvnw test
```

The suite covers:

- end-to-end CLI behavior for help, version, nested help, invalid commands,
  system commands, JSON output, group help and planned commands;
- global options: `--verbose` summaries on stderr, inherited options after a
  subcommand, `--no-color` override, and JSON purity under verbose mode;
- argument validation: required options, enums, IDs, blank strings, numeric
  ranges, ISO dates and cross-field constraints;
- configuration precedence, XDG defaults, path expansion and validation errors;
- dependency container singletons, constructor injection, cycles and shutdown;
- table alignment with and without ANSI styling, plus list, key-value, empty
  result and execution-summary formatters;
- health aggregation, human-readable formatting and prompt selection logic;
- domain validation, enum behavior, and model invariants: priority levels,
  severity range, bed constraints, road distance/direction, traffic timing,
  compression metadata and cache counters;
- equality/hashCode and controlled state transitions for the domain records;
- JSON file gateway: missing/empty files, corrupted JSON preservation, failed
  serialization leaving the target untouched, temp-file cleanup;
- storage initialization and the seeded area catalog;
- repository CRUD, duplicate IDs, filters, per-entity serialization round trips
  and corrupted-file handling;
- directory and zip backup creation, validation, dry-run restore, checksum
  rejection and pre-restore safety copies;
- hospital admission/transfer/discharge consistency and rollback when a
  repository write fails;
- end-to-end CLI persistence: data surviving application restarts, list
  commands, export, backup/restore, corruption reporting and patient admission;
- domain service lifecycles: emergency dispatch/cancel, hospital registration
  and search, patient registration, road status, traffic signals and dashboard
  aggregation;
- interactive console: menu navigation, forms (text/choice editing, validation,
  cancel), paginated tables, confirmations, frame layout and truncation, text
  wrapping, ANSI-aware width/truncation and shared terminal key parsing;
- custom emergency min-heap: insertion, extraction, heapify, arbitrary removal,
  resizing, empty/single-element cases and a large shuffled dataset;
- dispatch recovery: heap/repository synchronization, FIFO ties, pending-only
  rebuild after restart, cancellation and legacy sequence normalization;
- benchmark analytics: per-size real measurements and deterministic datasets;
- theme: blue-free premium palette values and RGB escape sequences;
- custom AVL tree: all four rotations, insertion/deletion cases, traversals,
  balance factors and validation under a 200-node deletion workload;
- hospital/patient services: capacity checks, admission/discharge transaction
  rollback, hospital CRUD, search/overview and AVL rebuild after restart;
- custom city road graph: unique area vertices, bidirectional/one-way edges,
  duplicate and invalid road rejection, vertex/edge removal, adjacency-list
  display, validation, BFS, DFS, directed/undirected connectivity and SCCs;
- road network persistence: 12-area seeding, road closure/reopen/update/remove
  history, graph rebuild after restart, closed-road routing isolation and
  JSON record integrity;
- road management screens: dashboard KPIs, area/road tables, add/close/reopen/
  update/remove forms, closure history, adjacency inspection and connectivity
  analysis;
- shared generic min-heap, Dijkstra, A*, heuristic admissibility/consistency,
  equal-cost paths, closed and one-way roads, objective selection, traffic
  weighting, path reconstruction against a test-only reference Dijkstra, route
  comparison, CLI integration and real multi-size performance measurements;
- route optimization screens: dashboard KPIs, selection form, ordered route
  result, comparison and previous route results;
- ambulance journeys and rerouting: planning, dispatch integration, closure/
  reopen/status-change rerouting, unreachable handling, multiple affected
  journeys, persisted history filtering, restart reconciliation, simulation
  isolation, screen workflows and required confirmation;
- custom Huffman coding: frequency analysis, deterministic tree construction on
  the custom min-heap, code generation, encoding/decoding, empty and single-
  symbol messages, repeated characters, whitespace/punctuation/numbers, UTF-8
  supplementary code points, invalid bit sequences, round-trip checks,
  payload-vs-total measurements, persistence across restart, CLI round-trip,
  multiline form input and all compression screens.

Current result: **382 tests, 0 failures**.

---

## 12. Phase 06 scope (completed)

Implemented:

- hand-written `HospitalAVLTree` keyed by patient ID with distinct LL, RR, LR
  and RL rotation helpers, in-order/pre-order/post-order traversals, height,
  balance factor and AVL validation; no built-in balanced tree;
- `HospitalService` with hospital registration/update/delete, patient
  registration/admission/discharge/update, search and overview;
- admission/discharge apply patient and bed changes in a
  `RepositoryTransaction`, then keep the AVL tree consistent;
- AVL tree rebuilt from persisted active patients on startup; the tree's node
  structure is never persisted as the source of truth;
- Hospital Management console with overview metrics, register/view/search/
  update/delete hospital screens, patient management screens, bed availability
  and AVL Tree Inspection (heights, balance factors, parent/child links and a
  textual tree);
- premium blue-free theme preserved across every screen;
- 273 unit and integration tests (baseline at Phase 06).

## 13. Phase 07 scope (completed)

Implemented:

- `CityRoadGraph` using adjacency lists only (no adjacency matrix, no graph
  library), with vertex/edge operations, search, neighbors, adjacency display,
  validation, BFS, DFS, connectivity and strongly connected components;
- all 12 Lahore areas registered with unique IDs in `roads/areas.json`;
- road records with road ID, destination, distance, travel time, status,
  traffic weight and explicit bidirectional/one-way direction;
- Road Network dashboard with live KPIs and recently modified roads, plus all
  ten required options and the validated Add Road form;
- closure/reopen/update/remove workflows with persisted
  `roads/road_history.json`, closure history screens and active-routing updates
  that never delete closed roads;
- graph inspection from actual stored adjacency data and connectivity analysis
  that clearly distinguishes directed from undirected reachability;
- functional `road add`, `road close`, `road reopen` and `road graph` CLI
  commands backed by the same service;
- blue-free `TuiTheme` preserved across every screen;
- 297 unit and integration tests, 0 failures.

## 14. Phase 08 scope (completed)

Implemented:

- `BinaryMinHeap<T>` shared by `EmergencyMinHeap`, `DijkstraRouteFinder` and
  `AStarRouteFinder` (no `PriorityQueue` or graph library);
- `DijkstraRouteFinder` and `AStarRouteFinder` over `CityRoadGraph` adjacency
  lists, with distance/g/h/f scores, relaxation, predecessor/parent tracking,
  lazy decrease-key and path reconstruction;
- calibrated great-circle `AStarHeuristic` with proven admissibility and
  consistency for distance, time and traffic-weighted costs, plus documented
  centroid limitations;
- `RouteObjective` (Shortest Distance / Lowest Estimated Travel Time),
  `RouteService` comparison and session history, closed-road exclusion and
  one-way enforcement;
- Route Optimization console with all five required options, route selection
  form, vertical route result, algorithm comparison and previous results;
- functional `route dijkstra`, `route astar` and `route compare` CLI commands;
- blue-free `TuiTheme` preserved across every screen;
- 325 unit and integration tests, 0 failures, including real multi-size
  benchmarks.

## 15. Phase 09 scope (completed)

Implemented:

- `AmbulanceJourney`, `JourneyStatus` and `ReroutingEvent` domain models with
  validation and persistence;
- `AmbulanceJourneyRepository`/`JsonAmbulanceJourneyRepository` and
  `ReroutingHistoryRepository`/`JsonReroutingHistoryRepository` storing
  `ambulances/ambulance_journeys.json` and `ambulances/rerouting_history.json`;
- `AmbulanceJourneyService` integrating `CityRoadGraph`, `RouteService`
  (Dijkstra and A*), `EmergencyDispatchService` and `RoadService` for planning,
  closing, reopening, status updates, automatic rerouting, unreachable handling,
  startup reconciliation and non-persistent simulation;
- Road Closure Management screen with road status table, close/reopen forms,
  confirmation when active journeys are affected, closed-road list and affected
  journey list;
- Active Ambulance Journeys screen with journey detail, route, history and
  lifecycle actions; filtered and paginated rerouting history; simulation
  journey/road selectors and old-vs-new comparison clearly marked
  `SIMULATION ONLY`;
- `road close` and `road reopen` CLI commands report rerouting outcomes;
- blue-free `TuiTheme` preserved across every screen;
- 350 unit and integration tests, 0 failures.

## 16. Phase 10 scope (completed)

Implemented:

- `HuffmanNode`, `HuffmanTree`, `HuffmanEncoder` and `HuffmanDecoder` built on
  the custom `BinaryMinHeap` with no third-party compression library;
- frequency table generation and Unicode code point encoding with UTF-8 size
  measurement, including empty and single-symbol edge cases;
- safe decoding with clear errors for invalid, incomplete or mismatched bit
  sequences;
- `HuffmanMessageRecord`, `HuffmanMessageRepository` and
  `JsonHuffmanMessageRepository` persisting records and coding metadata in
  `communication/messages.json`; decoding rebuilds and verifies the tree after
  restart;
- honest size reporting with payload, metadata and total storage separated in
  results, statistics and history;
- Communication & Compression dashboard with all eight required options,
  multiline message form (`TextAreaField`), load-previous-message and
  save/preview operation selection, frequency table, textual Huffman tree with
  node table, character codes, statistics, history and decode screens;
- functional `communication encode` and `communication decode` CLI commands;
- blue-free `TuiTheme` preserved across every screen;
- 382 unit and integration tests, 0 failures.

Deliberately deferred:

- LRU cache and later phases;
- the remaining planned business commands;
- analytics and simulation beyond the emergency benchmark.

Phase 11 is not started.
