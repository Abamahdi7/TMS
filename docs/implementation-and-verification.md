# TMS Beta implementation and verification

## Reading the project sources

Version 1.8.1 uses the current local JavaFX source, Maven configuration, SQL schema and migrations, and the Windows packaging script. The latest workbook has a date-scoped dashboard and MAD amounts. The public V1 repository documents the original design. Its architecture figures and technology list are historical references. [V1 specification](https://github.com/Abamahdi7/TMS#readme) · [Phase 1 architecture and diagrams](https://github.com/Abamahdi7/TMS/tree/main/PHASE%201%20-%20Conception/Architecture%20%26%20Mod%C3%A9lisation) · [Phase 2 technology notes](https://github.com/Abamahdi7/TMS/blob/main/PHASE%202%20-%20Developpement%20des%20fonctionnalit%C3%A9s%20de%20base%20et%20int%C3%A9gration%20initiale/TECHNOLOGIES.md)

Two local Iteration 3 reports describe the work on search, reporting and regression tests. Adam Abamahdi's individual Iteration 3 report identifies his analytics contribution. The reports provide academic context. Faculty, degree, academic year and supervisor assignments could not be confirmed from the reviewed documents.

## Differences from V1

| Original design topic | Current behavior |
|---|---|
| Separate sale order with delivery | Sale with delivery is a request type sharing the transport workflow. The current schema has no separate orders or invoices. |
| Coordinator and commercial responsibilities | Both roles are defined. Scheduling and request and client mutations generally require Administrator. Finance has its own write checks. |
| Availability, incident and delay history | Resource conflicts are evaluated against scheduled missions. Separate unavailability and incident registers are outside the current schema. |
| Debt balances and financial correction movements | The application records payments and expenses and reports net cash. A complete sales debt ledger and reversal system remain outside the current scope. |
| Audit and company separation | Selected operations are logged. The current schema and service layer do not establish multi-company isolation or a complete before-and-after trail for every operation. |
| Limited exports | The Beta includes table workbooks and a five-sheet analytics workbook with three native charts, plus raw analytics CSV. |

## Verification record

| Scope | Evidence |
|---|---|
| 1.8.1 automated suite | 18 Maven tests passed during the documentation audit. |
| 1.8.1 reporting | Isolated MySQL checks compared date-scoped request and mission counts, payment states and amounts, and expense totals. The generated workbook was checked for its MAD format. |
| 1.8 dashboard design | Empty and populated workbooks were opened and re-saved in LibreOffice Calc. Three native charts survived the round trip. Microsoft Excel was unavailable for a separate test. |
| Earlier Beta workflow tests | Release QA exercised first-login demo choices, validation, planning, financial transitions, grouped deletion with rollback, authorization, search and Windows installation. The harness in the project is intended for a disposable MySQL schema. |
| Documentation previews | The JavaFX captures came from the packaged 1.8.1 application with fictional records in a temporary MySQL schema. The Excel preview came from the 1.8.1 sample workbook rendered in Calc. |

## Data integrity and remaining work

The schema links users and roles, clients and working periods, requests and missions, and their financial records. Session and role checks protect the main mutation paths. BCrypt hashes protect stored application passwords. Database transactions cover demo operations and dependency-aware deletion. Confirmations distinguish ordinary from higher-impact permanent deletion. Audit entries support investigation but do not constitute a complete immutable audit trail.

Legacy translations, broader keyboard and display verification, concurrent-use stress tests and independent Microsoft Excel testing remain areas for further verification. The shared Beta login is suitable for an isolated evaluation database. The installer is unsigned and requires an external MySQL server.
