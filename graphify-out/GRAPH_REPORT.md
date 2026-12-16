# Graph Report - medical-appointment-booking  (2026-12-11)

## Corpus Check
- 139 files · ~54,711 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 6 file(s) not represented in the graph (top: (none) 3, .properties 1, .cmd 1)

## Summary
- 1142 nodes · 2237 edges · 81 communities (54 shown, 27 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 178 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `637f3db2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ProviderProfile
- ProviderProfileJpaRepository
- ProviderPortalViewController.java
- ManageProviderProfileService
- AvailabilitySlot
- steps
- ServiceOffering
- User
- common.ps1
- spring
- Booking
- org.junit.jupiter.api.Test
- healthcheck
- UserJpaRepository
- ManageProviderProfileServiceTest.java
- CreateBookingService
- Tasks: Fejlesztői belépés és használati útmutató
- AmqpConfiguration
- PublicProviderController.java
- org.springframework.transaction.annotation.Transactional
- OutboxEventEntity
- PublicProviderViewControllerTest
- .create
- ObservabilityConfiguration
- org.springframework.web.bind.annotation.GetMapping
- .recommend
- DevelopmentLoginIntegrationTest.java
- RecommendationProjectionEntity
- Tasks: [FEATURE NAME]
- speckit-analyze/SKILL.md
- ProviderMapViewTest.java
- ModuleBoundaryTest.java
- MedicalAppointmentBookingApplication.java
- spring
- IntegrationTestConfiguration.java
- hu.medicalappointment:medical-appointment-booking
- Tasks: Orvosi időpontfoglaló rendszer
- java.security.Principal
- Tasks: Frontend és foglalási élmény
- SecurityConfiguration.java
- Execution Steps
- Feature Specification: [FEATURE NAME]
- Döntések és indoklás
- Feature Specification: Orvosi időpontfoglaló rendszer
- speckit-plan/SKILL.md
- speckit-specify/SKILL.md
- speckit-tasks/SKILL.md
- Core Principles
- Core Principles
- Implementation Plan: [FEATURE]
- Entitások
- speckit-checklist/SKILL.md
- Orvosi időpontfoglaló rendszer
- Specification Quality Checklist: Orvosi időpontfoglaló rendszer
- Implementation Plan: Orvosi időpontfoglaló rendszer
- Specification Quality Checklist: Frontend és foglalási élmény
- Implementation Plan: Frontend és foglalási élmény
- speckit-clarify/SKILL.md
- speckit-implement/SKILL.md
- Adatmodell: Orvosi időpontfoglaló rendszer
- Data Model: Frontend és foglalási élmény
- Feature Specification: Frontend és foglalási élmény
- Status
- speckit-constitution/SKILL.md
- 002-frontend-backend-integration/quickstart.md
- Döntések
- ProviderServiceController
- speckit-taskstoissues/SKILL.md
- [CHECKLIST TYPE] Checklist: [FEATURE NAME]
- Quickstart: Orvosi időpontfoglaló rendszer
- UI Flow Contract: Frontend és foglalási élmény
- Quickstart: Frontend és foglalási élmény
- User Scenarios & Testing *(mandatory)*
- OpenApiContractTest.java
- graphify.agent.md
- copilot-instructions.md
- 003-development-login-guide/quickstart.md

## God Nodes (most connected - your core abstractions)
1. `ProviderProfileJpaRepository` - 57 edges
2. `ProviderProfile` - 56 edges
3. `Booking` - 39 edges
4. `ServiceOffering` - 38 edges
5. `AvailabilitySlotJpaRepository` - 36 edges
6. `UserJpaRepository` - 35 edges
7. `AvailabilitySlot` - 32 edges
8. `ProviderPortalViewController` - 31 edges
9. `BookingJpaRepository` - 30 edges
10. `User` - 30 edges

## Surprising Connections (you probably didn't know these)
- `4. Hibák, üres állapotok és jogosultságok szerveroldali kezelése` --references--> `SecurityConfiguration`  [INFERRED]
  specs/002-frontend-backend-integration/research.md → backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java
- `ProviderAvailabilityController` --references--> `ManageAvailabilityService`  [EXTRACTED]
  backend/src/main/java/hu/medicalappointment/booking/availability/web/ProviderAvailabilityController.java → backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java
- `ProviderPortalViewController` --references--> `ManageAvailabilityService`  [EXTRACTED]
  backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java → backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java
- `AvailabilitySlotJpaRepository` --references--> `AvailabilitySlot`  [EXTRACTED]
  backend/src/main/java/hu/medicalappointment/booking/availability/infrastructure/AvailabilitySlotJpaRepository.java → backend/src/main/java/hu/medicalappointment/booking/availability/domain/AvailabilitySlot.java
- `ProviderSlotView` --references--> `AvailabilitySlot`  [EXTRACTED]
  backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java → backend/src/main/java/hu/medicalappointment/booking/availability/domain/AvailabilitySlot.java

## Import Cycles
- None detected.

## Communities (81 total, 27 thin omitted)

### Community 0 - "ProviderProfile"
Cohesion: 0.12
Nodes (6): ProviderProfile, Status, DRAFT, PUBLISHED, SUSPENDED, ProfileForm

### Community 1 - "ProviderProfileJpaRepository"
Cohesion: 0.05
Nodes (18): ManageAvailabilityService, AvailabilitySlotJpaRepository, AvailabilityResponse, PublicAvailabilityController, CancelProviderBookingService, ManageServiceCatalog, PublicServiceCatalog, ServiceOfferingJpaRepository (+10 more)

### Community 3 - "ManageProviderProfileService"
Cohesion: 0.24
Nodes (3): ManageProviderProfileService, Input, ProviderProfileController

### Community 4 - "AvailabilitySlot"
Cohesion: 0.07
Nodes (10): ConflictException, AvailabilitySlot, Status, BOOKED, CLOSED, OPEN, Input, ProviderAvailabilityController (+2 more)

### Community 5 - "steps"
Cohesion: 0.06
Nodes (30): args, inputs, integration, spec, default, prompt, type, any (+22 more)

### Community 6 - "ServiceOffering"
Cohesion: 0.09
Nodes (5): ServiceOffering, Status, ACTIVE, INACTIVE, ProviderBookingTestDataFactory

### Community 7 - "User"
Cohesion: 0.06
Nodes (13): ProcessedEventEntity, ProcessedEventRepository, Role, PATIENT, PROVIDER, Status, ACTIVE, DISABLED (+5 more)

### Community 8 - "common.ps1"
Cohesion: 0.17
Nodes (17): Find-SpecifyRoot(), Format-SpecKitCommand(), Get-CurrentBranch(), Get-FeaturePathsEnv(), Get-InvokeSeparator(), Get-NormalizedPriority(), Get-Python3Command(), Get-RepoRoot() (+9 more)

### Community 9 - "spring"
Cohesion: 0.08
Nodes (23): password, url, username, web, include, enabled, ddl-auto, hibernate (+15 more)

### Community 10 - "Booking"
Cohesion: 0.09
Nodes (4): Booking, BookingView, PatientBookingViewController, CancelInput

### Community 11 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (5): ProviderAvailabilityIntegrationTest, BookingControllerIntegrationTest, DevelopmentSecurityConfigurationTest, ProviderWorkflowIntegrationTest, RecommendationControllerIntegrationTest

### Community 12 - "healthcheck"
Cohesion: 0.14
Nodes (17): POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER, interval, retries, test, timeout, environment (+9 more)

### Community 13 - "UserJpaRepository"
Cohesion: 0.24
Nodes (4): BookingJpaRepository, PatientBookingController, ProviderBookingController, UserJpaRepository

### Community 14 - "ManageProviderProfileServiceTest.java"
Cohesion: 0.13
Nodes (4): ProviderTimeZoneTest, CreateBookingServiceTest, ManageProviderProfileServiceTest, AppointmentRankerTest

### Community 16 - "Tasks: Fejlesztői belépés és használati útmutató"
Cohesion: 0.04
Nodes (40): Content Quality, Feature Readiness, Requirement Completeness, Specification Quality Checklist: Fejlesztői belépés és használati útmutató, Belépési szerződés, Adatmodell, Fejlesztői felhasználó, Kapcsolatok (+32 more)

### Community 26 - "org.springframework.web.bind.annotation.GetMapping"
Cohesion: 0.18
Nodes (5): AvailabilityView, ProviderCard, PublicProviderViewController, RecommendationView, TestEndpoints

### Community 30 - "Tasks: [FEATURE NAME]"
Cohesion: 0.07
Nodes (26): Dependencies & Execution Order, Format: `[ID] [P?] [Story] Description`, Implementation for User Story 1, Implementation for User Story 2, Implementation for User Story 3, Implementation Strategy, Incremental Delivery, MVP First (User Story 1 Only) (+18 more)

### Community 31 - "speckit-analyze/SKILL.md"
Cohesion: 0.08
Nodes (25): 1. Initialize Analysis Context, 2. Load Artifacts (Progressive Disclosure), 3. Build Semantic Models, 4. Detection Passes (Token-Efficient Analysis), 5. Severity Assignment, 6. Produce Compact Analysis Report, 7. Provide Next Actions, 8. Offer Remediation (+17 more)

### Community 35 - "spring"
Cohesion: 0.50
Nodes (3): url, spring, datasource

### Community 40 - "Tasks: Orvosi időpontfoglaló rendszer"
Cohesion: 0.09
Nodes (22): Felhasználói történetek sorrendje, Fokozatos szállítás, Formátum és teljesség ellenőrzése, Fázisfüggőségek, Függőségek és végrehajtási sorrend, Megvalósítási stratégia, MVP először: csak US1, Phase 1: Setup (+14 more)

### Community 41 - "java.security.Principal"
Cohesion: 0.30
Nodes (3): ProviderBookingView, ProviderPortalViewController, ProviderSlotView

### Community 42 - "Tasks: Frontend és foglalási élmény"
Cohesion: 0.09
Nodes (21): Dependencies & Execution Order, Implementation for User Story 1, Implementation for User Story 2, Implementation for User Story 3, Implementation Strategy, Incremental Delivery, MVP First, Notes (+13 more)

### Community 44 - "Execution Steps"
Cohesion: 0.12
Nodes (15): 1. Initialize Convergence Context, 2. Load Artifacts (Progressive Disclosure), 3. Build the Intent Inventory, 4. Assess the Codebase and Classify Findings, 5. Assign Severity, 6. Present the In-Session Findings Summary, 7. Append Convergence Tasks (or report converged), 8. Provide Next Actions (Handoff) (+7 more)

### Community 45 - "Feature Specification: [FEATURE NAME]"
Cohesion: 0.15
Nodes (12): Assumptions, Edge Cases, Feature Specification: [FEATURE NAME], Functional Requirements, Key Entities *(include if feature involves data)*, Measurable Outcomes, Requirements *(mandatory)*, Success Criteria *(mandatory)* (+4 more)

### Community 46 - "Döntések és indoklás"
Cohesion: 0.17
Nodes (11): Adatbázis és foglalási versenyhelyzet, Ajánlások, Döntések és indoklás, Eseménykézbesítés és konzisztencia, Java és Spring, Megoldatlan kérdések, Research: Orvosi időpontfoglaló rendszer, Rétegzett, moduláris monolit és eseményvezérelt mellékhatások (+3 more)

### Community 47 - "Feature Specification: Orvosi időpontfoglaló rendszer"
Cohesion: 0.17
Nodes (12): Assumptions, Edge Cases, Feature Specification: Orvosi időpontfoglaló rendszer, Functional Requirements, Key Entities, Measurable Outcomes, Requirements *(mandatory)*, Success Criteria *(mandatory)* (+4 more)

### Community 48 - "speckit-plan/SKILL.md"
Cohesion: 0.18
Nodes (10): Completion Report, Done When, Key rules, Mandatory Post-Execution Hooks, Outline, Phase 0: Outline & Research, Phase 1: Design & Contracts, Phases (+2 more)

### Community 49 - "speckit-specify/SKILL.md"
Cohesion: 0.18
Nodes (10): Completion Report, Done When, For AI Generation, Mandatory Post-Execution Hooks, Outline, Pre-Execution Checks, Quick Guidelines, Section Requirements (+2 more)

### Community 50 - "speckit-tasks/SKILL.md"
Cohesion: 0.18
Nodes (10): Checklist Format (REQUIRED), Completion Report, Done When, Mandatory Post-Execution Hooks, Outline, Phase Structure, Pre-Execution Checks, Task Generation Rules (+2 more)

### Community 51 - "Core Principles"
Cohesion: 0.18
Nodes (10): Accommodation Booking Constitution, Core Principles, Fejlesztési munkafolyamat, Governance, I. Clean és olvasható kód, II. Egyértelmű felelősségi körök, III. Egyszerűség és szükségesség, IV. Következetes projektminták (+2 more)

### Community 52 - "Core Principles"
Cohesion: 0.18
Nodes (10): Core Principles, Governance, [PRINCIPLE_1_NAME], [PRINCIPLE_2_NAME], [PRINCIPLE_3_NAME], [PRINCIPLE_4_NAME], [PRINCIPLE_5_NAME], [PROJECT_NAME] Constitution (+2 more)

### Community 53 - "Implementation Plan: [FEATURE]"
Cohesion: 0.22
Nodes (8): Complexity Tracking, Constitution Check, Documentation (this feature), Implementation Plan: [FEATURE], Project Structure, Source Code (repository root), Summary, Technical Context

### Community 54 - "Entitások"
Cohesion: 0.22
Nodes (9): AvailabilitySlot (Foglalható időpont), Booking (Foglalás), Entitások, OutboxEvent (Kimenő esemény), ProviderProfile (Szolgáltatói profil), RecommendationPreference (Ajánlási preferencia), RecommendationProjection / ProcessedEvent, Service (Szolgáltatás) (+1 more)

### Community 55 - "speckit-checklist/SKILL.md"
Cohesion: 0.25
Nodes (7): Anti-Examples: What NOT To Do, Checklist Purpose: "Unit Tests for English", Example Checklist Types & Sample Items, Execution Steps, Post-Execution Checks, Pre-Execution Checks, User Input

### Community 56 - "Orvosi időpontfoglaló rendszer"
Cohesion: 0.25
Nodes (8): A felület fülei és működése, Előfeltételek, Fejlesztői fiókok, Helyi indítás fejlesztői belépéssel, Orvosi időpontfoglaló rendszer, Szolgáltatói kezelőoldalak, Technológia, Tesztek

### Community 57 - "Specification Quality Checklist: Orvosi időpontfoglaló rendszer"
Cohesion: 0.25
Nodes (5): Content Quality, Feature Readiness, Notes, Requirement Completeness, Specification Quality Checklist: Orvosi időpontfoglaló rendszer

### Community 58 - "Implementation Plan: Orvosi időpontfoglaló rendszer"
Cohesion: 0.25
Nodes (8): Complexity Tracking, Constitution Check, Documentation (this feature), Implementation Plan: Orvosi időpontfoglaló rendszer, Project Structure, Source Code (repository root), Summary, Technical Context

### Community 59 - "Specification Quality Checklist: Frontend és foglalási élmény"
Cohesion: 0.25
Nodes (5): Content Quality, Feature Readiness, Notes, Requirement Completeness, Specification Quality Checklist: Frontend és foglalási élmény

### Community 60 - "Implementation Plan: Frontend és foglalási élmény"
Cohesion: 0.25
Nodes (8): Complexity Tracking, Constitution Check, Documentation (this feature), Implementation Plan: Frontend és foglalási élmény, Project Structure, Source Code (repository root), Summary, Technical Context

### Community 61 - "speckit-clarify/SKILL.md"
Cohesion: 0.29
Nodes (6): Completion Report, Done When, Mandatory Post-Execution Hooks, Outline, Pre-Execution Checks, User Input

### Community 62 - "speckit-implement/SKILL.md"
Cohesion: 0.29
Nodes (6): Completion Report, Done When, Mandatory Post-Execution Hooks, Outline, Pre-Execution Checks, User Input

### Community 63 - "Adatmodell: Orvosi időpontfoglaló rendszer"
Cohesion: 0.29
Nodes (4): Adatkezelési alapelvek, Adatmodell: Orvosi időpontfoglaló rendszer, Eseményvázlat, Kapcsolatok

### Community 64 - "Data Model: Frontend és foglalási élmény"
Cohesion: 0.29
Nodes (7): Ajánlás és térkép, Data Model: Frontend és foglalási élmény, Elérhetőség, Foglalás, Nem tartós felületi állapotok, Szolgáltatás, Szolgáltatói profil

### Community 65 - "Feature Specification: Frontend és foglalási élmény"
Cohesion: 0.29
Nodes (7): Assumptions, Feature Specification: Frontend és foglalási élmény, Functional Requirements, Key Entities *(include if feature involves data)*, Measurable Outcomes, Requirements *(mandatory)*, Success Criteria *(mandatory)*

### Community 66 - "Status"
Cohesion: 0.33
Nodes (5): Status, CANCELLED, COMPLETED, CONFIRMED, REJECTED

### Community 67 - "speckit-constitution/SKILL.md"
Cohesion: 0.33
Nodes (5): Outline, Post-Execution Checks, Pre-Execution Checks, Scope Guard, User Input

### Community 69 - "Döntések"
Cohesion: 0.33
Nodes (6): 1. A meglévő szerveroldali webalkalmazás bővítése külön frontend helyett, 2. A meglévő alkalmazási szolgáltatások maradnak az üzleti műveletek forrásai, 3. Nyilvános, csak olvasó szolgáltatási adatlekérdezés a meglévő katalógusmodulban, 4. Hibák, üres állapotok és jogosultságok szerveroldali kezelése, 5. A meglévő térképes és ajánlási képességek újrafelhasználása, Döntések

### Community 71 - "speckit-taskstoissues/SKILL.md"
Cohesion: 0.40
Nodes (4): Outline, Post-Execution Checks, Pre-Execution Checks, User Input

### Community 72 - "[CHECKLIST TYPE] Checklist: [FEATURE NAME]"
Cohesion: 0.40
Nodes (4): [Category 1], [Category 2], [CHECKLIST TYPE] Checklist: [FEATURE NAME], Notes

### Community 73 - "Quickstart: Orvosi időpontfoglaló rendszer"
Cohesion: 0.40
Nodes (5): Ellenőrzési forgatókönyvek, Előfeltételek, Helyi indítás, Quickstart: Orvosi időpontfoglaló rendszer, Tervezési hivatkozások

### Community 74 - "UI Flow Contract: Frontend és foglalási élmény"
Cohesion: 0.40
Nodes (5): Közös felületi viselkedés, Nyilvános látogatói folyamat, Páciens-folyamat, Szolgáltatói folyamat, UI Flow Contract: Frontend és foglalási élmény

### Community 75 - "Quickstart: Frontend és foglalási élmény"
Cohesion: 0.40
Nodes (5): Elfogadási forgatókönyvek, Előfeltételek, Hivatkozások, Indítás és automatizált ellenőrzés, Quickstart: Frontend és foglalási élmény

### Community 76 - "User Scenarios & Testing *(mandatory)*"
Cohesion: 0.40
Nodes (5): Edge Cases, User Scenarios & Testing *(mandatory)*, User Story 1 - Üdvözlő oldal és szolgáltatókeresés (Priority: P1), User Story 2 - Időpont kiválasztása és foglalása (Priority: P1), User Story 3 - Szolgáltatói feladatok elérése (Priority: P2)

### Community 78 - "graphify.agent.md"
Cohesion: 0.50
Nodes (3): Korlátok, Munkamenet, Válaszformátum

## Knowledge Gaps
- **17 isolated node(s):** `hu.medicalappointment:medical-appointment-booking`, `OPEN`, `BOOKED`, `CLOSED`, `CONFIRMED` (+12 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 516 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **27 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SecurityConfiguration` connect `ProviderProfileJpaRepository` to `org.junit.jupiter.api.Test`, `SecurityConfiguration.java`, `Döntések`, `PublicProviderViewControllerTest`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._
- **What connects `hu.medicalappointment:medical-appointment-booking`, `OPEN`, `BOOKED` to the rest of the system?**
  _17 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ProviderProfile` be split into smaller, more focused modules?**
  _Cohesion score 0.12310606060606061 - nodes in this community are weakly interconnected._
- **Why does `ProviderProfile` connect `ProviderProfile` to `ProviderProfileJpaRepository`, `ProviderPortalViewController.java`, `ManageProviderProfileService`, `ServiceOffering`, `java.security.Principal`, `Booking`, `ManageProviderProfileServiceTest.java`, `.findForPublishedProviders`, `PublicProviderController.java`, `PublicProviderViewControllerTest`, `org.springframework.web.bind.annotation.GetMapping`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Should `ProviderProfileJpaRepository` be split into smaller, more focused modules?**
  _Cohesion score 0.05113468906572355 - nodes in this community are weakly interconnected._
- **Why does `ProviderProfileJpaRepository` connect `ProviderProfileJpaRepository` to `ProviderProfile`, `ProviderPortalViewController.java`, `ManageProviderProfileService`, `java.security.Principal`, `Booking`, `UserJpaRepository`, `CreateBookingService`, `.findForPublishedProviders`, `PublicProviderController.java`, `PublicProviderViewControllerTest`, `org.springframework.web.bind.annotation.GetMapping`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Should `AvailabilitySlot` be split into smaller, more focused modules?**
  _Cohesion score 0.06794871794871794 - nodes in this community are weakly interconnected._