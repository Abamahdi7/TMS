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
  <p><a href="https://abamahdi7.github.io/TMS-Official/">Website</a> · <a href="https://abamahdi7.github.io/TMS-Official/offer/">Offre spéciale — 6 mois offerts</a></p>
  <p><a href="https://github.com/Abamahdi7/TMS/releases/tag/v1.8.1">Download</a> · <a href="#getting-started">Getting started</a> · <a href="#screenshots">Screenshots</a> · <a href="#architecture">Architecture</a> ·</p>
</div>


<details>
<summary>Contents</summary>

- [Overview](#overview)
- [Screenshots](#screenshots)
- [Getting started](#getting-started)
- [Reports](#reports)
- [Architecture](#architecture)
- [Development](#development)
- [Project information](#project-information)

</details>

## Overview

TMS helps transport teams manage clients, vehicles, drivers, requests, missions and financial follow-up.

- Maintain client contacts, addresses and working periods.
- Manage vehicles, driver licences and assignments.
- Schedule requests and track mission progress.
- Record payments and expenses in Moroccan dirhams (MAD).
- Search requests, review activity and export reports.
- Explore optional fictional demo data.
- Choose French, English or Arabic and compact navigation.

TMS 1.8.1 is a Beta for evaluation. Some legacy labels remain in French. MySQL configuration is required.

## Screenshots

| Sign-in | Clients |
|---|---|
| ![TMS sign-in](docs/assets/screenshots/login.png) | ![Client management with demo records](docs/assets/screenshots/clients.png) |
| **Planning and missions** | **Analytics** |
| ![Mission planning table and status legend](docs/assets/screenshots/planning.png) | ![Analytics with reporting dates and Excel export](docs/assets/screenshots/analytics.png) |

[Vehicles and drivers](docs/assets/screenshots/fleet.png) · [Requests](docs/assets/screenshots/requests.png) · [Finance](docs/assets/screenshots/finance.png) · [Search](docs/assets/screenshots/search.png) · [Audit log](docs/assets/screenshots/audit.png)

![Excel dashboard with KPI cards, editable charts and MAD amounts](docs/assets/screenshots/excel-dashboard.png)



## Getting started

1. Download **TMS Beta Setup.exe** from [Releases](https://github.com/Abamahdi7/TMS/releases/tag/v1.8.1) and run it on Windows x64.
2. Install MySQL Server 8.4 or connect to an existing compatible server.
3. Follow the [installation guide](docs/installation.md) to configure the database.
4. Launch **TMS (Beta)**. A fresh evaluation database uses the shared Beta login documented in the guide. After signing in, choose demo data or an empty database.

The installer includes Java and the application libraries. Demo data can be generated or removed later through Account Settings.

## Reports

Select a reporting period to view request activity, mission statistics, receipts and expenses. The Excel dashboard includes KPI cards, editable charts and five worksheets. Table exports and raw analytics CSV are also available. Financial values use MAD.

## Architecture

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

The application uses JavaFX views, controllers, services, models and JDBC data access.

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

Database relationships connect requests to clients, missions, payments and expenses.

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

## Development

| Component | Version or purpose |
|---|---|
| Java | 17 |
| JavaFX | 17.0.6, FXML and CSS |
| MySQL | 8.4, Connector/J 8.2.0 |
| Maven | Build and dependencies |
| JUnit / Mockito | 5.10.0 / 5.19.0 |
| jBCrypt | Password hashing |
| Office Open XML | Excel files and charts |
| jpackage / WiX | Windows packaging |

Configure MySQL using the [installation guide](docs/installation.md), then run:

```powershell
mvn clean verify
mvn javafx:run
```

Build a Windows installer with JDK 17, Maven and WiX 3 on the build environment:

```powershell
.uild\Package-Windows.ps1 -Destination .\dist
```

Source is organized under `src/main/java/com/tms`, interface and database resources under `src/main/resources`, and tests under `src/test`. Run `mvn test` before submitting changes. Share reproducible bug reports with sanitized logs and screenshots.

## Project information

The [project repository](https://github.com/Abamahdi7/TMS) includes the source and [database schema](src/main/resources/db). Historical design material is available in [docs/history](docs/history). The installer is unsigned. Microsoft Excel compatibility and additional display configurations remain areas for further testing.

The repository currently has no explicit license file. README layout inspiration comes from [Best-README-Template](https://github.com/othneildrew/Best-README-Template).

[Back to top](#top)
