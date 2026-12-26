/**
 * PrefectQR — Admin-Only School Student Leader QR Management System
 * Google Apps Script V8 + Google Sheets (6 Exact Sheets) + Google Drive
 * Zero Student Leader Accounts. QR Code ONLY. Multi-school isolated via school_id.
 */

const PQR_CONFIG = Object.freeze({
  TIMEZONE: 'Asia/Colombo',
  DRIVE_FOLDER: 'PrefectQR Photos',
  TOKEN_PREFIX: 'PQR-',
  DEFAULT_PRIMARY: '#0b5d34',
  DEFAULT_ACCENT: '#f5c518',
  POSITIONS: Object.freeze([
    'HEAD_PREFECT',
    'DEPUTY_HEAD_PREFECT',
    'SENIOR_PREFECT',
    'PREFECT',
    'JUNIOR_PREFECT',
    'ASSISTANT_PREFECT',
  ]),
});

const PQR_SCHEMA = Object.freeze({
  Schools: [
    'school_id', 'name_si', 'name_en', 'logo_file_id', 'logo_url',
    'primary_color', 'accent_color', 'owner_email', 'created_at', 'updated_at',
  ],
  Administrators: [
    'admin_id', 'school_id', 'email', 'display_name', 'role', 'status', 'created_at',
  ],
  Student_Leaders: [
    'leader_id', 'school_id', 'full_name', 'photo_file_id', 'photo_url',
    'admission_no', 'grade', 'class_name', 'position', 'house',
    'phone', 'notes', 'qr_token_id', 'status', 'created_at', 'updated_at',
  ],
  QR_Tokens: [
    'token_id', 'school_id', 'leader_id', 'secure_token', 'status',
    'issued_at', 'revoked_at', 'revoked_by', 'updated_at',
  ],
  Settings: [
    'setting_id', 'school_id', 'key', 'value', 'updated_by', 'updated_at',
  ],
  Audit_Logs: [
    'log_id', 'school_id', 'actor_email', 'action', 'entity_type',
    'entity_id', 'summary', 'created_at',
  ],
});

function doGet() {
  return HtmlService.createTemplateFromFile('Index')
    .evaluate()
    .setTitle('PrefectQR — ශිෂ්‍ය නායක QR කළමනාකරණය')
    .addMetaTag('viewport', 'width=device-width, initial-scale=1.0')
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
}

/* ---------------- Spreadsheet Helpers ---------------- */

function getSpreadsheet_() {
  const props = PropertiesService.getScriptProperties();
  const id = props.getProperty('PQR_SPREADSHEET_ID');
  if (id) return SpreadsheetApp.openById(id);
  const active = SpreadsheetApp.getActiveSpreadsheet();
  if (active) {
    props.setProperty('PQR_SPREADSHEET_ID', active.getId());
    return active;
  }
  throw new Error('PQR_SPREADSHEET_ID is not set. Run setupDatabase() from your bound Google Sheet first.');
}

function setupDatabase() {
  const ss = getSpreadsheet_();
  const names = Object.keys(PQR_SCHEMA);
  names.forEach(function (name) {
    const headers = PQR_SCHEMA[name];
    let sheet = ss.getSheetByName(name);
    if (!sheet) sheet = ss.insertSheet(name);
    const firstRow = sheet.getRange(1, 1, 1, headers.length).getValues()[0];
    if (firstRow.every(function (v) { return String(v).trim() === ''; })) {
      const r = sheet.getRange(1, 1, 1, headers.length);
      r.setValues([headers]);
      r.setBackground('#0b5d34');
      r.setFontColor('#ffffff');
      r.setFontWeight('bold');
      sheet.setFrozenRows(1);
    }
  });
  return { ok: true, sheets: names, spreadsheetId: ss.getId() };
}

function getSheet_(name) {
  if (!PQR_SCHEMA[name]) throw new Error('Unknown table: ' + name);
  const sheet = getSpreadsheet_().getSheetByName(name);
  if (!sheet) throw new Error('Sheet "' + name + '" missing. Run setupDatabase() first.');
  return sheet;
}

function readRows_(sheetName) {
  const sheet = getSheet_(sheetName);
  const headers = PQR_SCHEMA[sheetName];
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return [];
  const data = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  return data.map(function (row) {
    const obj = {};
    for (let i = 0; i < headers.length; i++) {
      obj[headers[i]] = row[i] === undefined || row[i] === null ? '' : row[i];
    }
    return obj;
  });
}

function readSchoolRows_(sheetName, schoolId) {
  const sid = String(schoolId || '').trim();
  if (!sid) throw new Error('school_id is required.');
  return readRows_(sheetName).filter(function (r) { return String(r.school_id) === sid; });
}

function appendRow_(sheetName, record) {
  const sheet = getSheet_(sheetName);
  const headers = PQR_SCHEMA[sheetName];
  const row = headers.map(function (h) {
    const v = record[h];
    if (v === undefined || v === null) return '';
    return typeof v === 'string' ? sanitizeCell_(v) : v;
  });
  sheet.appendRow(row);
  return record;
}

function updateRowByKey_(sheetName, keyCol, keyVal, schoolId, patch) {
  const sheet = getSheet_(sheetName);
  const headers = PQR_SCHEMA[sheetName];
  const keyIdx = headers.indexOf(keyCol);
  const schoolIdx = headers.indexOf('school_id');
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return null;

  const data = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  for (let r = 0; r < data.length; r++) {
    const keyMatch = String(data[r][keyIdx]) === String(keyVal);
    const schoolMatch = !schoolId || schoolIdx < 0 || String(data[r][schoolIdx]) === String(schoolId);
    if (keyMatch && schoolMatch) {
      const updated = {};
      for (let c = 0; c < headers.length; c++) {
        const col = headers[c];
        if (Object.prototype.hasOwnProperty.call(patch, col)) {
          data[r][c] = typeof patch[col] === 'string' ? sanitizeCell_(patch[col]) : patch[col];
        }
        updated[col] = data[r][c];
      }
      sheet.getRange(r + 2, 1, 1, headers.length).setValues([data[r]]);
      return updated;
    }
  }
  return null;
}

function sanitizeCell_(val) {
  const s = String(val);
  return /^[=+\-@\t\r]/.test(s) ? "'" + s : s;
}

function makeId_(prefix) {
  return prefix + '-' + Utilities.getUuid().replace(/-/g, '').slice(0, 12).toUpperCase();
}

function generateOpaqueToken_() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const hex = Utilities.getUuid().replace(/-/g, '') + Utilities.getUuid().replace(/-/g, '');
  let body = '';
  for (let i = 0; i < 24; i++) {
    body += chars.charAt(parseInt(hex.substr(i * 2, 2), 16) % chars.length);
  }
  return PQR_CONFIG.TOKEN_PREFIX + body;
}

function nowIso_() { return new Date().toISOString(); }

function withLock_(fn) {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(15000)) {
    throw new Error('Server busy. Please retry in a moment.');
  }
  try { return fn(); } finally { lock.releaseLock(); }
}

function writeAudit_(schoolId, actorEmail, action, entityType, entityId, summary) {
  appendRow_('Audit_Logs', {
    log_id: makeId_('AUD'),
    school_id: schoolId,
    actor_email: actorEmail,
    action: String(action || '').slice(0, 64),
    entity_type: String(entityType || '').slice(0, 40),
    entity_id: String(entityId || '').slice(0, 128),
    summary: String(summary || '').slice(0, 400),
    created_at: nowIso_(),
  });
}

/* ---------------- Admin-Only Auth & Multi-School Isolation ---------------- */

function getAdminEmail_() {
  const email = String(Session.getActiveUser().getEmail() || '').trim().toLowerCase();
  if (!email) {
    throw new Error('AUTH_REQUIRED: Please sign in with your school Administrator Google account (open directly outside restricted iframes).');
  }
  return email;
}

function findAdminSchool_(email) {
  const admins = readRows_('Administrators');
  const adm = admins.find(function (a) {
    return String(a.email).toLowerCase() === email && String(a.status) === 'ACTIVE';
  });
  const schools = readRows_('Schools');
  if (adm) {
    const s = schools.find(function (x) { return String(x.school_id) === String(adm.school_id); });
    if (s) return s;
  }
  return schools.find(function (x) { return String(x.owner_email).toLowerCase() === email; }) || null;
}

function requireAdminSchool_() {
  const email = getAdminEmail_();
  const school = findAdminSchool_(email);
  if (!school) throw new Error('SETUP_REQUIRED: Please complete first-time school setup.');
  return { email: email, school: school };
}

/* ---------------- Google Drive Photo Upload ---------------- */

function getOrCreatePhotoFolder_(schoolId) {
  const rootName = PQR_CONFIG.DRIVE_FOLDER;
  const roots = DriveApp.getFoldersByName(rootName);
  const root = roots.hasNext() ? roots.next() : DriveApp.createFolder(rootName);
  const subName = 'school_' + schoolId;
  const subs = root.getFoldersByName(subName);
  return subs.hasNext() ? subs.next() : root.createFolder(subName);
}

function saveBase64ImageToDrive_(schoolId, dataUrl, baseName) {
  const s = String(dataUrl || '');
  const m = s.match(/^data:(image\/[a-zA-Z0-9.+-]+);base64,(.+)$/);
  if (!m) throw new Error('Invalid image format.');
  const mimeType = m[1];
  const ext = mimeType.indexOf('png') >= 0 ? 'png' : 'jpg';
  const bytes = Utilities.base64Decode(m[2]);
  if (bytes.length > 2 * 1024 * 1024) throw new Error('Image exceeds 2 MB limit.');
  const blob = Utilities.newBlob(bytes, mimeType, baseName + '_' + Date.now() + '.' + ext);
  const folder = getOrCreatePhotoFolder_(schoolId);
  const file = folder.createFile(blob);
  // Return thumbnail URL usable directly in <img> tags and canvas exports
  return {
    fileId: file.getId(),
    url: 'https://drive.google.com/thumbnail?id=' + file.getId() + '&sz=w400',
  };
}

/* ---------------- Internal Token Issuance ---------------- */

function issueLeaderTokenInternal_(schoolId, leaderId, actorEmail) {
  const existing = readSchoolRows_('QR_Tokens', schoolId);
  existing.forEach(function (t) {
    if (String(t.leader_id) === String(leaderId) && String(t.status) === 'ACTIVE') {
      updateRowByKey_('QR_Tokens', 'token_id', t.token_id, schoolId, {
        status: 'REVOKED',
        revoked_at: nowIso_(),
        revoked_by: actorEmail,
        updated_at: nowIso_(),
      });
    }
  });
  const tokenId = makeId_('TOK');
  const secureToken = generateOpaqueToken_();
  const row = {
    token_id: tokenId,
    school_id: schoolId,
    leader_id: leaderId,
    secure_token: secureToken,
    status: 'ACTIVE',
    issued_at: nowIso_(),
    revoked_at: '',
    revoked_by: '',
    updated_at: nowIso_(),
  };
  appendRow_('QR_Tokens', row);
  updateRowByKey_('Student_Leaders', 'leader_id', leaderId, schoolId, {
    qr_token_id: tokenId,
    updated_at: nowIso_(),
  });
  writeAudit_(schoolId, actorEmail, 'QR_ISSUED', 'QR_TOKEN', tokenId, 'Issued opaque QR token for leader ' + leaderId);
  return row;
}

function revokeLeaderTokensInternal_(schoolId, leaderId, actorEmail) {
  const tokens = readSchoolRows_('QR_Tokens', schoolId);
  tokens.forEach(function (t) {
    if (String(t.leader_id) === String(leaderId) && String(t.status) === 'ACTIVE') {
      updateRowByKey_('QR_Tokens', 'token_id', t.token_id, schoolId, {
        status: 'REVOKED',
        revoked_at: nowIso_(),
        revoked_by: actorEmail,
        updated_at: nowIso_(),
      });
    }
  });
}

/* ---------------- Public Server APIs ---------------- */

function apiBootstrap() {
  const email = getAdminEmail_();
  const school = findAdminSchool_(email);
  if (!school) {
    return { ok: true, needsSetup: true, email: email, school: null, leaders: [], tokens: [], auditLogs: [] };
  }
  const sid = school.school_id;
  const leaders = readSchoolRows_('Student_Leaders', sid)
    .filter(function (l) { return String(l.status) !== 'DELETED'; })
    .sort(function (a, b) { return String(b.created_at).localeCompare(String(a.created_at)); });
  const tokens = readSchoolRows_('QR_Tokens', sid);
  const auditLogs = readSchoolRows_('Audit_Logs', sid).slice(-60).reverse();

  return {
    ok: true,
    needsSetup: false,
    email: email,
    school: school,
    leaders: leaders,
    tokens: tokens,
    auditLogs: auditLogs,
  };
}

function apiSetupOrUpdateSchool(data) {
  return withLock_(function () {
    const email = getAdminEmail_();
    const existing = findAdminSchool_(email);
    const nameSi = String(data.name_si || '').trim();
    const nameEn = String(data.name_en || '').trim();
    const primary = /^#[0-9a-fA-F]{6}$/.test(String(data.primary_color || '')) ? String(data.primary_color) : PQR_CONFIG.DEFAULT_PRIMARY;
    const accent = /^#[0-9a-fA-F]{6}$/.test(String(data.accent_color || '')) ? String(data.accent_color) : PQR_CONFIG.DEFAULT_ACCENT;

    if (!nameSi && !nameEn) throw new Error('School name is required.');

    if (!existing) {
      const schoolId = makeId_('SCH');
      let logoFileId = '';
      let logoUrl = '';
      if (data.logo_base64) {
        const saved = saveBase64ImageToDrive_(schoolId, data.logo_base64, 'school_logo');
        logoFileId = saved.fileId;
        logoUrl = saved.url;
      }
      const school = {
        school_id: schoolId,
        name_si: nameSi || nameEn,
        name_en: nameEn || nameSi,
        logo_file_id: logoFileId,
        logo_url: logoUrl,
        primary_color: primary,
        accent_color: accent,
        owner_email: email,
        created_at: nowIso_(),
        updated_at: nowIso_(),
      };
      appendRow_('Schools', school);
      appendRow_('Administrators', {
        admin_id: makeId_('ADM'),
        school_id: schoolId,
        email: email,
        display_name: email.split('@')[0],
        role: 'SCHOOL_ADMIN',
        status: 'ACTIVE',
        created_at: nowIso_(),
      });
      writeAudit_(schoolId, email, 'SCHOOL_CREATED', 'SCHOOL', schoolId, 'Created school ' + school.name_si);
      return { ok: true, school: school };
    }

    const patch = {
      name_si: nameSi || existing.name_si,
      name_en: nameEn || existing.name_en,
      primary_color: primary,
      accent_color: accent,
      updated_at: nowIso_(),
    };
    if (data.logo_base64) {
      const saved = saveBase64ImageToDrive_(existing.school_id, data.logo_base64, 'school_logo');
      patch.logo_file_id = saved.fileId;
      patch.logo_url = saved.url;
    }
    const updated = updateRowByKey_('Schools', 'school_id', existing.school_id, null, patch);
    writeAudit_(existing.school_id, email, 'SCHOOL_UPDATED', 'SCHOOL', existing.school_id, 'Updated school profile/branding');
    return { ok: true, school: updated };
  });
}

function apiSaveLeader(data) {
  return withLock_(function () {
    const ctx = requireAdminSchool_();
    const sid = ctx.school.school_id;
    const leaderId = String(data.leader_id || '').trim();
    const fullName = String(data.full_name || '').trim();
    const admissionNo = String(data.admission_no || '').trim();
    const grade = String(data.grade || '').trim();
    const className = String(data.class_name || '').trim();
    const position = PQR_CONFIG.POSITIONS.indexOf(data.position) >= 0 ? data.position : 'PREFECT';
    const house = String(data.house || '').trim();
    const phone = String(data.phone || '').trim();
    const notes = String(data.notes || '').trim();

    if (fullName.length < 2 || !admissionNo || !grade) {
      throw new Error('Full name, Admission Number, and Grade are required.');
    }

    if (leaderId) {
      const patch = {
        full_name: fullName,
        admission_no: admissionNo,
        grade: grade,
        class_name: className,
        position: position,
        house: house,
        phone: phone,
        notes: notes,
        updated_at: nowIso_(),
      };
      if (data.photo_base64) {
        const saved = saveBase64ImageToDrive_(sid, data.photo_base64, 'leader_' + admissionNo);
        patch.photo_file_id = saved.fileId;
        patch.photo_url = saved.url;
      }
      const updated = updateRowByKey_('Student_Leaders', 'leader_id', leaderId, sid, patch);
      if (!updated) throw new Error('Student leader not found in your school.');
      writeAudit_(sid, ctx.email, 'LEADER_UPDATED', 'LEADER', leaderId, 'Updated ' + fullName + ' (' + position + ')');
      return { ok: true, leader: updated };
    }

    let photoFileId = '';
    let photoUrl = '';
    if (data.photo_base64) {
      const saved = saveBase64ImageToDrive_(sid, data.photo_base64, 'leader_' + admissionNo);
      photoFileId = saved.fileId;
      photoUrl = saved.url;
    }
    const newId = makeId_('LDR');
    const leader = {
      leader_id: newId,
      school_id: sid,
      full_name: fullName,
      photo_file_id: photoFileId,
      photo_url: photoUrl,
      admission_no: admissionNo,
      grade: grade,
      class_name: className,
      position: position,
      house: house,
      phone: phone,
      notes: notes,
      qr_token_id: '',
      status: 'ACTIVE',
      created_at: nowIso_(),
      updated_at: nowIso_(),
    };
    appendRow_('Student_Leaders', leader);
    const token = issueLeaderTokenInternal_(sid, newId, ctx.email);
    leader.qr_token_id = token.token_id;
    writeAudit_(sid, ctx.email, 'LEADER_CREATED', 'LEADER', newId, 'Registered ' + fullName + ' (' + admissionNo + ')');
    return { ok: true, leader: leader, token: token };
  });
}

function apiSetLeaderStatus(leaderId, newStatus) {
  return withLock_(function () {
    const ctx = requireAdminSchool_();
    const sid = ctx.school.school_id;
    const status = String(newStatus || '').toUpperCase();
    if (['ACTIVE', 'INACTIVE', 'DELETED'].indexOf(status) === -1) {
      throw new Error('Invalid status.');
    }
    const updated = updateRowByKey_('Student_Leaders', 'leader_id', leaderId, sid, {
      status: status,
      updated_at: nowIso_(),
    });
    if (!updated) throw new Error('Student leader not found.');

    if (status === 'INACTIVE' || status === 'DELETED') {
      revokeLeaderTokensInternal_(sid, leaderId, ctx.email);
    } else if (status === 'ACTIVE') {
      issueLeaderTokenInternal_(sid, leaderId, ctx.email);
    }
    writeAudit_(sid, ctx.email, 'LEADER_' + status, 'LEADER', leaderId, updated.full_name + ' set to ' + status);
    return { ok: true };
  });
}

function apiRegenerateQr(leaderId) {
  return withLock_(function () {
    const ctx = requireAdminSchool_();
    const sid = ctx.school.school_id;
    const token = issueLeaderTokenInternal_(sid, leaderId, ctx.email);
    return { ok: true, token: token };
  });
}

function apiRevokeQr(tokenId) {
  return withLock_(function () {
    const ctx = requireAdminSchool_();
    const sid = ctx.school.school_id;
    updateRowByKey_('QR_Tokens', 'token_id', tokenId, sid, {
      status: 'REVOKED',
      revoked_at: nowIso_(),
      revoked_by: ctx.email,
      updated_at: nowIso_(),
    });
    writeAudit_(sid, ctx.email, 'QR_REVOKED', 'QR_TOKEN', tokenId, 'Revoked QR token');
    return { ok: true };
  });
}

function apiVerifyQrToken(rawToken) {
  const ctx = requireAdminSchool_();
  const sid = ctx.school.school_id;
  const clean = String(rawToken || '').trim().toUpperCase();
  if (!/^PQR-[A-Z0-9]{16,40}$/.test(clean)) {
    return { ok: false, level: 'ERROR', message: 'Invalid PrefectQR token format.' };
  }
  const tokens = readSchoolRows_('QR_Tokens', sid);
  const tok = tokens.find(function (t) { return String(t.secure_token).toUpperCase() === clean; });
  if (!tok) {
    return { ok: false, level: 'ERROR', message: 'QR token not found in your school.' };
  }
  if (String(tok.status) !== 'ACTIVE') {
    return { ok: false, level: 'ERROR', message: 'This QR code has been revoked or deactivated.' };
  }
  const leaders = readSchoolRows_('Student_Leaders', sid);
  const leader = leaders.find(function (l) { return String(l.leader_id) === String(tok.leader_id); });
  if (!leader || String(leader.status) !== 'ACTIVE') {
    return { ok: false, level: 'ERROR', message: 'Student leader is inactive or removed.' };
  }
  writeAudit_(sid, ctx.email, 'QR_VERIFIED', 'LEADER', leader.leader_id, 'Verified QR for ' + leader.full_name);
  return {
    ok: true,
    level: 'SUCCESS',
    leader: {
      full_name: leader.full_name,
      photo_url: leader.photo_url,
      admission_no: leader.admission_no,
      grade: leader.grade,
      class_name: leader.class_name,
      position: leader.position,
      house: leader.house,
      status: leader.status,
    },
  };
}
