# SmartCity Command Center

Enterprise-grade command-line foundation for the **SmartCity Emergency & Traffic
Management System** - a Data Structures and Algorithms project built as a
professional Java CLI with an optional full-screen command browser, not a
numbered menu or GUI.

**Current status:** Phase 04 (JSON persistence and storage engine) is complete.
Repositories, atomic JSON file I/O, backup/restore, the storage-backed list/data
commands, structured help and the interactive command browser are implemented
and tested. DSA algorithms remain deferred.

---

## 1. Technology stack

| Concern              | Choice                                   |
| -------------------- | ---------------------------------------- |
| Language             | Java 21 (compiled with `--release 21`)    |
| Build                | Maven 3.9+ (wrapper included)             |
| CLI framework        | Picocli 4.7                              |
| JSON                 | Jackson Databind                         |
| Logging              | SLF4J + Logback                          |
| Interactive UI       | JLine 3 (inline prompts + optional full-screen command browser) |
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

# Full-screen command browser (optional)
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

`interactive` opens the full-screen command browser. It is an optional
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
  (no command options)              Full-screen command browser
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
| `cli.commands.interactive`     | Full-screen command browser (JLine + ANSI, alternate screen)          |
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
| Emergency | `EmergencyCall`, `EmergencyPriority`, `EmergencyStatus` | Numeric priorities `CRITICAL=1`, `SERIOUS=2`, `NORMAL=3` with a `BY_URGENCY` comparator for min-heaps; statuses `PENDING`, `DISPATCHED`, `COMPLETED`, `CANCELLED`; terminal states via `isTerminal()`. |
| Hospital | `Hospital`, `HospitalStatus`, `Patient`, `PatientStatus` | `0 <= availableBeds <= totalBeds`; emergency capacity `<= totalBeds`; severity `1..10`; patient states `ADMITTED`, `UNDER_TREATMENT`, `DISCHARGED`, `TRANSFERRED`. |
| Road network | `Road`, `CityArea`, `RoadStatus` | 12 Lahore areas; distance > 0 km; travel time > 0 min; optional positive traffic weight; bidirectional unless `oneWay`; `connects(from, to)` honours direction. |
| Traffic | `TrafficSignal`, `TrafficPhase`, `TrafficTiming`, `TrafficOptimizationResult` | Current green time must be within `[minimum, maximum]`; vehicle and waiting counts are non-negative. |
| Communication | `CompressedMessage`, `CharacterFrequency`, `CompressionStatistics` | Binary bit string; exact frequency table; positive sizes; ratio = original / compressed; no Huffman logic yet. |
| Cache metadata | `CacheEntryMetadata`, `CacheStatistics` | Access timestamps are monotonic; counters are non-negative; hit/miss ratios are derived; no cache data structure yet. The bonus hospital LRU cache must eventually be hand-built from a custom HashMap plus a doubly linked list, not `LinkedHashMap`. |
| Shared validation | `DomainValidation` | Identifier, text, contact, range, positive/non-negative and timestamp rules, shared with CLI converters. |

### JSON persistence engine (Phase 04)

The storage root is `ApplicationConfig.dataDirectory` (configurable via the JSON
configuration file or `SMARTCITY_DATA_DIR`). The default tree is:

```text
<data>/
├── emergencies/emergency_calls.json
├── hospitals/hospitals.json
├── hospitals/patients.json
├── roads/areas.json
├── roads/roads.json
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
  cover emergencies, hospitals, patients, roads and traffic signals.
- `RepositoryTransaction` compensates applied writes in reverse order.
  `HospitalAdmissionService` uses it so bed availability and patient admission,
  transfer or discharge cannot diverge on a persistence failure.
- `BackupService` writes timestamped directory or `.zip` backups with a SHA-256
  manifest. `RestoreService` validates the backup, creates a mandatory
  pre-restore safety backup, swaps data in, and rolls back on failure. Backups
  are excluded from their own contents.
- `DataExportService` writes a portable `DataBundle` JSON document.
- The cache metadata file stores metadata only; it is not the LRU cache. The
  cache itself (custom HashMap + doubly linked list) comes later.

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

### Default locations (XDG on Linux)

| Purpose     | Default                                             |
| ----------- | --------------------------------------------------- |
| Config file | `$XDG_CONFIG_HOME/smartcity/config.json`             |
| Data        | `$XDG_DATA_HOME/smartcity`                            |
| Backups     | `<data>/backups`                                     |
| Logs        | `$XDG_STATE_HOME/smartcity/logs`                      |

When the XDG variables are unset they fall back to `~/.config`, `~/.local/share`
and `~/.local/state`.

### JSON configuration

The configuration file is optional:

```json
{
  "dataDirectory": "~/.local/share/smartcity",
  "backupDirectory": "~/.local/share/smartcity/backups",
  "logDirectory": "~/.local/state/smartcity/logs",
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
| `SMARTCITY_DATA_DIR`  | Data directory                                     |
| `SMARTCITY_BACKUP_DIR`| Backup directory                                   |
| `SMARTCITY_LOG_DIR`   | Log directory                                      |
| `SMARTCITY_COLOR`     | `auto`, `always` or `never`                         |
| `SMARTCITY_LOG_LEVEL` | Log level                                          |
| `NO_COLOR`            | Disables color unless `SMARTCITY_COLOR` overrides   |
| `XDG_CONFIG_HOME`     | Base for the default config path                   |
| `XDG_DATA_HOME`       | Base for the default data path                     |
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

## 9. Interactive navigation

The CLI is command-first. `smartcity interactive` opens an optional full-screen
command browser built on JLine and ANSI terminal control:

```bash
smartcity interactive
smartcity --no-color interactive
```

Keys:

| Key | Action |
| --- | --- |
| `↑/↓` or `k/j` | Move the selection |
| `→/Enter` or `l` | Open a command group |
| `←/Backspace` or `b` | Go to the previous level |
| `g` | Return to the root |
| `/` | Search commands |
| `Enter` | Apply the search |
| `Esc` | Clear the search or close help |
| `PgUp/PgDn` | Scroll the details pane |
| `r` | Run the selected command when it has no required arguments |
| `h` | Toggle the key-binding help |
| `q` | Quit |

The browser shows the command tree on the left and the selected command's full
Picocli help, options and examples on the right. Running a command temporarily
leaves the alternate screen, executes it through a fresh command line, and
returns after Enter. Commands with required arguments are not run from the
browser; the status line names the required options so they can be supplied in
the shell.

For future commands that need several inputs, `cli.interactive` also provides
inline JLine prompts: up/down moves, right/enter selects, left/escape/backspace
goes back, and `q` cancels. `PromptResult` distinguishes `VALUE`, `BACK` and
`CANCELLED`, and `SelectionModel` is a pure, unit-tested state machine.

Both interfaces are optional; neither replaces the direct command syntax and
neither is a numbered menu.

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
- interactive command browser: navigation model, search/back/help behavior,
  rendered frame width, details and examples, and shared terminal key parsing.

Current result: **194 tests, 0 failures**.

---

## 12. Phase 04 scope

Implemented:

- JSON persistence engine with a single file gateway, atomic writes,
  read-before-write semantics and corruption preservation;
- storage layout and idempotent initialization of the default data tree;
- type-safe repository contracts and JSON implementations for emergencies,
  hospitals, patients, roads and traffic signals;
- strict duplicate-ID, missing-record and invalid-JSON handling;
- multi-file repository transactions with compensating rollback, used by
  hospital admission, transfer and discharge;
- timestamped directory/zip backups with SHA-256 manifests, validation,
  mandatory pre-restore safety backups and restore rollback;
- portable data export bundles;
- CLI integration for `emergency list`, `hospital list`, `hospital patient`,
  `road list`, `data export`, `data backup` and `data restore`;
- structured help layout with section headings, required-option markers and
  per-group examples;
- optional full-screen `interactive` command browser with search, breadcrumbs,
  scrollable help, `r` execution for commands without required arguments, and
  shared key handling;
- 194 unit and integration tests.

Deliberately deferred:

- DSA implementations (min-heap, AVL tree, graph algorithms, Dijkstra, A*,
  Huffman coding, LRU cache);
- the remaining planned business commands;
- the in-memory LRU cache itself (custom HashMap + doubly linked list);
- analytics and simulation.

Phase 05 is not started.
