# 0005 – A drafted customer message instead of sending, and how sending would be added

- Status: Accepted
- Date: 2026-11-29

## Context

Telling every customer is part of the morning scramble: each reassigned, moved or cancelled visit needs a message,
and writing them one by one takes time. The demo uses fictional data and connects to no real system, so it can't send
anything. A message also mustn't reveal why the vakiosiivooja is away: the fact of a sick leave is itself health
data.

## Decision

- **The system drafts the message; the supervisor sends it.** [`CustomerMessages`][messages] is a pure function with
  four variants: reassigned, moved at the customer's request, moved because of an absence, and cancelled. It uses
  first names only, and says that the vakiosiivooja "on estynyt", whatever the absence type. The dates and times
  ("ma 30.11.", "8.30") come from the same `FinnishFormats` as the change log.
- **Every change returns its message:** reassign, reschedule and cancel answer with the visit as it is now and
  `customerMessage: { firstName, phone, text }`. The phone number is only in these answers, never in the day board.
- **The message dialog** shows the text as plain, selectable text, with "Kopioi viesti" (`navigator.clipboard`) and
  the line "Lähetys hoidettaisiin erillisellä viestipalvelulla, jota tässä demossa ei ole." The message is kept in
  memory only, never in the URL, the browser history or the database. The change log records what changed.
- **How sending would be added (not built):** the change writes an outbox row in the same transaction as the visit
  and its change event. A separate worker sends the pending rows through an SMS provider, retries with backoff, uses
  the row's ID as the idempotency key so that a retry never sends twice, and writes the delivery status back.

## Rejected alternatives

- **Sending from the request.** Inside the transaction, a message could go out for a change that is then rolled
  back; after the commit, it is lost if the app stops in between. Either way the request would wait on the provider.
  The outbox avoids all three.
- **Storing the drafted messages.** They would add customer data to keep and protect, and nothing needs them later:
  the change log already says what changed.

## Consequences

- The supervisor saves the writing but still sends each message by hand, and the demo has no delivery status.
- The texts are tested word for word, and a test checks that none of them contains an absence type, by its code or
  its Finnish name (`CustomerMessagesTests`).
- Copying needs HTTPS or localhost. If it fails, a toast asks the supervisor to select the text and copy it by hand.
- Adding the sending changes only the write side: an outbox table and a worker. The transaction it needs already
  exists ([ADR 0002](0002-database-safety-nets.md)).

[messages]: ../../backend/src/main/java/com/pinkkila/backend/visit/CustomerMessages.java
