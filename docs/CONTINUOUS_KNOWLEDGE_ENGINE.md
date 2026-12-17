# Continuous Knowledge Engine

## Goal
Grow useful scanner knowledge without storing a million reference images. This module stores text facts, entity relationships, user corrections and optional semantic vectors locally in SQLite.

## Implemented in this branch
- SQLite facts, relations and feedback tables.
- Async Kotlin facade so camera analysis is not blocked by database work.
- Text retrieval across subject, predicate, value and category.
- Optional cosine similarity search over vectors supplied by an actual embedding model.
- Provenance fields: source, confidence, verification state and update time.
- User corrections retained as feedback/review data; no silent detector retraining.

## Data flow
1. Camera detector produces a label and confidence.
2. Query local knowledge for matching facts.
3. An optional online source adapter can retrieve information from permitted sources.
4. Validate provenance and confidence before storing facts.
5. Display facts with source and verification status in the HUD.
6. Store user corrections for review and optional later fine-tuning.

## Important distinction
A knowledge database improves retrieval and explanations. It does not change visual detector neural weights by itself. Better visual recognition requires a compatible detector/embedding model or a separately trained and evaluated model update.

## Integration notes
- Create KnowledgeEngine with applicationContext in a repository or ViewModel.
- Query after a detection stabilizes; debounce repeated labels.
- Never block the camera analyzer on SQLite or network work.
- Supply vectors only from a real, versioned text/image embedding model; keep dimensions consistent per model version.
- Store source URL and retrieval timestamp in the source adapter before marking external facts verified.
- Do not collect GPS or upload camera frames by default.
- Add explicit database migrations before changing the schema version.
- Add instrumentation tests for inserts, text search, relations, vector dimensions and persistence.

## Not yet connected
This is the local knowledge foundation. It does not yet connect a live detector, an embedding model, Google Search ingestion, or model fine-tuning; those require separate integrations and tests.
