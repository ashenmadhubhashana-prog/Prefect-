# PrefectQR — Google Apps Script Deployment Guide (සිංහල / English)

**PrefectQR** is an **admin-only** school student leader QR & ID card management system built on Google Apps Script V8, Google Sheets (6 exact sheets), and Google Drive. **Student leaders do NOT need login accounts.**

## 1. Exact 6 Google Sheets (All partitioned by `school_id`)
1. `Schools` — School names (SI/EN), logo Drive file ID/URL, brand colors, owner email
2. `Administrators` — Authorized Google Admin accounts mapped to `school_id`
3. `Student_Leaders` — Name, Drive photo URL, Admission No, Grade, Class, Position (6 roles), House, Phone, Notes, Status
4. `QR_Tokens` — Opaque random `PQR-<24 chars>` tokens (**zero personal info inside QR**), revocation tracking
5. `Settings` — Per-school settings
6. `Audit_Logs` — Append-only administrator action audit trail

## 2. Step-by-Step Deployment
1. Create a new Google Sheet named **`PrefectQR Database`**.
2. Go to **Extensions → Apps Script**.
3. Open **Project Settings (⚙️)** → enable **Show `appsscript.json` manifest file in editor**.
4. Copy the exact contents of:
   - `prefectqr_gas/appsscript.json`
   - `prefectqr_gas/Code.gs`
   - `prefectqr_gas/Index.html`
5. In the Apps Script editor toolbar, select **`setupDatabase`** and click **Run** once.
   - Approve Google Sheets, Google Drive, and Email permissions.
   - Verify all 6 sheets appear with emerald (`#0b5d34`) frozen header rows.
6. Click **Deploy → New deployment → Web app**:
   - **Execute as**: `User accessing the web app` (`USER_ACCESSING`) so `Session.getActiveUser().getEmail()` securely verifies the real school administrator Google account.
   - **Who has access**: `Anyone` (or `Anyone within your Google Workspace domain` for school domains).
7. Open the deployed `/exec` URL → complete first-time **School Setup** (school name + logo upload + colors).

## 3. Google Login & Google Sites Embed Security Notes
- **`USER_ACCESSING` vs `USER_DEPLOYING`**:
  - `USER_ACCESSING` verifies the real signed-in admin email server-side, never trusting frontend input.
  - Because `USER_ACCESSING` runs under each visitor's Drive/Sheets permissions, multi-school consumer `@gmail.com` deployments without direct Sheet sharing should use the **native Android PrefectQR app** in this workspace (backed by Firebase Auth + strict `firestore.rules` per-school isolation).
- **Google Sites Embed**:
  - `Code.gs` sets `HtmlService.XFrameOptionsMode.ALLOWALL` for embedding inside Google Sites.
  - Some mobile browsers block Google Login cookies or `getUserMedia()` camera QR scanning inside cross-origin iframes. Provide a direct **"Open in new tab"** link alongside the embed for reliable admin login and camera QR scanning.
- **No NFC**: This system uses **QR codes exclusively**.
