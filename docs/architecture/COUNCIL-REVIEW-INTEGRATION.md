# Governance and Council Review Integration

Status: architecture guidance; this document does not assert that a Council adapter or Sharia review implementation exists.

## Purpose

Construction consultancy and delivery may require independent technical, statutory, legal, safety, professional, financial, or religious review. Numou Construction must represent these review requirements neutrally and allow an organization or engagement to configure the applicable authorities.

A Sharia-based consultancy engagement is supported as an optional professional/governance profile. It must not make the entire Construction capability religiously prescriptive.

## Neutral vocabulary

Use a generic **Council** or **Review Authority** concept where a collective body is involved. A Council is defined by:
- mandate and jurisdiction/scope;
- membership, qualifications and appointment period;
- quorum and decision procedure;
- independence and conflict-of-interest declarations;
- allowed decision types (opinion, recommendation, condition, resolution, approval, rejection);
- evidence requirements and policy/standard version;
- effective date, expiry/review date and immutable decision history.

A **Sharia Council** is a configured Council specialization whose mandate includes Sharia review. Other profiles may include technical, engineering, safety, legal, environmental, investment or professional councils. A council type is configuration/domain data, not a hard-coded platform assumption.

## Decision-channel separation

Do not collapse all reviews into one `approved` boolean. Keep separate records and outcomes for:
- construction technical/design review;
- statutory permit or authority decision;
- legal/title/contract review;
- HSE and safety authorization;
- quality inspection and acceptance;
- financial/budget/payment authorization;
- optional Sharia Council review;
- client/owner acceptance.

A Council opinion or recommendation is not automatically a statutory permit, legal opinion, engineering sign-off, safety authorization, financing commitment, or client acceptance. A decision may block a lifecycle transition only when the engagement's versioned policy explicitly requires that decision type and authority.

## Engagement configuration

A consultancy engagement may declare:
- applicable jurisdiction and regulatory profile;
- professional standards and technical scope;
- contract/governance profile;
- required review types and responsible authorities;
- whether Sharia review is requested/required by the parties;
- required evidence and decision gates;
- effective policy version and change history.

Conventional construction must remain usable without a Sharia profile. Sharia-specific review criteria must be supplied and maintained by qualified authorities; they must not be inferred by software from contract names or generic status fields.

## Contract and finance boundaries

- Construction owns construction-specific scope, deliverables, BOQ, site evidence, variations, certification and construction contract semantics where established by its ownership contract.
- Project owns generic project lifecycle and governance.
- Development owns feasibility and development-stage gates.
- Document owns document identity, immutable versions and evidence storage. Construction pins exact document versions and deliverable revisions.
- Finance owns Money, billing, payment, accounting, settlement and Syirkah finance. Construction must not implement parallel ledgers or payment execution.
- Where an Istisna' or other Sharia-compliant structure is selected, preserve its explicit contract, acceptance, delivery, variation and payment obligations through the appropriate Construction and Finance contracts. Do not treat a label as proof of compliance.

## Reliability and audit

Every review request/decision must be bound to the tenant, engagement, exact aggregate/deliverable revision, evidence versions, review authority, actor, mandate/policy version, decision, rationale and timestamp. Replays must be idempotent and re-authorized. Evidence references must remain immutable.

Cross-capability review orchestration must use durable process state, outbox/inbox delivery, retries, lease fencing and reconciliation. Do not claim distributed ACID across Construction, Document, Project, Finance or external council systems.

## Deferred design decisions

1. Audit existing Numou Workflow, approval, policy, partnership and any governance contracts before creating a generic Council service.
2. Define whether Council registry/membership is a shared capability or an external authority integration.
3. Define qualification and independence evidence contracts without duplicating Identity, Document or Access Control.
4. Define jurisdiction/profile versioning and decision authority semantics.
5. Add contract tests proving that one review channel cannot satisfy another unless an explicit policy mapping permits it.
