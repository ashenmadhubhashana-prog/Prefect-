/**
 * UniGuild — Database Layer (Google Sheets Schema & Migration-Ready Data Access)
 * Exact 13 Sheets linked via guild_id partitioning. QR-only (zero NFC).
 */

const UNIGUILD_CONFIG = Object.freeze({
  MAX_GUILDS: 30,
  SUPER_ADMIN_EMAIL: 'ashenmadhubhashana@gmail.com',
  TIMEZONE: 'Asia/Colombo',
  DEFAULT_CUTOFF: '07:30',
  TOKEN_PREFIX: 'UGT-',
  CARD_EXPIRY_DAYS: 365,
  BACKUP_FOLDER_NAME: 'UniGuild Backups',
  ROLES: Object.freeze({
    SUPER_ADMIN: 'SUPER_ADMIN',
    SCHOOL_ADMIN: 'SCHOOL_ADMIN',
    TEACHER: 'TEACHER',
    HEAD_PREFECT: 'HEAD_PREFECT',
    DEPUTY_HEAD_PREFECT: 'DEPUTY_HEAD_PREFECT',
    PREFECT: 'PREFECT',
  }),
});

const UNIGUILD_SCHEMA = Object.freeze({
  Guilds: [
    'guild_id', 'name_si', 'name_en', 'reg_number', 'admin_name', 'admin_email',
    'logo_url', 'description', 'join_code', 'status', 'morning_cutoff',
    'created_at', 'updated_at',
  ],
  Users: [
    'user_id', 'guild_id', 'email', 'display_name', 'role', 'status',
    'language', 'member_id', 'created_at', 'updated_at',
  ],
  Members: [
    'member_id', 'guild_id', 'admission_no', 'full_name_si', 'full_name_en',
    'grade', 'class_name', 'role', 'house_id', 'house_name', 'email',
    'qr_card_id', 'points', 'status', 'notes', 'created_at', 'updated_at',
  ],
  Join_Requests: [
    'request_id', 'guild_id', 'applicant_email', 'admission_no',
    'full_name_si', 'full_name_en', 'grade', 'class_name', 'requested_role',
    'house_name', 'notes', 'status', 'reviewed_by', 'created_at', 'updated_at',
  ],
  Houses: [
    'house_id', 'guild_id', 'name_si', 'name_en', 'color_hex',
    'captain_name', 'points', 'created_at', 'updated_at',
  ],
  House_Points: [
    'point_log_id', 'guild_id', 'house_id', 'house_name', 'member_id',
    'member_name', 'delta', 'reason', 'awarded_by', 'created_at',
  ],
  Attendance: [
    'attendance_id', 'guild_id', 'date_key', 'member_id', 'admission_no',
    'member_name', 'grade', 'class_name', 'house_name', 'check_in_time',
    'check_in_ms', 'status', 'source', 'client_event_id', 'recorded_by',
    'created_at',
  ],
  Duty_Roster: [
    'duty_id', 'guild_id', 'title_si', 'title_en', 'location', 'duty_date',
    'start_time', 'end_time', 'duty_type', 'assigned_member_ids',
    'created_by', 'created_at', 'updated_at',
  ],
  Duty_Attendance: [
    'duty_att_id', 'guild_id', 'duty_id', 'duty_title', 'date_key',
    'member_id', 'admission_no', 'member_name', 'check_in_time', 'check_in_ms',
    'check_out_time', 'check_out_ms', 'duration_minutes', 'status',
    'source', 'client_event_id', 'recorded_by', 'created_at', 'updated_at',
  ],
  Cards: [
    'card_id', 'guild_id', 'member_id', 'secure_token', 'status',
    'issued_at', 'expires_at', 'revoked_by', 'updated_at',
  ],
  Notices: [
    'notice_id', 'guild_id', 'title_si', 'title_en', 'body_si', 'body_en',
    'priority', 'pinned', 'author_email', 'author_name', 'created_at',
    'updated_at',
  ],
  Audit_Logs: [
    'log_id', 'guild_id', 'actor_email', 'actor_role', 'action',
    'entity_type', 'entity_id', 'summary', 'created_at',
  ],
  Settings: [
    'setting_id', 'guild_id', 'key', 'value', 'updated_by', 'updated_at',
  ],
});

/**
 * Resolves the database Spreadsheet.
 * Reads ScriptProperty SPREADSHEET_ID first (required for standalone web apps),
 * falling back to the container-bound active spreadsheet.
 */
function getSpreadsheet_() {
  const props = PropertiesService.getScriptProperties();
  const id = props.getProperty('SPREADSHEET_ID');
  if (id) {
    return SpreadsheetApp.openById(id);
  }
  const active = SpreadsheetApp.getActiveSpreadsheet();
  if (active) {
    props.setProperty('SPREADSHEET_ID', active.getId());
    return active;
  }
  throw new Error('SPREADSHEET_ID is not configured. Run setupDatabase() from a bound Sheet or set SPREADSHEET_ID in Script Properties.');
}

/**
 * Idempotent database initializer. Run ONCE from the Apps Script editor.
 * Creates all 13 sheets, styled headers, global Settings, and Super Admin row.
 */
function setupDatabase() {
  const ss = getSpreadsheet_();
  const sheetNames = Object.keys(UNIGUILD_SCHEMA);

  sheetNames.forEach(function (name) {
    const headers = UNIGUILD_SCHEMA[name];
    let sheet = ss.getSheetByName(name);
    if (!sheet) {
      sheet = ss.insertSheet(name);
    }
    const existingFirstRow = sheet.getRange(1, 1, 1, headers.length).getValues()[0];
    const needsHeader = existingFirstRow.every(function (c) { return String(c).trim() === ''; });
    if (needsHeader) {
      const headerRange = sheet.getRange(1, 1, 1, headers.length);
      headerRange.setValues([headers]);
      headerRange.setBackground('#0b5d34');
      headerRange.setFontColor('#ffffff');
      headerRange.setFontWeight('bold');
      sheet.setFrozenRows(1);
    }
  });

  // Ensure global MAX_GUILDS setting exists
  const settings = readRows_('Settings');
  if (!settings.some(function (r) { return r.guild_id === 'GLOBAL' && r.key === 'MAX_GUILDS'; })) {
    appendRow_('Settings', {
      setting_id: makeId_('SET'),
      guild_id: 'GLOBAL',
      key: 'MAX_GUILDS',
      value: String(UNIGUILD_CONFIG.MAX_GUILDS),
      updated_by: UNIGUILD_CONFIG.SUPER_ADMIN_EMAIL,
      updated_at: nowIso_(),
    });
  }

  // Ensure Super Admin record exists in Users
  const users = readRows_('Users');
  const saEmail = UNIGUILD_CONFIG.SUPER_ADMIN_EMAIL.toLowerCase();
  if (!users.some(function (u) { return String(u.email).toLowerCase() === saEmail && u.role === UNIGUILD_CONFIG.ROLES.SUPER_ADMIN; })) {
    appendRow_('Users', {
      user_id: makeId_('USR'),
      guild_id: 'GLOBAL',
      email: saEmail,
      display_name: 'Super Admin',
      role: UNIGUILD_CONFIG.ROLES.SUPER_ADMIN,
      status: 'ACTIVE',
      language: 'SI',
      member_id: '',
      created_at: nowIso_(),
      updated_at: nowIso_(),
    });
  }

  // Clear Sheet cache after setup
  CacheService.getScriptCache().remove('uniguild_setup_ok');
  return { ok: true, sheets: sheetNames, spreadsheetId: ss.getId() };
}

function getSheet_(name) {
  if (!UNIGUILD_SCHEMA[name]) {
    throw new Error('Unknown sheet table: ' + name);
  }
  const sheet = getSpreadsheet_().getSheetByName(name);
  if (!sheet) {
    throw new Error('Missing sheet "' + name + '". Run setupDatabase() first.');
  }
  return sheet;
}

function readRows_(sheetName) {
  const sheet = getSheet_(sheetName);
  const headers = UNIGUILD_SCHEMA[sheetName];
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return [];
  const values = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  return values.map(function (row) {
    const obj = {};
    for (let i = 0; i < headers.length; i++) {
      obj[headers[i]] = row[i] === undefined || row[i] === null ? '' : row[i];
    }
    return obj;
  });
}

function readGuildRows_(sheetName, guildId) {
  const gid = String(guildId || '').trim();
  if (!gid) throw new Error('guild_id is required.');
  return readRows_(sheetName).filter(function (r) {
    return String(r.guild_id) === gid;
  });
}

function appendRow_(sheetName, record) {
  const sheet = getSheet_(sheetName);
  const headers = UNIGUILD_SCHEMA[sheetName];
  const row = headers.map(function (h) {
    const val = record[h];
    if (val === undefined || val === null) return '';
    if (typeof val === 'string') return sanitizeCell_(val);
    return val;
  });
  sheet.appendRow(row);
  return record;
}

function updateRowByKey_(sheetName, keyCol, keyVal, patch) {
  const sheet = getSheet_(sheetName);
  const headers = UNIGUILD_SCHEMA[sheetName];
  const keyIdx = headers.indexOf(keyCol);
  if (keyIdx < 0) throw new Error('Invalid key column: ' + keyCol);

  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return null;

  const data = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  const target = String(keyVal);
  for (let r = 0; r < data.length; r++) {
    if (String(data[r][keyIdx]) === target) {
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

function deleteRowByKey_(sheetName, keyCol, keyVal, guildId) {
  const sheet = getSheet_(sheetName);
  const headers = UNIGUILD_SCHEMA[sheetName];
  const keyIdx = headers.indexOf(keyCol);
  const guildIdx = headers.indexOf('guild_id');
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return false;

  const data = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  for (let r = data.length - 1; r >= 0; r--) {
    const keyMatch = String(data[r][keyIdx]) === String(keyVal);
    const guildMatch = !guildId || guildIdx < 0 || String(data[r][guildIdx]) === String(guildId);
    if (keyMatch && guildMatch) {
      sheet.deleteRow(r + 2);
      return true;
    }
  }
  return false;
}

function writeAuditLog_(guildId, actorEmail, actorRole, action, entityType, entityId, summary) {
  appendRow_('Audit_Logs', {
    log_id: makeId_('AUD'),
    guild_id: guildId || 'GLOBAL',
    actor_email: String(actorEmail || ''),
    actor_role: String(actorRole || ''),
    action: String(action || '').slice(0, 64),
    entity_type: String(entityType || '').slice(0, 64),
    entity_id: String(entityId || '').slice(0, 128),
    summary: String(summary || '').slice(0, 400),
    created_at: nowIso_(),
  });
}

/**
 * Generates an opaque random secure QR token with ZERO personal information.
 * Example: UGT-8K9M2N4P7Q3R5S6T8U2V4W6X
 */
function generateSecureToken_() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const uuidBytes = Utilities.getUuid().replace(/-/g, '') + Utilities.getUuid().replace(/-/g, '');
  let body = '';
  for (let i = 0; i < 24; i++) {
    const idx = parseInt(uuidBytes.substr(i * 2, 2), 16) % alphabet.length;
    body += alphabet.charAt(idx);
  }
  return UNIGUILD_CONFIG.TOKEN_PREFIX + body;
}

function isValidTokenFormat_(token) {
  return /^UGT-[A-Z0-9]{20,32}$/.test(String(token || '').trim().toUpperCase());
}

function makeId_(prefix) {
  return prefix + '-' + Utilities.getUuid().replace(/-/g, '').slice(0, 12).toUpperCase();
}

function makeJoinCode_() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const hex = Utilities.getUuid().replace(/-/g, '');
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += alphabet.charAt(parseInt(hex.substr(i * 2, 2), 16) % alphabet.length);
  }
  return 'JOIN-' + code;
}

function nowIso_() {
  return new Date().toISOString();
}

function todayDateKey_() {
  return Utilities.formatDate(new Date(), UNIGUILD_CONFIG.TIMEZONE, 'yyyy-MM-dd');
}

function currentMonthKey_() {
  return Utilities.formatDate(new Date(), UNIGUILD_CONFIG.TIMEZONE, 'yyyy-MM');
}

function formatTimeColombo_(ms) {
  return Utilities.formatDate(new Date(ms), UNIGUILD_CONFIG.TIMEZONE, 'HH:mm:ss');
}

/**
 * Neutralizes spreadsheet formula injection for untrusted text.
 */
function sanitizeCell_(value) {
  const s = String(value);
  if (/^[=+\-@\t\r]/.test(s)) {
    return "'" + s;
  }
  return s;
}

/**
 * Wraps mutating operations with ScriptLock for concurrency safety.
 */
function withLock_(fn) {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(15000)) {
    throw new Error('Server is busy processing another request. Please retry in a moment.');
  }
  try {
    return fn();
  } finally {
    lock.releaseLock();
  }
}

function getGuildSetting_(guildId, key, fallback) {
  const rows = readGuildRows_('Settings', guildId);
  const hit = rows.find(function (r) { return String(r.key) === String(key); });
  return hit ? String(hit.value) : fallback;
}

function setGuildSetting_(guildId, key, value, updatedBy) {
  const rows = readGuildRows_('Settings', guildId);
  const hit = rows.find(function (r) { return String(r.key) === String(key); });
  if (hit) {
    return updateRowByKey_('Settings', 'setting_id', hit.setting_id, {
      value: String(value),
      updated_by: updatedBy,
      updated_at: nowIso_(),
    });
  }
  return appendRow_('Settings', {
    setting_id: makeId_('SET'),
    guild_id: guildId,
    key: String(key),
    value: String(value),
    updated_by: updatedBy,
    updated_at: nowIso_(),
  });
}
