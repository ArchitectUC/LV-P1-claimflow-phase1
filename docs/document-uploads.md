# Document uploads — design notes (BRD)

## Allowed file types and size limit

From the design document, section 5.2 (SURVEY_ASSIGNED → INSPECTED row): uploads are
"max 10 MB per file, validated via magic-byte MIME check". The task adds "photos, bills
and PDFs", so the accepted set is:

| Type | MIME | Magic bytes (first bytes of the file) |
|------|------|----------------------------------------|
| JPEG photo | image/jpeg | FF D8 FF |
| PNG photo | image/png | 89 50 4E 47 0D 0A 1A 0A |
| PDF document | application/pdf | 25 50 44 46 ("%PDF") |

The check reads the first bytes of the file content. The filename and the client's
Content-Type header are never trusted — a `.txt` renamed to `.pdf` is rejected.

## Required-document list per claim type

The system only registers own-damage claims (BRD 4.2 rejects TP-only policies), so the
required list today is:

| Claim type | Required documents (uploaded AND verified) |
|------------|---------------------------------------------|
| OWN_DAMAGE | DRIVING_LICENCE, RC |

Non-required types (DAMAGE_PHOTO, REPAIR_BILL, FIR, OTHER) are accepted but never gate a
transition. New claim types add one line to `DocumentService.requiredDocTypes`.

## Gate

Leaving ASSESSED (to APPROVED or REJECTED) is blocked with HTTP 409 until every
required document for the claim's type is uploaded and verified — BRD 5.2
"Mandatory Document Gate".