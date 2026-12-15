<a id="top"></a>

<div align="center">
  <img src="src/main/resources/com/tms/view/branding/tms-logo.png" alt="TMS white truck logo on a blue background" width="112">
  <h1>TMS (Beta)</h1>
  <p><strong>Transport Management System</strong></p>
  <p>A Windows desktop application for managing transport requests, fleet assignments, mission progress, and related payments and expenses.</p>
  <p>
    <img src="https://img.shields.io/badge/Beta-1.8.1-0844C6" alt="Beta version 1.8.1">
    <img src="https://img.shields.io/badge/Java-17-152447" alt="Java 17">
    <img src="https://img.shields.io/badge/JavaFX-17.0.6-0844C6" alt="JavaFX 17.0.6">
    <img src="https://img.shields.io/badge/MySQL-8.4-152447" alt="MySQL 8.4 deployment">
    <img src="https://img.shields.io/badge/Windows-x64-0844C6" alt="Windows x64 installer">
  </p>
  <p><a href="https://github.com/Abamahdi7/TMS/releases/tag/v1.8.1">Download</a> · <a href="#getting-started">Getting started</a> · <a href="#screenshots">Screenshots</a> · <a href="#architecture">Architecture</a> · <a href="#testing-and-quality">Testing</a></p>
</div>

<details>
<summary>Table of contents</summary>

- [About and scope](#about-and-scope)
- [Main features](#main-features)
- [Business workflow](#business-workflow)
- [Roles and permissions](#roles-and-permissions)
- [Business rules](#business-rules)
- [Screenshots](#screenshots)
- [Getting started](#getting-started)
- [Demo mode](#demo-mode)
- [Analytics and Excel reports](#analytics-and-excel-reports)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Database](#database)
- [Project structure](#project-structure)
- [Testing and quality](#testing-and-quality)
- [Version and roadmap](#version-and-roadmap)
- [Documentation](#documentation)
- [Development team and contributing](#development-team-and-contributing)
- [License and acknowledgments](#license-and-acknowledgments)

</details>

## About and scope

TMS grew from a collaborative academic software project. It models the work of a transport operator from intake through dispatch and financial follow-up. The two original request types were transport only and sale with delivery. Both use the same request and mission workflow in the current Beta. The original functional brief is available in the [V1 repository README](https://github.com/Abamahdi7/TMS#readme).

The application gives dispatchers and administrators a shared record of clients, fleet resources and missions. Finance staff can track payments and operational expenses against those records. The project is a desktop Beta for evaluation. Invoicing, a separate sales-order or inventory module, GPS tracking, online payment processing and customer or driver portals fall outside the current application.

## Main features

| Area | What the Beta supports |
|---|---|
| Accounts | Sign-in, confirmed sign-out, inactivity checks, editable personal profile, language and navigation preferences. |
| Clients | Create and edit contact, tax and address details. Archive or reactivate a client while retaining working periods. Review dependencies before permanent deletion. |
| Fleet and drivers | Maintain registration, vehicle type and model, capacity, condition and purchase details. Record driver contact and licence validity, assign a vehicle and sort fleet lists. |
| Requests | Create either request type in draft, record cargo and optional quantities and weights, validate or cancel when eligible, and track closure. |
| Missions | Schedule validated requests, select vehicles and drivers, detect resource conflicts and track arrival, waiting, unloading and completion. |
| Finance | Announce payments, confirm or reject eligible payments, and record mission expenses. Amounts and exports use Moroccan dirhams (MAD). |
| Search and audit | Search requests by ID, client or cargo description and combine type, state and date filters. Review and filter recorded audit events. |
| Reports and exports | Review date-scoped analytics and export native Excel workbooks. The analytics view also offers raw CSV. Several operational views export their tables to Excel. |
| Demo and interface | Generate an optional fictional dataset. Use French, English or Arabic with Arabic right-to-left layout, compact navigation and collapsible entry forms. Some legacy text still appears in French. |

## Business workflow

A **transport-only** request covers freight transport for an existing client. A **sale-with-delivery** request uses the second request type to identify the delivery context. Both are handled as transport requests, with shared validation, scheduling and financial tracking.

```mermaid
flowchart LR
    A[Client] --> B[Draft transport request]
    B --> C[Validate request]
    C --> D[Plan a mission and assign resources]
    D --> E[Start, arrive and unload]
    E --> F[Complete mission and close eligible request]
    C --> G[Announce payment]
    F --> G
    G --> H[Confirm or reject payment]
    E --> I[Record mission expenses]
    H --> J[Review analytics and export]
    I --> J
```

## Roles and permissions

Authorization is checked by service actions. An account can hold several roles.

| Role | Available permissions and responsibilities |
|---|---|
| `ADMIN` | Manage clients and fleet, process requests and missions, announce payments, manage demo data and perform dependency-aware permanent deletions. |
| `FINANCIER` | Confirm or reject eligible payments, manage expenses and maintain eligible payment amounts. |
| `COORD` | Defined in the model. The current planning mutations require `ADMIN`. |
| `COMMERCIAL` | Defined in the model. The current client and request mutations require `ADMIN`. |
| `READER` | Uses the authenticated read paths. This role grants no write actions on its own. |

The standard Beta account on a newly initialized schema has `ADMIN` and `FINANCIER`. Clients and drivers are business records. The application has no separate client or driver login.

## Business rules

- Clients require a name and at least one valid contact method. Duplicate fiscal IDs and matching contacts are checked. Closing and reopening a client relationship records separate periods.
- A request’s total cargo weight is calculated from quantity and unit weight when both are known. Unknown weight stays unspecified. Validation and cancellation use state checks, including checks for missions or confirmed payments before cancellation.
- Mission scheduling checks date order, driver licence and assignment, known payload capacity and overlapping bookings. The scheduling write rechecks resource availability inside a transaction.
- Mission progress uses expected-state updates. Completing the final outstanding mission can close its request when the relevant mission conditions are satisfied.
- Financial operations validate positive amounts and decimal precision. Confirmed receipts and expenses are aggregated separately. Net cash is confirmed receipts minus recorded expenses.
- Permanent deletions preview direct and indirect dependencies. High-impact deletions require additional confirmation. Transactions preserve shared resources, reject changed previews and roll back failed deletes. A deleted vehicle’s driver assignment can be cleared while retaining the driver.
- The dashboard groups records within an inclusive reporting interval. Request and payment records use creation dates, missions use planned start or request creation when unplanned, and expenses use the expense date.

[Back to top](#top)

## Screenshots

These captures use the local 1.8.1 build and fictional demo data. The Excel preview was rendered from the workbook generated by TMS.

| Sign-in | Clients |
|---|---|
| ![TMS sign-in](docs/assets/screenshots/login.png) | ![Client management with demo records](docs/assets/screenshots/clients.png) |
| **Planning and missions** | **Analytics** |
| ![Mission planning table and status legend](docs/assets/screenshots/planning.png) | ![Analytics with reporting dates and Excel export](docs/assets/screenshots/analytics.png) |

[Vehicles and drivers](docs/assets/screenshots/fleet.png) · [Requests](docs/assets/screenshots/requests.png) · [Finance](docs/assets/screenshots/finance.png) · [Search](docs/assets/screenshots/search.png) · [Audit log](docs/assets/screenshots/audit.png)

![Excel dashboard with KPI cards, editable charts and MAD amounts](docs/assets/screenshots/excel-dashboard.png)

## Getting started

### Windows installer

1. Download **TMS Beta Setup.exe** from [GitHub Releases](https://github.com/Abamahdi7/TMS/releases/tag/v1.8.1) and run it on Windows x64. The installer bundles Java, JavaFX and the JDBC driver, and creates desktop and Start menu shortcuts.
2. Provision a MySQL 8.4 server or use an existing TMS schema. For a fresh setup, create an empty schema and an application account with bootstrap privileges. Configure the connection using the [database setup guide](src/main/resources/db/SETUP.md).
3. Open **TMS (Beta)**. On a new evaluation database, sign in as `admin` with password `admin123`. The application initializes the schema. The first administrator login offers demo generation or an empty business database.

The local distribution contains the installer. The [historical project repository](https://github.com/Abamahdi7/TMS) is a project reference and does not establish availability of the latest Windows build.

### Run from source

Install JDK 17, Maven and MySQL 8.4. From an existing copy of the current source, create an empty schema using the [database setup guide](src/main/resources/db/SETUP.md). On Windows the default connection file is `%LOCALAPPDATA%\TMS\database.properties`. A minimal example follows.

```properties
url=jdbc:mysql://127.0.0.1:3306/tms?serverTimezone=UTC
user=tms_app
password=REPLACE_WITH_YOUR_MYSQL_PASSWORD
```

Set `TMS_DB_CONFIG` to use a different configuration file. `TMS_DB_URL`, `TMS_DB_USER` and `TMS_DB_PASSWORD` take precedence over the corresponding file entries.

```powershell
mvn clean verify
mvn javafx:run
```

Schema scripts and migrations are in [the database resources](src/main/resources/db). Back up an existing database before applying its missing migrations. For the Windows installer build, use JDK 17 and WiX 3 with Maven and WiX on `PATH`.

```powershell
.\build\Package-Windows.ps1 -Destination .\dist
```

## Demo mode

The first successful administrator login on a newly initialized database offers an opt-in demo. Generate it later through **Account Settings → Demo data**. The dataset includes 50 fictional Moroccan clients, vehicles, drivers, transport requests, missions and payments, with linked expenses, client periods, assignments and audit entries. Generation, removal and regeneration use transactions. Demo ownership is recorded by database ID, and removal rolls back if real records still depend on the sample data.

## Analytics and Excel reports

The analytics screen shows request status and monthly activity, confirmed receipts, expenses and net cash. Pick the reporting dates before refreshing or exporting. **Export Excel dashboard** produces a genuine `.xlsx` with an overview, request analysis, mission analysis, financial analysis and a detailed-record sheet. The workbook includes the official logo, six KPI cards, three editable charts, status colors, native dates and MAD values. Detail tables have filters and frozen headers. **Raw CSV** remains available for analytics data.

## Technology stack

| Technology | Role |
|---|---|
| [Java 17](https://openjdk.org/projects/jdk/17/) | Application code and bundled runtime. |
| [JavaFX](https://openjfx.io/) 17.0.6, FXML, CSS | Desktop interface, declarative layouts, styling and visualizations. |
| [MySQL](https://dev.mysql.com/doc/refman/8.4/en/) 8.4 and Connector/J 8.2.0 | Database and JDBC access. |
| [Maven](https://maven.apache.org/) | Build, dependency resolution and test execution. |
| JUnit Jupiter 5.10.0 and Mockito 5.19.0 | Unit and service tests. |
| jBCrypt 0.4 | Password hashing. |
| Java ZIP/XML and Office Open XML | Creation of native Excel workbooks. |
| `jpackage` and WiX 3 | Windows application image and installer. |

## Architecture

```mermaid
flowchart LR
    A[JavaFX views - FXML and CSS] --> B[Controllers]
    B --> C[Services and validation]
    C --> D[DAO and prepared SQL]
    D --> E[(MySQL)]
    B -. renders .-> F[Models]
    C -. applies rules to .-> F
    D -. maps result sets to .-> F
```

Controllers bind views to application actions. Services enforce permissions and business rules, and DAOs handle queries and transactional database changes. Models carry records and analytics results. Configuration handles JDBC and schema initialization. Utility classes provide session, password and localization support. Export services build workbook files from records or reporting data. FXML, CSS, branding, database scripts and translations live under resources.

## Database

MySQL uses primary keys and foreign keys to protect relationships. A client can have several requests and working periods. A request can have several missions and payments. Missions refer to vehicles and drivers and have linked expenses. The user role junction permits multiple roles per account. Demo ownership is tracked separately by entity and record ID.

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigns
    USERS ||--o| USER_PROFILES : has
    USERS o|--o{ AUDIT_LOG : records
    CLIENTS ||--o{ CLIENT_PERIODS : tracks
    CLIENTS ||--o{ REQUESTS : submits
    REQUESTS ||--o{ MISSIONS : schedules
    REQUESTS ||--o{ PAYMENTS : receives
    VEHICLES o|--o{ DRIVERS : assigned_to
    VEHICLES o|--o{ MISSIONS : used_by
    DRIVERS o|--o{ MISSIONS : carries_out
    MISSIONS ||--o{ EXPENSES : incurs
```

See the [schema and migrations](src/main/resources/db) and the [implementation notes](docs/implementation-and-verification.md) for details on integrity, destructive actions and verification.

## Project structure

```text
.
├── build/
│   ├── Package-Windows.ps1     Windows distribution build
│   └── qa/                    Isolated workflow verification harness
├── docs/                      Implementation notes and current preview images
├── images/                    Legacy documentation images
├── src/
│   ├── main/
│   │   ├── java/com/tms/       Controllers, models, services, DAOs, config and utilities
│   │   └── resources/         JavaFX views, branding, translations and database scripts
│   └── test/                  Maven test suite
└── pom.xml                    Version, dependencies and build configuration
```

## Testing and quality

Run `mvn test` for the automated suite. The 1.8.1 build passed **18 Maven tests**. Earlier release verification exercised authentication, onboarding, mission and payment transitions, deletion rollback, and installation in disposable environments. For 1.8.1, separate MySQL checks verified date boundaries, status counts and financial totals. The original dashboard workbook design was opened and re-saved in LibreOffice Calc, and the MAD format was checked in the updated workbook. Microsoft Excel itself remains unverified.

Passwords use salted bcrypt hashes. Session checks guard mutations and authenticated reads. Prepared statements, validation, database constraints and transactions protect the tested operations. The default Beta credentials are intended for isolated evaluation. The installer is unsigned. See the [verification notes](docs/implementation-and-verification.md) for known gaps.

## Version and roadmap

**1.8.1 is a Beta for evaluation and further development.** It builds on the original Java desktop workflow with client reactivation, dependency-aware deletion, stronger scheduling checks, richer finance and audit records, demo data, multilingual navigation and a packaged Windows installer. Excel reporting and MAD currency formatting are part of the current build.

- [x] Request intake, fleet assignments, mission tracking and financial follow-up.
- [x] Date-scoped Excel analytics, opt-in demo data and Windows packaging.
- [ ] Finish translating legacy validation and dialog text.
- [ ] Extend verification in Microsoft Excel and across keyboard and display configurations.
- [ ] Review original role separation, incident tracking and the sales scope before implementation.

## Documentation

| Reference | Purpose |
|---|---|
| [Database setup](src/main/resources/db/SETUP.md) | MySQL setup, configuration, bootstrap and first sign-in. |
| [Schema and migrations](src/main/resources/db) | Current entities, constraints and database changes. |
| [Implementation and verification notes](docs/implementation-and-verification.md) | Current behavior, differences from V1, QA scope and academic sources. |
| [Original V1 project brief](https://github.com/Abamahdi7/TMS#readme) | Historical objectives and requirements. |

## Development team and contributing

The original local Git history credits **6db9**, **Abamahdi7**, **ANADDAM36**, **by7e**, **c0r9**, **hicham**, **ilyassoux** and **sous204**. Adam Abamahdi’s individual Iteration 3 report documents work on the analytics model and aggregates. [Adam Abamahdi’s GitHub profile](https://github.com/Abamahdi7)

Authorized contributors should preserve the MVC, service and DAO boundaries, test data changes on disposable schemas, and run `mvn test` before review. For a bug report, include the application version, reproduction steps, expected and observed behavior, and sanitized screenshots or logs. Coordinate proposed features and release work with the team. [Original project repository](https://github.com/Abamahdi7/TMS)

## License and acknowledgments

The current project tree contains no explicit license file. The centered header and collapsible contents were inspired by [Best-README-Template](https://github.com/othneildrew/Best-README-Template). The Windows distribution uses the JDK packaging tools and the [WiX Toolset](https://wixtoolset.org/).

[Back to top](#top)

