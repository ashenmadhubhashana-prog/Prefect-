# UniGuild — Google Apps Script Deployment Guide (සිංහල / English)

This folder (`/gas/`) contains the complete, production-ready **QR-only (zero NFC)** Google Apps Script V8 Web App backed by **Google Sheets (13 sheets)** and **Google Drive**.

---

## 1. Exact 13 Google Sheets Schema (All linked via `guild_id`)

| # | Sheet Name | Purpose |
|---|---|---|
| 1 | `Guilds` | School registrations, Sinhala/English names, `join_code`, `status`, `morning_cutoff` (`MAX_GUILDS = 30`) |
| 2 | `Users` | Verified Google Login email, `guild_id`, `role`, `status`, `language` |
| 3 | `Members` | Prefects directory with separate `grade` and `class_name`, `house_name`, `qr_card_id`, `points` |
| 4 | `Join_Requests` | Public join applications awaiting School Admin approval |
| 5 | `Houses` | School houses and live point totals |
| 6 | `House_Points` | Immutable audited house/member point change ledger |
| 7 | `Attendance` | Morning attendance (`PRESENT` / `LATE`) with duplicate-day prevention |
| 8 | `Duty_Roster` | Scheduled morning and special duties |
| 9 | `Duty_Attendance` | Special duty first-scan check-in & second-scan check-out with `duration_minutes` |
| 10 | `Cards` | Opaque random QR tokens (`UGT-<24 chars>`, zero PII), expiry & revocation |
| 11 | `Notices` | Bilingual Sinhala/English announcements |
| 12 | `Audit_Logs` | Append-only immutable audit trail for every mutation |
| 13 | `Settings` | Global (`MAX_GUILDS = 30`) and per-guild settings |

---

## 2. Step-by-Step Deployment (පියවරෙන් පියවර ස්ථාපනය)

1. **Create a new Google Sheet** in Google Drive and name it `UniGuild Database`.
2. Open **Extensions → Apps Script** inside that Google Sheet.
3. Click **Project Settings (⚙️)** → check **Show `appsscript.json` manifest file in editor**.
4. Copy the exact contents of every file in `/gas/` into your Apps Script project:
   - `appsscript.json`
   - `Database.gs`
   - `Auth.gs`
   - `Attendance.gs`
   - `Reports.gs`
   - `Code.gs`
   - `Index.html`
   - `Styles.html`
   - `QrScanner.html`
   - `App.html`
5. In the Apps Script editor toolbar, select function **`setupDatabase`** and click **Run** once.
   - Authorize Spreadsheet, Drive, and Email permissions.
   - Confirm all 13 sheets appear with `#0b5d34` emerald headers and Super Admin (`ashenmadhubhashana@gmail.com`) exists in `Users`.
6. Click **Deploy → New deployment → Select type: Web app**:
   - **Execute as**: `User accessing the web app` (recommended for verified `Session.getActiveUser().getEmail()` Google Login RBAC)
   - **Who has access**: `Anyone` (or `Anyone with Google account`)
7. Copy the deployed `/exec` Web App URL.

---

## 3. Google Login & `USER_ACCESSING` vs `USER_DEPLOYING` (ඉතා වැදගත්)

- **`Execute as: User accessing the web app` (`USER_ACCESSING`)**:
  - `Session.getActiveUser().getEmail()` reliably returns the **real Google account email** of each Teacher / Prefect / Admin (never trusts frontend-supplied email or role).
  - **Caveat**: Because Google Apps Script runs inside the visiting user's permission scope, every user accessing the sheet must either have Sheet access shared with them (not recommended for public multi-school registries) **OR** be scoped strictly via a school-domain Google Workspace deployment.
- **Alternative for Public Multi-School Free Access (`Execute as: Me` / `USER_DEPLOYING`)**:
  - The Spreadsheet stays private to the Super Admin account — schools never need direct Sheet sharing!
  - **Important Limitation**: Outside Google Workspace domains, `Session.getActiveUser().getEmail()` returns blank (`""`) when executed as `USER_DEPLOYING` for consumer `@gmail.com` accounts. For true multi-school consumer `@gmail.com` security without exposing the Sheet, pair the Web App with **Google Identity Services (`gsi/client`) ID Token verification server-side via `tokeninfo`** OR use the **native Android UniGuild app included in this workspace** (Firebase Auth + Firestore Security Rules, zero Sheet limits!).

---

## 4. Google Sites Embed Limitations

- `Code.gs` sets `HtmlService.XFrameOptionsMode.ALLOWALL` so the `/exec` URL embeds inside Google Sites (`Insert → Embed → By URL`).
- **Known Browser Limitations inside iframes**:
  1. **Camera Permission**: Some Android browsers block `getUserMedia()` camera scanning inside cross-origin iframes unless the iframe explicitly grants `allow="camera"`. Use the **"Open in new tab"** link on gate phones for reliable camera QR scanning.
  2. **Third-Party Cookies / Google Login**: Safari/iOS and strict Chrome privacy settings block Google Sign-In cookies inside embedded Google Sites iframes. Always provide a direct Web App link beside the embed.

---

## 5. Free Google Apps Script Quotas (Honest Limits)

- Script execution time: **6 minutes max** per call.
- `LockService.tryLock`: holds concurrent writers for up to **15 seconds**; heavy simultaneous gate scanning (>30 scans/sec) should batch via the Offline Queue.
- Daily triggers & email quotas apply per Google account.
- Google Sheets cell limit: **10 million cells per spreadsheet** — sufficient for 30 active guilds over multiple academic years; archive old `Attendance` rows yearly via the built-in **Drive Backup** JSON export.
- **Migration-Ready Layer**: All table reads/writes go through `Database.gs` helpers (`readGuildRows_`, `appendRow_`, `updateRowByKey_`), making future migration to Cloud SQL / Firestore straightforward.

---

## 6. QA Checklist

- [ ] Run `setupDatabase()` → verify all 13 sheets & frozen headers created.
- [ ] Register a school → verify `PENDING` status, `JOIN-XXXXXX` code, and `Audit_Logs` row.
- [ ] Approve 30 guilds as Super Admin → verify 31st approval is blocked by `MAX_GUILDS = 30`.
- [ ] Add a Prefect with Grade + Class → verify opaque `UGT-...` token created in `Cards` (zero PII).
- [ ] Scan QR before cutoff → `PRESENT`; scan again same day → duplicate blocked warning; scan after cutoff → `LATE`.
- [ ] Special Duty: first scan → `CHECKED_IN`; second scan → `COMPLETED` with `duration_minutes`.
- [ ] Test offline queue + `Sync Now` batch deduplication.
- [ ] Export CSV report and confirm Sinhala Unicode renders properly in Excel (UTF-8 BOM).
- [ ] Print A4 QR ID Cards sheet and test Drive JSON backup.
